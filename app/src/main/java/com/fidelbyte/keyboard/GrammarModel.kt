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
        return if (text.length < s.length * 0.6 || text.length > s.length * 1.6 + 8) s else checked(s, text)
    }

    private const val MARKS = ",;:.!?\"()[]“”…"

    private fun core(w: String) = w.trim { it in MARKS }

    private const val AUX = "do|does|did|is|are|am|was|were|can|could|will|would|should|have|has"
    private val QUESTION = Regex("^((what|why|how|where|when|who|which) ($AUX)\\b|" +
        "($AUX) (i|you|he|she|it|we|they|this|that|there|the|your|my)\\b).*", RegexOption.IGNORE_CASE)

    fun endMark(s: String) = if (QUESTION.matches(s.trim())) "?" else "."

    // Rejects suggestions that rewrite too much, and keeps the writer's own punctuation
    private fun checked(old: String, new: String): String {
        val a = old.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val raw = new.split(Regex("\\s+")).filter { core(it).isNotEmpty() }
        val c = raw.map { core(it) }
        val t = Array(a.size + 1) { IntArray(c.size + 1) }
        fun same(i: Int, j: Int) = core(a[i]).equals(c[j], true)
        for (i in a.indices.reversed()) for (j in c.indices.reversed())
            t[i][j] = if (same(i, j)) t[i + 1][j + 1] + 1 else maxOf(t[i + 1][j], t[i][j + 1])

        // numbers and names must come through unchanged, and most words must survive
        if (old.filter { it.isDigit() } != new.filter { it.isDigit() }) return old
        // never reverse a meaning: "not", "didn't" and the like must stay in number
        if (NEGATION.findAll(old).count() != NEGATION.findAll(new).count()) return old
        val names = a.drop(1).map { core(it) }.filter { it.length > 1 && it[0].isUpperCase() }
        if (names.any { n -> c.none { it.equals(n, true) } }) return old
        if (a.size >= 4 && t[0][0] * 2 < a.size) return old
        if (kotlin.math.abs(a.size - c.size) > maxOf(2, a.size / 4)) return old

        fun lead(w: String) = w.takeWhile { it in MARKS }
        fun tail(w: String) = if (core(w).isEmpty()) w else w.takeLastWhile { it in MARKS }
        fun added(j: Int) = raw[j].takeLastWhile { it in MARKS }.take(1).filter { it in ",.?!" }
        val out = c.indices.map { c[it] + added(it) }.toMutableList()
        var i = 0
        var j = 0
        var i0 = 0
        var j0 = 0
        // words between two unchanged ones hand their punctuation to their replacements
        // puts the writer's own words back in place of a suggestion
        fun keep(i1: Int, j1: Int) {
            out[j0] = a.subList(i0, i1).joinToString(" ")
            for (k in j0 + 1 until j1) out[k] = ""
        }
        fun gap(i1: Int, j1: Int) {
            val before = (i0 until i1).map { core(a[it]).lowercase() }
            val after = (j0 until j1).map { c[it] }
            // an "I" added to "Just landed" or "Don't forget" changes who is meant
            if (after.size > before.size && after.first() == "I" && before.none { it.startsWith("i") }) {
                out[j0] = ""
                j0++
                if (j0 >= j1) return
            }
            val rest = (j0 until j1).map { c[it] }
            if (before.isNotEmpty() && rest.isNotEmpty() && (
                    // chat shorthand, contractions and local words are left as typed
                    before.any { it in SLANG } ||
                    // "panel's decision" must not lose its 's
                    (before.size == 1 && rest.size == 1 && before[0].length > 2 &&
                        (before[0].endsWith("'s") || before[0].endsWith("’s")) &&
                        rest[0].lowercase() == before[0].dropLast(2)) ||
                    (before.size == 1 && '\'' in before[0] && rest.size == 2) ||
                    (before.size == 1 && rest.size >= 2 && distance(before[0], rest.joinToString("").lowercase()) > 3) ||
                    (rest.any { '-' in it } && before.none { '-' in it }))) {
                keep(i1, j1)
                return
            }
            if (i1 - i0 == 1 && j1 - j0 >= 3) {
                // one word blown up into several is usually a guess: keep what was typed
                out[j0] = a[i0]
                for (k in j0 + 1 until j1) out[k] = ""
            } else if (i1 == i0 && (j0 until j1).all { c[it].equals("the", true) }) {
                // the models like to slip in an extra "the"
                for (k in j0 until j1) out[k] = ""
            } else if (i1 - i0 == j1 - j0) {
                for (k in 0 until i1 - i0) out[j0 + k] = lead(a[i0 + k]) + c[j0 + k] + tail(a[i0 + k]).ifEmpty { added(j0 + k) }
            } else if (i1 > i0) {
                val mark = tail(a[i1 - 1])
                if (j1 > j0 && mark.isNotEmpty()) out[j1 - 1] = c[j1 - 1] + mark
                else if (j1 == j0 && j0 > 0 && mark.isNotEmpty()) out[j0 - 1] = core(out[j0 - 1]) + mark
            }
        }
        while (i < a.size && j < c.size) {
            if (same(i, j)) {
                gap(i, j)
                out[j] = lead(a[i]) + c[j] + tail(a[i]).ifEmpty { added(j) }
                i++; j++; i0 = i; j0 = j
            } else if (t[i + 1][j] >= t[i][j + 1]) i++ else j++
        }
        gap(a.size, c.size)
        out.removeAll { it.isEmpty() }
        // a missing end mark is a question mark only when the sentence is worded as a question
        if (out.isNotEmpty() && tail(a.last()).isEmpty() && out.last().last() in ".?!")
            out[out.size - 1] = out.last().dropLast(1) + endMark(old)
        val result = articles(out.joinToString(" "))
        return if (old.first().isUpperCase()) result.replaceFirstChar { it.uppercaseChar() } else result
    }

    private val SLANG = setOf("u", "ur", "r", "ya", "yo", "bro", "pls", "plz", "thx", "lol", "gonna", "wanna")
    private val NEGATION = Regex("\\b(not|no|never|nothing|cannot|cant|dont|wont|isnt|arent|didnt|doesnt|wasnt|wouldnt|couldnt|shouldnt|havent|hasnt|\\w+n['’]t)\\b",
        RegexOption.IGNORE_CASE)

    // how many letters must change to turn one spelling into another
    private fun distance(x: String, y: String): Int {
        var row = IntArray(y.length + 1) { it }
        for (i in 1..x.length) {
            val next = IntArray(y.length + 1)
            next[0] = i
            for (j in 1..y.length)
                next[j] = minOf(next[j - 1] + 1, row[j] + 1, row[j - 1] + if (x[i - 1] == y[j - 1]) 0 else 1)
            row = next
        }
        return row[y.length]
    }

    // "an brilliant" becomes "a brilliant", "a apple" becomes "an apple"
    private fun articles(s: String) = s
        .replace(Regex("\\b([Aa])n (?!hour|honest|honou?r|heir)(?=[b-df-hj-np-tv-z][a-z])"), "$1 ")
        .replace(Regex("\\b([Aa]) (?!one\\b|once\\b|eu)(?=[aeio][a-z])"), "$1n ")

    // slips the small model misses; only patterns that have one sensible reading
    private val FIXES = listOf(
        Regex("\\bcant\\b") to "can't",
        Regex("\\bCant\\b") to "Can't",
        Regex("\\bwell (?=(need|have) to\\b)") to "we'll ",
        Regex("\\b([Ee])very body\\b(?! (of|part|type)\\b)") to "$1verybody",
        Regex("\\b(the|a|this|that|our|my) dead line\\b", RegexOption.IGNORE_CASE) to "$1 deadline"
    )

    private fun fixed(s: String) = FIXES.fold(s) { t, (find, put) -> find.replace(t, put) }

    /** Corrects sentence by sentence. Blocking: call from a background thread. */
    @Synchronized fun correct(c: Context, text: String): String {
        load(c)
        return Regex("[^.!?\\n]+(?:[.!?]+(?!\\s|$)[^.!?\\n]*)*[.!?]*").replace(text) { m ->
            val v = m.value
            val core = v.trim()
            if (core.length < 3) v
            else v.takeWhile { it.isWhitespace() } + sentence(fixed(core)) + v.takeLastWhile { it.isWhitespace() }
        }
    }
}
