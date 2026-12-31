package com.fidelbyte.keyboard

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.LongBuffer
import java.text.Normalizer

/** Optional English grammar model: downloaded on request, run entirely on the phone. */
object GrammarModel {
    private const val ENCODER = "encoder_model_quantized.ort"
    private const val DECODER = "decoder_model_quantized.ort"
    private const val TOKENIZER = "tokenizer.json"
    private val FILES = listOf(ENCODER, DECODER, TOKENIZER)

    @Volatile var progress = -1   // percent while downloading, otherwise -1

    private fun dir(c: Context) = File(c.filesDir, "grammar")
    fun installed(c: Context): Boolean {
        // files from the earlier engine are no longer usable, so free their space
        dir(c).listFiles()?.filter { it.name.endsWith(".onnx") }?.forEach { it.delete() }
        return FILES.all { File(dir(c), it).exists() }
    }

    /** Blocking: call from a background thread. Finished files are kept, so a retry resumes. */
    fun download(c: Context, base: String, onProgress: () -> Unit): Boolean {
        synchronized(this) { if (progress >= 0) return false; progress = 0 }
        return try {
            dir(c).mkdirs()
            var done = 0L
            for (name in FILES) {
                val out = File(dir(c), name)
                if (out.exists()) { done += out.length(); continue }
                val part = File(dir(c), "$name.part")
                // a stalled or dropped connection carries on from the last byte received
                var tries = 0
                while (!out.exists()) {
                    val have = part.length()
                    try {
                        val con = URL(base + name).openConnection() as HttpURLConnection
                        con.connectTimeout = 15000
                        con.readTimeout = 20000
                        if (have > 0) con.setRequestProperty("Range", "bytes=$have-")
                        val code = con.responseCode
                        if (code == 416) { part.delete(); error("bad range") }
                        check(code == 200 || code == 206)
                        val resume = code == 206
                        var got = if (resume) have else 0L
                        val length = con.contentLength.toLong()
                        val expected = if (length < 0) -1L else got + length
                        con.inputStream.use { input ->
                            java.io.FileOutputStream(part, resume).use { output ->
                                val buf = ByteArray(65536)
                                while (true) {
                                    val n = input.read(buf)
                                    if (n < 0) break
                                    output.write(buf, 0, n)
                                    got += n
                                    progress = ((done + got) * 100 / 34_000_000L).toInt().coerceAtMost(99)
                                }
                            }
                        }
                        check(expected < 0 || part.length() == expected)
                        check(part.renameTo(out))
                    } catch (e: Exception) {
                        // only give up after several attempts in a row that received nothing
                        if (part.length() > have) tries = 0 else tries++
                        if (tries >= 5) throw e
                        Thread.sleep(2000)
                    }
                }
                done += out.length()
            }
            true
        } catch (e: Exception) {
            false
        } finally {
            progress = -1
        }
    }

    @Synchronized fun delete(c: Context) {
        encoder?.close(); decoder?.close()
        encoder = null; decoder = null; vocab = emptyList()
        dir(c).deleteRecursively()
    }

    private var encoder: OrtSession? = null
    private var decoder: OrtSession? = null
    private var vocab: List<String> = emptyList()
    private val ids = HashMap<String, Int>()
    private var scores = FloatArray(0)

    private fun load(c: Context) {
        if (decoder != null) return
        val list = JSONObject(File(dir(c), TOKENIZER).readText()).getJSONObject("model").getJSONArray("vocab")
        ids.clear()
        scores = FloatArray(list.length())
        vocab = List(list.length()) { i ->
            val pair = list.getJSONArray(i)
            scores[i] = pair.getDouble(1).toFloat()
            pair.getString(0).also { ids[it] = i }
        }
        val env = OrtEnvironment.getEnvironment()
        encoder = env.createSession(File(dir(c), ENCODER).path)
        decoder = env.createSession(File(dir(c), DECODER).path)
    }

    // Best-scoring split into vocabulary pieces; null if a character is unknown to the model
    private fun tokenize(text: String): LongArray? {
        val s = Normalizer.normalize(text, Normalizer.Form.NFKC).trim()
            .split(Regex("\\s+")).joinToString("") { "▁$it" }
        val best = FloatArray(s.length + 1) { -Float.MAX_VALUE }
        val from = IntArray(s.length + 1)
        val id = IntArray(s.length + 1)
        best[0] = 0f
        for (i in s.indices) {
            if (best[i] == -Float.MAX_VALUE) continue
            for (j in i + 1..minOf(s.length, i + 20)) {
                val t = ids[s.substring(i, j)] ?: continue
                if (t < 3) continue
                if (best[i] + scores[t] > best[j]) { best[j] = best[i] + scores[t]; from[j] = i; id[j] = t }
            }
        }
        if (best[s.length] == -Float.MAX_VALUE) return null
        val out = ArrayList<Long>()
        var at = s.length
        while (at > 0) { out.add(id[at].toLong()); at = from[at] }
        out.reverse()
        out.add(1L) // end of sentence
        return out.toLongArray()
    }

    private fun tensor(env: OrtEnvironment, v: LongArray) =
        OnnxTensor.createTensor(env, LongBuffer.wrap(v), longArrayOf(1, v.size.toLong()))

    private fun sentence(s: String): String {
        val input = tokenize(s) ?: return s
        if (input.size > 96) return s
        val env = OrtEnvironment.getEnvironment()
        val out = ArrayList<Long>().apply { add(0L) }
        tensor(env, input).use { ii ->
            tensor(env, LongArray(input.size) { 1L }).use { mask ->
                encoder!!.run(mapOf("input_ids" to ii, "attention_mask" to mask)).use { enc ->
                    val hidden = enc.get(0) as OnnxTensor
                    while (out.size < 120) {
                        var next = 0L
                        tensor(env, out.toLongArray()).use { dec ->
                            val feed = decoder!!.inputNames.associateWith { name ->
                                when (name) {
                                    "input_ids" -> dec
                                    "encoder_attention_mask" -> mask
                                    else -> hidden
                                }
                            }
                            decoder!!.run(feed).use { r ->
                                val logits = r.get(0) as OnnxTensor
                                val size = logits.info.shape[2].toInt()
                                val all = logits.floatBuffer
                                val start = (out.size - 1) * size
                                var top = -Float.MAX_VALUE
                                for (k in 0 until size) {
                                    val x = all.get(start + k)
                                    if (x > top) { top = x; next = k.toLong() }
                                }
                            }
                        }
                        if (next == 1L) break
                        out.add(next)
                    }
                }
            }
        }
        if (out.size >= 120) return s
        val text = out.drop(1).joinToString("") { vocab.getOrElse(it.toInt()) { "" } }
            .replace('▁', ' ').trim()
        // keep the original if the model changed the length drastically
        return if (text.length < s.length * 0.6 || text.length > s.length * 1.6 + 8) s else text
    }

    /** Corrects sentence by sentence. Blocking: call from a background thread. */
    @Synchronized fun correct(c: Context, text: String): String {
        load(c)
        return Regex("[^.!?\\n]+(?:[.!?]+(?!\\s|$)[^.!?\\n]*)*[.!?]*").replace(text) { m ->
            val v = m.value
            val core = v.trim()
            if (core.length < 3) v
            else v.takeWhile { it.isWhitespace() } + sentence(core) + v.takeLastWhile { it.isWhitespace() }
        }
    }
}
