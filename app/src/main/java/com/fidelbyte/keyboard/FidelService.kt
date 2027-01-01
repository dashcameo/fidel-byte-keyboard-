package com.fidelbyte.keyboard

import android.content.SharedPreferences
import android.content.res.AssetManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class K(
    val label: String,
    val w: Float = 1f,
    val style: Int = 0,
    val alts: List<String> = emptyList(),
    val rep: Boolean = false,
    val tall: Boolean = false,
    val pick: ((String) -> Unit)? = null,
    val tap: () -> Unit
)

// A selectable font: either a file in assets/fonts or a built-in Android family
class FontOpt(val id: String, val name: String, val asset: String?, val family: String?)

object FontCat {
    val AM: List<FontOpt> = listOf(
        FontOpt("am_system", "System Ethiopic", null, "sans-serif"),
        FontOpt("am_noto_sans", "Noto Sans Ethiopic", "fonts/NotoSansEthiopic.ttf", null),
        FontOpt("am_noto_serif", "Noto Serif Ethiopic", "fonts/NotoSerifEthiopic.ttf", null),
        FontOpt("am_abyssinica", "Abyssinica SIL", "fonts/AbyssinicaSIL.ttf", null),
        FontOpt("am_system_serif", "System Serif", null, "serif")
    )

    val EN: List<FontOpt> = listOf(
        FontOpt("en_inter", "Inter", "fonts/Inter.ttf", null),
        FontOpt("en_roboto", "Roboto", "fonts/Roboto.ttf", null),
        FontOpt("en_opensans", "Open Sans", "fonts/OpenSans.ttf", null),
        FontOpt("en_poppins", "Poppins", "fonts/Poppins.ttf", null),
        FontOpt("en_montserrat", "Montserrat", "fonts/Montserrat.ttf", null),
        FontOpt("en_nunito", "Nunito", "fonts/Nunito.ttf", null),
        FontOpt("en_lora", "Lora", "fonts/Lora.ttf", null),
        FontOpt("en_jbmono", "JetBrains Mono", "fonts/JetBrainsMono.ttf", null),
        FontOpt("en_system", "System Sans", null, "sans-serif"),
        FontOpt("en_system_serif", "System Serif", null, "serif"),
        FontOpt("en_mono", "Monospace", null, "monospace")
    )
}

// Hunspell dictionaries (.dic + .aff files in assets/dict). Loaded once in the background.
object Lex {
    @Volatile var enWords: Array<String> = emptyArray()
    @Volatile var amKeys: Array<String> = emptyArray()
    @Volatile var amWords: Array<String> = emptyArray()
    @Volatile var loaded = false
    // Emoji by name or keyword, in all four languages (Unicode CLDR data)
    @Volatile var emoji: Map<String, String> = emptyMap()

    // Frequency rank of each word (0 = most common), from the Leipzig Corpora Collection
    @Volatile private var enRank: Map<String, Int> = emptyMap()
    @Volatile private var amRank: Map<String, Int> = emptyMap()

    private fun readRank(am: AssetManager, path: String): Map<String, Int> =
        readLines(am, path).withIndex().associate { it.value to it.index }

    // Tigrinya and Afaan Oromoo lists, most common word first
    @Volatile private var tiWords: List<String> = emptyList()
    @Volatile private var omWords: List<String> = emptyList()

    private fun readNext(am: AssetManager, path: String): Map<String, List<String>> =
        readLines(am, path).filter { '\t' in it }
            .associate { it.substringBefore('\t') to it.substringAfter('\t').split(' ') }

    // Next words: looks up the last two words, then just the last one
    @Volatile private var tiNext: Map<String, List<String>> = emptyMap()
    @Volatile private var amNext: Map<String, List<String>> = emptyMap()
    @Volatile private var omNext: Map<String, List<String>> = emptyMap()

    fun next(code: String, before: String): List<String> {
        val table = when (code) { "am" -> amNext; "ti" -> tiNext; "om" -> omNext; else -> return emptyList() }
        if (!before.endsWith(" ")) return emptyList()
        // only words since the last full stop, comma or new line count
        val words = before.lowercase().replace('\u2019', '\'')
            .split('.', ',', '!', '?', ';', ':', '\n', '።', '፣', '፤', '፥', '፧').last().trim().split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val pair = if (words.size > 1) table[words[words.size - 2] + " " + words.last()] else null
        return ((pair ?: emptyList()) + (table[words.last()] ?: emptyList())).distinct()
    }

    fun other(tigrinya: Boolean, prefix: String, limit: Int): List<String> =
        (if (tigrinya) tiWords else omWords).asSequence()
            .filter { it.startsWith(prefix) && it != prefix }.take(limit).toList()

    private fun knownEn(w: String) = enWords.binarySearch(w) >= 0 ||
        (enRank[w] ?: Int.MAX_VALUE) < (if (enWords.isEmpty()) 30000 else 5000)

    fun canSpell() = enWords.isNotEmpty() || enRank.isNotEmpty()

    // Most common dictionary word one edit away from a misspelled word, or null
    fun correctEn(w: String): String? {
        if (!canSpell() || knownEn(w)) return null
        val abc = 'a'..'z'
        val found = HashSet<String>()
        // swapped letters are the most likely slip, so they are tried first
        for (i in 0 until w.length - 1) {
            val s = w.substring(0, i) + w[i + 1] + w[i] + w.substring(i + 2)
            if (knownEn(s)) return s
        }
        for (i in 0..w.length) {
            val a = w.substring(0, i)
            val b = w.substring(i)
            if (b.isNotEmpty()) {
                found.add(a + b.drop(1))
                for (c in abc) found.add(a + c + b.drop(1))
            }
            for (c in abc) found.add(a + c + b)
        }
        return found.filter { it.length > 1 && knownEn(it) }.minByOrNull { enRank[it] ?: Int.MAX_VALUE }
    }

    private class Rule(val strip: String, val add: String, val cond: Regex?)

    // Folds every Ge'ez syllable to its family base so any vowel order matches
    fun fold(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) {
            if (c.code in 0x1200..0x135F) sb.append((0x1200 + (((c.code - 0x1200) shr 3) shl 3)).toChar())
            else sb.append(c)
        }
        return sb.toString()
    }

    private fun readLines(am: AssetManager, path: String): List<String> {
        return try {
            am.open(path).bufferedReader(Charsets.UTF_8).use { it.readLines() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    // Reads SFX / PFX rules (with their conditions). Returns false when the file uses long or numeric flags.
    private fun readRules(
        lines: List<String>,
        suffix: HashMap<Char, ArrayList<Rule>>,
        prefix: HashMap<Char, ArrayList<Rule>>
    ): Boolean {
        var simple = true
        for (raw in lines) {
            val t = raw.trim()
            if (t.startsWith("FLAG ")) simple = false
            if (!(t.startsWith("SFX ") || t.startsWith("PFX "))) continue
            val parts = t.split(Regex("\\s+"))
            if (parts.size < 5) continue
            val flag = parts[1].firstOrNull() ?: continue
            val strip = if (parts[2] == "0") "" else parts[2]
            val add = if (parts[3] == "0") "" else parts[3].substringBefore("/")
            val c = parts[4]
            val isSfx = parts[0] == "SFX"
            val cond: Regex? = if (c == ".") null else try {
                Regex(if (isSfx) "(?:" + c + ")$" else "^(?:" + c + ")")
            } catch (e: Exception) {
                null
            }
            val rule = Rule(strip, add, cond)
            val map = if (isSfx) suffix else prefix
            map.getOrPut(flag) { ArrayList() }.add(rule)
        }
        return simple
    }

    private fun expand(
        w: String,
        flags: String,
        suffix: Map<Char, ArrayList<Rule>>,
        prefix: Map<Char, ArrayList<Rule>>,
        out: MutableSet<String>
    ) {
        out.add(w)
        for (f in flags) {
            val sr = suffix[f]
            if (sr != null) {
                for (r in sr) {
                    val c = r.cond
                    if (c != null && !c.containsMatchIn(w)) continue
                    if (!w.endsWith(r.strip)) continue
                    out.add(w.substring(0, w.length - r.strip.length) + r.add)
                }
            }
            val pr = prefix[f]
            if (pr != null) {
                for (r in pr) {
                    val c = r.cond
                    if (c != null && !c.containsMatchIn(w)) continue
                    if (!w.startsWith(r.strip)) continue
                    out.add(r.add + w.substring(r.strip.length))
                }
            }
        }
    }

    fun load(am: AssetManager) {
        if (loaded) return
        loaded = true
        try {
            emoji = readLines(am, "dict/emoji.tsv").filter { '\t' in it }
                .associate { it.substringBefore('\t') to it.substringAfter('\t') }
        } catch (e: Throwable) { }
        try { enRank = readRank(am, "dict/freq_en.txt") } catch (e: Throwable) { }
        try { amRank = readRank(am, "dict/freq_am.txt") } catch (e: Throwable) { }
        try { tiWords = readLines(am, "dict/freq_ti.txt") } catch (e: Throwable) { }
        try { omWords = readLines(am, "dict/freq_om.txt") } catch (e: Throwable) { }
        try { tiNext = readNext(am, "dict/next_ti.txt") } catch (e: Throwable) { }
        try { amNext = readNext(am, "dict/next_am.txt") } catch (e: Throwable) { }
        try {
            omNext = readNext(am, "dict/next_om.txt")
        } catch (e: Throwable) { }
        try { loadEnglish(am) } catch (e: Throwable) { }
        try { loadAmharic(am) } catch (e: Throwable) { }
    }

    private fun loadEnglish(am: AssetManager) {
        var dic: List<String> = emptyList()
        var aff: List<String> = emptyList()
        for (n in listOf("en_US", "en")) {
            dic = readLines(am, "dict/" + n + ".dic")
            if (dic.isNotEmpty()) {
                aff = readLines(am, "dict/" + n + ".aff")
                break
            }
        }
        if (dic.isEmpty()) return

        val suffix = HashMap<Char, ArrayList<Rule>>()
        val prefix = HashMap<Char, ArrayList<Rule>>()
        val useAffix = readRules(aff, suffix, prefix)
        val set = HashSet<String>()
        for ((i, raw) in dic.withIndex()) {
            var line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            if (i == 0 && line.all { it.isDigit() }) continue
            val cut = line.indexOfFirst { it == '\t' || it == ' ' }
            if (cut > 0) line = line.substring(0, cut)
            val slash = line.indexOf('/')
            val w = if (slash >= 0) line.substring(0, slash) else line
            val flags = if (slash >= 0) line.substring(slash + 1) else ""
            if (w.length < 2 || w.length > 24) continue
            if (!w[0].isLowerCase()) continue // skip names and acronyms
            if (!w.all { it.isLetter() || it == '\'' || it == '-' }) continue
            val forms = LinkedHashSet<String>()
            if (useAffix && flags.isNotEmpty()) expand(w, flags, suffix, prefix, forms) else forms.add(w)
            for (f in forms) {
                // drop generated possessives such as "word's"
                if (f.length in 2..28 && (!f.contains('\'') || w.contains('\''))) set.add(f)
            }
        }
        enWords = set.sorted().toTypedArray()
    }

    private fun loadAmharic(am: AssetManager) {
        var dic: List<String> = emptyList()
        var aff: List<String> = emptyList()
        for (n in listOf("am_ET", "am")) {
            dic = readLines(am, "dict/" + n + ".dic")
            if (dic.isNotEmpty()) {
                aff = readLines(am, "dict/" + n + ".aff")
                break
            }
        }

        val suffix = HashMap<Char, ArrayList<Rule>>()
        val prefix = HashMap<Char, ArrayList<Rule>>()
        val useAffix = readRules(aff, suffix, prefix)
        val set = HashSet<String>()
        for ((i, raw) in dic.withIndex()) {
            var line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            if (i == 0 && line.all { it.isDigit() }) continue
            val cut = line.indexOfFirst { it == '\t' || it == ' ' }
            if (cut > 0) line = line.substring(0, cut)
            val slash = line.indexOf('/')
            val w = if (slash >= 0) line.substring(0, slash) else line
            val flags = if (slash >= 0) line.substring(slash + 1) else ""
            if (w.length < 2 || w.length > 24) continue
            val forms = LinkedHashSet<String>()
            if (useAffix && flags.isNotEmpty()) expand(w, flags, suffix, prefix, forms) else forms.add(w)
            for (f in forms) {
                if (f.length in 2..28 && f.all { it.code in 0x1200..0x135F }) set.add(f)
            }
        }
        // common words from the corpus, even without a Hunspell file
        for (w in amRank.keys) if (w.length in 2..28) set.add(w)
        val pairs = set.map { fold(it) to it }.sortedBy { it.first }
        amWords = pairs.map { it.second }.toTypedArray()
        amKeys = pairs.map { it.first }.toTypedArray()
    }

    private fun lower(keys: Array<String>, p: String): Int {
        var lo = 0
        var hi = keys.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (keys[mid].compareTo(p) < 0) lo = mid + 1 else hi = mid
        }
        return lo
    }

    // Keeps the best [limit] words while looking at every match, not just the first few thousand
    private fun best(found: ArrayList<String>, w: String, limit: Int, order: Comparator<String>) {
        if (limit <= 0 || (found.size >= limit && order.compare(w, found[found.size - 1]) >= 0)) return
        val at = found.binarySearch(w, order)
        if (at < 0) found.add(-at - 1, w)
        if (found.size > limit) found.removeAt(found.size - 1)
    }

    /** Typed letters must match exactly; a last letter still in 6th order may take any vowel. */
    fun amFits(word: String, p: String): Boolean {
        if (p.isEmpty() || word.length < p.length) return false
        val n = p.length - 1
        if (!word.regionMatches(0, p, 0, n)) return false
        val open = p[n].code in 0x1200..0x135F && ((p[n].code - 0x1200) and 7) == 5
        return word[n] == p[n] || (open && fold(word[n].toString()) == fold(p[n].toString()))
    }

    fun enPrefix(p: String, limit: Int): List<String> {
        val words = enWords
        if (words.isEmpty() || p.isEmpty()) return emptyList()
        val q = p.lowercase()
        val order = compareBy<String>({ enRank[it] ?: Int.MAX_VALUE }, { it.length }, { it })
        var i = lower(words, q)
        val found = ArrayList<String>()
        while (i < words.size && words[i].startsWith(q)) {
            if (words[i].length > q.length) best(found, words[i], limit, order)
            i++
        }
        return found
    }

    fun amPrefix(p: String, limit: Int): List<String> {
        val keys = amKeys
        val words = amWords
        if (keys.isEmpty() || p.isEmpty() || keys.size != words.size) return emptyList()
        val q = fold(p)
        val order = compareBy<String>({ amRank[it] ?: Int.MAX_VALUE }, { it.length }, { it })
        var i = lower(keys, q)
        val found = ArrayList<String>()
        while (i < keys.size && keys[i].startsWith(q)) {
            val w = words[i]
            if (w != p && amFits(w, p)) best(found, w, limit, order)
            i++
        }
        return found
    }
}

object D {
    // Set from assets before EM is first read, so the glyph checks include this font
    @Volatile var emojiTf: Typeface? = null


    // Each theme: listOf(name, bgHex, keyBgHex, textHex, accentHex)
    val TH: List<List<String>> = listOf(
        listOf("Sky Cloud", "#E2E8F0", "#FFFFFF", "#0F172A", "#0284C7"),
        listOf("Aqua Night", "#0D0F14", "#1B1F27", "#F8FAFC", "#38BDF8"),
        listOf("Axum Bronze", "#17120E", "#261E18", "#FEF3C7", "#F59E0B"),
        listOf("Indigo Ink", "#111326", "#1D2142", "#EEF2FF", "#60A5FA"),
        listOf("Rift Sunset", "#191012", "#2B1B1F", "#FFE4E6", "#FB7185"),
        listOf("Lavender Mist", "#EDE9FE", "#FFFFFF", "#2E1065", "#7C3AED"),
        listOf("Cyber Lime", "#0B140E", "#142419", "#ECFDF5", "#4ADE80"),
        listOf("Parchment", "#F5EFE6", "#FFFDF9", "#292524", "#B45309"),
        listOf("Cobalt Night", "#0A101F", "#15203B", "#EFF6FF", "#3B82F6"),
        listOf("Mint Breeze", "#ECFDF5", "#FFFFFF", "#064E3B", "#10B981"),
        listOf("Obsidian Gold", "#121316", "#22252C", "#F8FAFC", "#EAB308"),
        listOf("Crimson Velvet", "#180C10", "#29141B", "#FFF1F2", "#F43F5E"),
        listOf("Emerald Forest", "#091510", "#12261E", "#ECFDF5", "#34D399"),
        listOf("Sunset Amber", "#1A120B", "#2C1F14", "#FFFBEB", "#FB923C"),
        listOf("Slate Minimal", "#18181B", "#27272A", "#FAFAFA", "#38BDF8"),
        listOf("Royal Amethyst", "#140E1F", "#231936", "#F5F3FF", "#A78BFA"),
        listOf("Coral Reef", "#161113", "#261D21", "#FFF1F2", "#FB7185"),
        listOf("Glacier White", "#F8FAFC", "#FFFFFF", "#0F172A", "#0EA5E9"),
        listOf("Midnight Teal", "#091416", "#122529", "#F0FDFA", "#2DD4BF"),
        listOf("Carbon Steel", "#111315", "#1E2124", "#F1F5F9", "#38BDF8")
    ).filter { it[0] !in EthioThemes.REMOVED } + EthioThemes.LIST

    val ROWS: List<List<Char>> = listOf(
        listOf('ሀ', 'ለ', 'መ', 'ረ', 'ሰ', 'ሸ', 'ቀ', 'በ', 'ተ', 'ቸ'),
        listOf('ነ', 'ኘ', 'አ', 'ከ', 'ወ', 'ዘ', 'የ', 'ደ', 'ጀ'),
        listOf('ገ', 'ጠ', 'ጰ', 'ጸ', 'ፈ', 'ፐ')
    )

    // Tigrinya uses the same first two rows; its third row adds ቐ and ኸ as their own keys
    val TI_ROW3: List<Char> = listOf('ገ', 'ጠ', 'ጰ', 'ጸ', 'ፈ', 'ፐ', 'ቐ', 'ኸ')
    val TI_X: Map<Char, List<Int>> = mapOf('ቐ' to listOf(0x1258), 'ኸ' to listOf(0x12C0))

    // Homophone groups (long-press popup + vowel strip). First item is the key's own base.
    val G: List<List<Int>> = listOf(
        listOf(0x1200, 0x1210, 0x1280), // ሀ, ሐ, ኀ
        listOf(0x1230, 0x1220),         // ሰ, ሠ
        listOf(0x1260, 0x1268),         // በ, ቨ
        listOf(0x12A0, 0x12D0),         // አ, ዐ
        listOf(0x12A8, 0x12B8),         // ከ, ኸ
        listOf(0x12D8, 0x12E0),         // ዘ, ዠ
        listOf(0x1320, 0x1328),         // ጠ, ጨ
        listOf(0x1338, 0x1340)          // ጸ, ፀ
    )

    // Extra labialized families offered in the long-press popup
    val X: Map<Char, List<Int>> = mapOf(
        'ሀ' to listOf(0x1288), // ኈ
        'ቀ' to listOf(0x1248), // ቈ
        'ከ' to listOf(0x12B0), // ኰ
        'ገ' to listOf(0x1310)  // ጐ
    )

    val LAB: Map<Char, String> = mapOf(
        'ሀ' to "ሐ•ኀ",
        'ሰ' to "ሠ",
        'በ' to "ቨ",
        'አ' to "ዐ",
        'ከ' to "ኸ",
        'ዘ' to "ዠ",
        'ጠ' to "ጨ",
        'ጸ' to "ፀ"
    )

    // Eighth-order (labialized "wa") form for each family; only the families that really have one
    val EIGHTH: Map<Int, Int> = mapOf(
        0x12B8 to 0x12C3, // ኸ -> ዃ
        0x1208 to 0x120F, 0x1210 to 0x1217, 0x1218 to 0x121F, 0x1220 to 0x1227,
        0x1228 to 0x122F, 0x1230 to 0x1237, 0x1238 to 0x123F, 0x1240 to 0x124B,
        0x1260 to 0x1267, 0x1268 to 0x126F, 0x1270 to 0x1277, 0x1278 to 0x127F,
        0x1280 to 0x128B, 0x1290 to 0x1297, 0x1298 to 0x129F, 0x12A0 to 0x12A7,
        0x12A8 to 0x12B3, 0x12D8 to 0x12DF, 0x12E0 to 0x12E7, 0x12F0 to 0x12F7,
        0x1300 to 0x1307, 0x1308 to 0x1313, 0x1320 to 0x1327, 0x1328 to 0x132F,
        0x1330 to 0x1337, 0x1338 to 0x133F, 0x1348 to 0x134F, 0x1350 to 0x1357
    )

    const val GZ = "፩፪፫፬፭፮፯፰፱፲"
    const val SUP = "⁰¹²³⁴⁵⁶⁷⁸⁹"

    val SA: Map<String, String> = mapOf(
        "," to "፣;\"'",
        "‚" to ",",
        "." to "።!?…",
        "-" to "–—•·",
        "/" to "\\|",
        "?" to "¿¡",
        "!" to "¡"
    )

    val EA: Map<Char, String> = mapOf(
        'a' to "àáâäãåāæ",
        'e' to "èéêëēėę",
        'i' to "ìíîïīį",
        'o' to "òóôöõøōœ",
        'u' to "ùúûüū",
        's' to "ßśš",
        'n' to "ñń",
        'c' to "çćč",
        'y' to "ÿý",
        'z' to "źżž"
    )

    // Built-in common Amharic words (the Hunspell list in assets/dict adds many more)
    val AM: List<String> = listOf(
        "ሠላም", "ሰላም", "ሕዝብ", "ሀገር", "ኢትዮጵያ", "አዲስ", "አበባ", "አዳማ", "እንዴት", "ነህ", "ነሽ", "ናችሁ",
        "ደህና", "እግዚአብሔር", "ይመስገን", "አመሰግናለሁ", "እባክህ", "እባክሽ", "ይቅርታ", "መልካም", "ቀን", "ሌሊት",
        "ጠዋት", "ምሽት", "ዛሬ", "ነገ", "ትናንት", "አሁን", "ሁልጊዜ", "በጣም", "ጥሩ", "ቆንጆ", "ፍቅር", "ቤተሰብ",
        "እናት", "አባት", "ወንድም", "እህት", "ልጅ", "ጓደኛ", "ሰው", "ስራ", "ትምህርት", "ቤት", "መጽሐፍ", "ቋንቋ",
        "አማርኛ", "ግዕዝ", "ፊደል", "ታሪክ", "ባህል", "ሙዚቃ", "ቡና", "እንጀራ", "ውሃ", "ምግብ", "ገንዘብ", "ብር",
        "ስልክ", "መልእክት", "ጊዜ", "ዓመት", "ወር", "ሳምንት", "ሰዓት", "ቦታ", "መንገድ", "ከተማ", "ዓለም", "ህይወት",
        "ተስፋ", "እውነት", "ሰማይ", "ምድር", "ፀሐይ", "ጨረቃ", "ኮከብ", "ዝናብ", "ንፋስ", "ተራራ", "ወንዝ", "ሐይቅ",
        "መጣ", "ሄደ", "አለ", "ነበር", "ይሆናል", "ፈለገ", "ወደደ", "አወቀ", "ሰማ", "አየ", "ተናገረ", "ጻፈ", "አነበበ",
        "እንደምን", "እንኳን", "አዎ", "አይደለም", "እሺ", "አይ", "ምን", "ማን", "የት", "መቼ", "ለምን", "ስንት", "የትኛው",
        "ምንድን", "ማነው", "እኔ", "አንተ", "አንቺ", "እሱ", "እሷ", "እኛ", "እናንተ", "እነሱ", "እርስዎ", "ራሴ", "ራሱ",
        "ሆነ", "አደረገ", "ሰጠ", "ወሰደ", "ጠየቀ", "መለሰ", "በላ", "ጠጣ", "ተኛ", "ነቃ", "ሰራ", "ተማረ", "አስተማረ",
        "ፈራ", "ሳቀ", "አለቀሰ", "ዘፈነ", "ጨፈረ", "ሮጠ", "ተራመደ", "ቆመ", "ተቀመጠ", "ገባ", "ወጣ", "ከፈተ", "ዘጋ",
        "ገዛ", "ሸጠ", "ከፈለ", "አገኘ", "ጠፋ", "ረሳ", "አስታወሰ", "አሰበ", "ተረዳ", "ጀመረ", "ጨረሰ", "ቀጠለ", "ቆየ",
        "ደወለ", "ላከ", "ተቀበለ", "ረዳ", "ወደቀ", "ተነሳ", "ጠበቀ", "ደረሰ", "ተመለሰ", "ሞከረ", "ተሳካ",
        "ሴት", "ወንድ", "ህፃን", "አያት", "አጎት", "አክስት", "ባል", "ሚስት", "ጎረቤት", "መምህር", "ተማሪ", "ሐኪም",
        "ገበሬ", "ነጋዴ", "ወታደር", "ሹፌር", "ክፍል", "በር", "መስኮት", "ጠረጴዛ", "ወንበር", "አልጋ", "መኪና", "አውቶቡስ",
        "ባቡር", "አውሮፕላን", "ብስክሌት", "መንደር", "ባህር", "ሜዳ", "ደን", "ዛፍ", "ሣር", "እንስሳ", "ውሻ", "ድመት",
        "ላም", "በሬ", "በግ", "ፍየል", "ፈረስ", "አህያ", "ግመል", "ዶሮ", "ወፍ", "አሳ", "ዝሆን", "አንበሳ",
        "ወጥ", "ሽሮ", "ቋንጣ", "ክትፎ", "ጥብስ", "ሻይ", "ወተት", "ጠጅ", "ቢራ", "ዳቦ", "ስጋ", "አትክልት", "ፍራፍሬ",
        "ሙዝ", "ብርቱካን", "ማንጎ", "አቮካዶ", "ሽንኩርት", "ቲማቲም", "ድንች", "ጎመን", "ቅቤ", "ማር", "ጨው", "ስኳር",
        "በርበሬ", "ሚጥሚጣ", "እንቁላል", "ሩዝ", "ፓስታ",
        "ከሰዓት", "ማታ", "ደቂቃ", "ሰኞ", "ማክሰኞ", "ረቡዕ", "ሐሙስ", "አርብ", "ቅዳሜ", "እሁድ",
        "መስከረም", "ጥቅምት", "ኅዳር", "ታኅሣሥ", "ጥር", "የካቲት", "መጋቢት", "ሚያዝያ", "ግንቦት", "ሰኔ", "ሐምሌ", "ነሐሴ", "ጳጉሜ",
        "አንድ", "ሁለት", "ሦስት", "አራት", "አምስት", "ስድስት", "ሰባት", "ስምንት", "ዘጠኝ", "አስር", "ሃያ", "ሠላሳ",
        "አርባ", "ሃምሳ", "ስድሳ", "ሰባ", "ሰማንያ", "ዘጠና", "መቶ", "ሺህ",
        "ትልቅ", "ትንሽ", "ረጅም", "አጭር", "መጥፎ", "አሮጌ", "ሞቃት", "ቀዝቃዛ", "ከባድ", "ቀላል", "ፈጣን", "ደስተኛ",
        "ሀዘን", "ጠንካራ", "ደካማ", "ሀብታም", "ድሃ", "ንፁህ", "ቆሻሻ", "ሩቅ", "ቅርብ", "ብዙ", "ጥቂት", "ሁሉ", "ሌላ",
        "ኦሮምኛ", "ትግርኛ", "እንግሊዝኛ", "ባንክ", "ገበያ", "ሱቅ", "ሆስፒታል", "ዩኒቨርሲቲ", "መንግሥት", "ሕግ",
        "ጦርነት", "ነፃነት", "ፍትህ", "ውሸት", "ጥላቻ", "ሕይወት", "ሞት", "ጤና", "በሽታ", "መድኃኒት", "ሃይማኖት",
        "መስጊድ", "ጸሎት", "አምላክ", "ኮምፒውተር", "ኢንተርኔት", "ደብዳቤ", "ጋዜጣ", "ዘፈን", "ጨዋታ", "ስፖርት",
        "ፊልም", "ስዕል", "ቀለም", "ነጭ", "ጥቁር", "ቀይ", "ሰማያዊ", "አረንጓዴ", "ቢጫ",
        "እና", "ወይም", "ግን", "ስለዚህ", "ምክንያቱም", "ከዚያ", "በኋላ", "በፊት", "ጋር", "ውስጥ", "ላይ", "ታች",
        "ፊት", "ጀርባ", "ጎን", "መካከል", "ዙሪያ", "ብቻ", "ደግሞ", "እንዲሁም", "አሁንም", "ዘወትር", "አንዳንድ",
        "ሁሉም", "ማንኛውም", "ምንም", "ማንም"
    ).distinct()

    val EN: List<String> = listOf(
        "the", "and", "you", "that", "was", "for", "are", "with", "his", "they", "this", "have",
        "from", "one", "had", "word", "but", "not", "what", "all", "were", "when", "your", "can",
        "said", "there", "use", "each", "which", "she", "how", "their", "will", "other", "about",
        "out", "many", "then", "them", "these", "some", "her", "would", "make", "like", "him",
        "into", "time", "has", "look", "two", "more", "write", "see", "number", "way", "could",
        "people", "than", "first", "water", "been", "call", "who", "now", "find", "long", "down",
        "day", "did", "get", "come", "made", "may", "part", "hello", "thanks", "thank", "please",
        "good", "morning", "night", "today", "tomorrow", "love", "family", "friend", "work", "home",
        "phone", "message", "keyboard", "elephant", "Ethiopia", "Addis", "Adama", "FidelByte",
        "because", "before", "after", "again", "always", "never", "sometimes", "really", "very",
        "great", "welcome", "sorry", "okay", "yes", "tonight", "yesterday", "going", "coming",
        "think", "know", "want", "need", "should", "maybe", "where", "while", "something",
        "everything", "anything", "someone", "everyone", "together", "important", "beautiful"
    ).distinct()

    // ---------- emoji ----------
    // Official Unicode groups and order (skin-tone variants left out), generated from unicode-emoji-json.
    // Emoji this phone cannot draw are filtered out.
    // Families typed as separate faces, so they never show as silhouettes
    val FACES = listOf("👨👩👦", "👨👩👧", "👨👩👧👦", "👨👩👦👦", "👨👩👧👧")

    val EM: List<Pair<String, List<String>>> by lazy {
        val paint = android.graphics.Paint().apply { typeface = emojiTf }
        val dull = setOf("\uD83D\uDC64", "\uD83D\uDC65") // flat silhouettes that vanish on dark themes
        listOf(
            "😀" to "😀 😃 😄 😁 😆 😅 🤣 😂 🙂 🙃 🫠 😉 😊 😇 🥰 😍 🤩 😘 😗 ☺️ 😚 😙 🥲 😋 😛 😜 🤪 😝 🤑 🤗 🤭 🫢 🫣 🤫 🤔 🫡 🤐 🤨 😐 😑 😶 🫥 😶‍🌫️ 😏 😒 🙄 😬 😮‍💨 🤥 🫨 🙂‍↔️ 🙂‍↕️ 😌 😔 😪 🤤 😴 🫩 😷 🤒 🤕 🤢 🤮 🤧 🥵 🥶 🥴 😵 😵‍💫 🤯 🤠 🥳 🥸 😎 🤓 🧐 😕 🫤 😟 🙁 ☹️ 😮 😯 😲 😳 🫪 🥺 🥹 😦 😧 😨 😰 😥 😢 😭 😱 😖 😣 😞 😓 😩 😫 🥱 😤 😡 😠 🤬 😈 👿 💀 ☠️ 💩 🤡 👹 👺 👻 👽 👾 🤖 😺 😸 😹 😻 😼 😽 🙀 😿 😾 🙈 🙉 🙊 💌 💘 💝 💖 💗 💓 💞 💕 💟 ❣️ 💔 ❤️‍🔥 ❤️‍🩹 ❤️ 🩷 🧡 💛 💚 💙 🩵 💜 🤎 🖤 🩶 🤍 💋 💯 💢 🫯 💥 💫 💦 💨 🕳️ 💬 👁️‍🗨️ 🗨️ 🗯️ 💭 💤",
            "👤" to "👶 🧒 👦 👧 🧑 👱 👨 🧔 🧔‍♂️ 🧔‍♀️ 👨‍🦰 👨‍🦱 👨‍🦳 👨‍🦲 👩 👩‍🦰 🧑‍🦰 👩‍🦱 🧑‍🦱 👩‍🦳 🧑‍🦳 👩‍🦲 🧑‍🦲 👱‍♀️ 👱‍♂️ 🧓 👴 👵 🙍 🙍‍♂️ 🙍‍♀️ 🙎 🙎‍♂️ 🙎‍♀️ 🙅 🙅‍♂️ 🙅‍♀️ 🙆 🙆‍♂️ 🙆‍♀️ 💁 💁‍♂️ 💁‍♀️ 🙋 🙋‍♂️ 🙋‍♀️ 🧏 🧏‍♂️ 🧏‍♀️ 🙇 🙇‍♂️ 🙇‍♀️ 🤦 🤦‍♂️ 🤦‍♀️ 🤷 🤷‍♂️ 🤷‍♀️ 🧑‍⚕️ 👨‍⚕️ 👩‍⚕️ 🧑‍🎓 👨‍🎓 👩‍🎓 🧑‍🏫 👨‍🏫 👩‍🏫 🧑‍⚖️ 👨‍⚖️ 👩‍⚖️ 🧑‍🌾 👨‍🌾 👩‍🌾 🧑‍🍳 👨‍🍳 👩‍🍳 🧑‍🔧 👨‍🔧 👩‍🔧 🧑‍🏭 👨‍🏭 👩‍🏭 🧑‍💼 👨‍💼 👩‍💼 🧑‍🔬 👨‍🔬 👩‍🔬 🧑‍💻 👨‍💻 👩‍💻 🧑‍🎤 👨‍🎤 👩‍🎤 🧑‍🎨 👨‍🎨 👩‍🎨 🧑‍✈️ 👨‍✈️ 👩‍✈️ 🧑‍🚀 👨‍🚀 👩‍🚀 🧑‍🚒 👨‍🚒 👩‍🚒 👮 👮‍♂️ 👮‍♀️ 🕵️ 🕵️‍♂️ 🕵️‍♀️ 💂 💂‍♂️ 💂‍♀️ 🥷 👷 👷‍♂️ 👷‍♀️ 🫅 🤴 👸 👳 👳‍♂️ 👳‍♀️ 👲 🧕 🤵 🤵‍♂️ 🤵‍♀️ 👰 👰‍♂️ 👰‍♀️ 🤰 🫃 🫄 🤱 👩‍🍼 👨‍🍼 🧑‍🍼 👼 🎅 🤶 🧑‍🎄 🦸 🦸‍♂️ 🦸‍♀️ 🦹 🦹‍♂️ 🦹‍♀️ 🧙 🧙‍♂️ 🧙‍♀️ 🧚 🧚‍♂️ 🧚‍♀️ 🧛 🧛‍♂️ 🧛‍♀️ 🧜 🧜‍♂️ 🧜‍♀️ 🧝 🧝‍♂️ 🧝‍♀️ 🧞 🧞‍♂️ 🧞‍♀️ 🧟 🧟‍♂️ 🧟‍♀️ 🧌 🫈 💆 💆‍♂️ 💆‍♀️ 💇 💇‍♂️ 💇‍♀️ 🚶 🚶‍♂️ 🚶‍♀️ 🚶‍➡️ 🚶‍♀️‍➡️ 🚶‍♂️‍➡️ 🧍 🧍‍♂️ 🧍‍♀️ 🧎 🧎‍♂️ 🧎‍♀️ 🧎‍➡️ 🧎‍♀️‍➡️ 🧎‍♂️‍➡️ 🧑‍🦯 🧑‍🦯‍➡️ 👨‍🦯 👨‍🦯‍➡️ 👩‍🦯 👩‍🦯‍➡️ 🧑‍🦼 🧑‍🦼‍➡️ 👨‍🦼 👨‍🦼‍➡️ 👩‍🦼 👩‍🦼‍➡️ 🧑‍🦽 🧑‍🦽‍➡️ 👨‍🦽 👨‍🦽‍➡️ 👩‍🦽 👩‍🦽‍➡️ 🏃 🏃‍♂️ 🏃‍♀️ 🏃‍➡️ 🏃‍♀️‍➡️ 🏃‍♂️‍➡️ 🧑‍🩰 💃 🕺 🕴️ 👯 👯‍♂️ 👯‍♀️ 🧖 🧖‍♂️ 🧖‍♀️ 🧗 🧗‍♂️ 🧗‍♀️ 🤺 🏇 ⛷️ 🏂 🏌️ 🏌️‍♂️ 🏌️‍♀️ 🏄 🏄‍♂️ 🏄‍♀️ 🚣 🚣‍♂️ 🚣‍♀️ 🏊 🏊‍♂️ 🏊‍♀️ ⛹️ ⛹️‍♂️ ⛹️‍♀️ 🏋️ 🏋️‍♂️ 🏋️‍♀️ 🚴 🚴‍♂️ 🚴‍♀️ 🚵 🚵‍♂️ 🚵‍♀️ 🤸 🤸‍♂️ 🤸‍♀️ 🤼 🤼‍♂️ 🤼‍♀️ 🤽 🤽‍♂️ 🤽‍♀️ 🤾 🤾‍♂️ 🤾‍♀️ 🤹 🤹‍♂️ 🤹‍♀️ 🧘 🧘‍♂️ 🧘‍♀️ 🛀 🛌 🧑‍🤝‍🧑 👭 👫 👬 💏 👩‍❤️‍💋‍👨 👨‍❤️‍💋‍👨 👩‍❤️‍💋‍👩 💑 👩‍❤️‍👨 👨‍❤️‍👨 👩‍❤️‍👩 👨‍👩‍👦 👨‍👩‍👧 👨‍👩‍👧‍👦 👨‍👩‍👦‍👦 👨‍👩‍👧‍👧 👨‍👨‍👦 👨‍👨‍👧 👨‍👨‍👧‍👦 👨‍👨‍👦‍👦 👨‍👨‍👧‍👧 👩‍👩‍👦 👩‍👩‍👧 👩‍👩‍👧‍👦 👩‍👩‍👦‍👦 👩‍👩‍👧‍👧 👨‍👦 👨‍👦‍👦 👨‍👧 👨‍👧‍👦 👨‍👧‍👧 👩‍👦 👩‍👦‍👦 👩‍👧 👩‍👧‍👦 👩‍👧‍👧 🗣️ 👤 👥 🫂 👪 🧑‍🧑‍🧒 🧑‍🧑‍🧒‍🧒 🧑‍🧒 🧑‍🧒‍🧒 👣 🫆",
            "✋" to "👋 🤚 🖐️ ✋ 🖖 🫱 🫲 🫳 🫴 🫷 🫸 👌 🤌 🤏 ✌️ 🤞 🫰 🤟 🤘 🤙 👈 👉 👆 🖕 👇 ☝️ 🫵 👍 👎 ✊ 👊 🤛 🤜 👏 🙌 🫶 👐 🤲 🤝 🙏 ✍️ 💅 🤳 💪 🦾 🦿 🦵 🦶 👂 🦻 👃 🧠 🫀 🫁 🦷 🦴 👀 👁️ 👅 👄 🫦",
            "🐶" to "🐵 🐒 🦍 🦧 🐶 🐕 🦮 🐕‍🦺 🐩 🐺 🦊 🦝 🐱 🐈 🐈‍⬛ 🦁 🐯 🐅 🐆 🐴 🫎 🫏 🐎 🦄 🦓 🦌 🦬 🐮 🐂 🐃 🐄 🐷 🐖 🐗 🐽 🐏 🐑 🐐 🐪 🐫 🦙 🦒 🐘 🦣 🦏 🦛 🐭 🐁 🐀 🐹 🐰 🐇 🐿️ 🦫 🦔 🦇 🐻 🐻‍❄️ 🐨 🐼 🦥 🦦 🦨 🦘 🦡 🐾 🦃 🐔 🐓 🐣 🐤 🐥 🐦 🐧 🕊️ 🦅 🦆 🦢 🦉 🦤 🪶 🦩 🦚 🦜 🪽 🐦‍⬛ 🪿 🐦‍🔥 🐸 🐊 🐢 🦎 🐍 🐲 🐉 🦕 🦖 🐳 🐋 🐬 🫍 🦭 🐟 🐠 🐡 🦈 🐙 🐚 🪸 🪼 🦀 🦞 🦐 🦑 🦪 🐌 🦋 🐛 🐜 🐝 🪲 🐞 🦗 🪳 🕷️ 🕸️ 🦂 🦟 🪰 🪱 🦠 💐 🌸 💮 🪷 🏵️ 🌹 🥀 🌺 🌻 🌼 🌷 🪻 🌱 🪴 🌲 🌳 🌴 🌵 🌾 🌿 ☘️ 🍀 🍁 🍂 🍃 🪹 🪺 🍄 🪾",
            "🍔" to "🍇 🍈 🍉 🍊 🍋 🍋‍🟩 🍌 🍍 🥭 🍎 🍏 🍐 🍑 🍒 🍓 🫐 🥝 🍅 🫒 🥥 🥑 🍆 🥔 🥕 🌽 🌶️ 🫑 🥒 🥬 🥦 🧄 🧅 🥜 🫘 🌰 🫚 🫛 🍄‍🟫 🫜 🍞 🥐 🥖 🫓 🥨 🥯 🥞 🧇 🧀 🍖 🍗 🥩 🥓 🍔 🍟 🍕 🌭 🥪 🌮 🌯 🫔 🥙 🧆 🥚 🍳 🥘 🍲 🫕 🥣 🥗 🍿 🧈 🧂 🥫 🍱 🍘 🍙 🍚 🍛 🍜 🍝 🍠 🍢 🍣 🍤 🍥 🥮 🍡 🥟 🥠 🥡 🍦 🍧 🍨 🍩 🍪 🎂 🍰 🧁 🥧 🍫 🍬 🍭 🍮 🍯 🍼 🥛 ☕ 🫖 🍵 🍶 🍾 🍷 🍸 🍹 🍺 🍻 🥂 🥃 🫗 🥤 🧋 🧃 🧉 🧊 🥢 🍽️ 🍴 🥄 🔪 🫙 🏺",
            "🚗" to "🌍 🌎 🌏 🌐 🗺️ 🗾 🧭 🏔️ ⛰️ 🛘 🌋 🗻 🏕️ 🏖️ 🏜️ 🏝️ 🏞️ 🏟️ 🏛️ 🏗️ 🧱 🪨 🪵 🛖 🏘️ 🏚️ 🏠 🏡 🏢 🏣 🏤 🏥 🏦 🏨 🏩 🏪 🏫 🏬 🏭 🏯 🏰 💒 🗼 🗽 ⛪ 🕌 🛕 🕍 ⛩️ 🕋 ⛲ ⛺ 🌁 🌃 🏙️ 🌄 🌅 🌆 🌇 🌉 ♨️ 🎠 🛝 🎡 🎢 💈 🎪 🚂 🚃 🚄 🚅 🚆 🚇 🚈 🚉 🚊 🚝 🚞 🚋 🚌 🚍 🚎 🚐 🚑 🚒 🚓 🚔 🚕 🚖 🚗 🚘 🚙 🛻 🚚 🚛 🚜 🏎️ 🏍️ 🛵 🦽 🦼 🛺 🚲 🛴 🛹 🛼 🚏 🛣️ 🛤️ 🛢️ ⛽ 🛞 🚨 🚥 🚦 🛑 🚧 ⚓ 🛟 ⛵ 🛶 🚤 🛳️ ⛴️ 🛥️ 🚢 ✈️ 🛩️ 🛫 🛬 🪂 💺 🚁 🚟 🚠 🚡 🛰️ 🚀 🛸 🛎️ 🧳 ⌛ ⏳ ⌚ ⏰ ⏱️ ⏲️ 🕰️ 🕛 🕧 🕐 🕜 🕑 🕝 🕒 🕞 🕓 🕟 🕔 🕠 🕕 🕡 🕖 🕢 🕗 🕣 🕘 🕤 🕙 🕥 🕚 🕦 🌑 🌒 🌓 🌔 🌕 🌖 🌗 🌘 🌙 🌚 🌛 🌜 🌡️ ☀️ 🌝 🌞 🪐 ⭐ 🌟 🌠 🌌 ☁️ ⛅ ⛈️ 🌤️ 🌥️ 🌦️ 🌧️ 🌨️ 🌩️ 🌪️ 🌫️ 🌬️ 🌀 🌈 🌂 ☂️ ☔ ⛱️ ⚡ ❄️ ☃️ ⛄ ☄️ 🔥 💧 🌊",
            "⚽" to "🎃 🎄 🎆 🎇 🧨 ✨ 🎈 🎉 🎊 🎋 🎍 🎎 🎏 🎐 🎑 🧧 🎀 🎁 🎗️ 🎟️ 🎫 🎖️ 🏆 🏅 🥇 🥈 🥉 ⚽ ⚾ 🥎 🏀 🏐 🏈 🏉 🎾 🥏 🎳 🏏 🏑 🏒 🥍 🏓 🏸 🥊 🥋 🥅 ⛳ ⛸️ 🎣 🤿 🎽 🎿 🛷 🥌 🎯 🪀 🪁 🔫 🎱 🔮 🪄 🎮 🕹️ 🎰 🎲 🧩 🧸 🪅 🪩 🪆 ♠️ ♥️ ♦️ ♣️ ♟️ 🃏 🀄 🎴 🎭 🖼️ 🎨 🧵 🪡 🧶 🪢",
            "💡" to "👓 🕶️ 🥽 🥼 🦺 👔 👕 👖 🧣 🧤 🧥 🧦 👗 👘 🥻 🩱 🩲 🩳 👙 👚 🪭 👛 👜 👝 🛍️ 🎒 🩴 👞 👟 🥾 🥿 👠 👡 🩰 👢 🪮 👑 👒 🎩 🎓 🧢 🪖 ⛑️ 📿 💄 💍 💎 🔇 🔈 🔉 🔊 📢 📣 📯 🔔 🔕 🎼 🎵 🎶 🎙️ 🎚️ 🎛️ 🎤 🎧 📻 🎷 🎺 🪊 🪗 🎸 🎹 🎻 🪕 🥁 🪘 🪇 🪈 🪉 📱 📲 ☎️ 📞 📟 📠 🔋 🪫 🔌 💻 🖥️ 🖨️ ⌨️ 🖱️ 🖲️ 💽 💾 💿 📀 🧮 🎥 🎞️ 📽️ 🎬 📺 📷 📸 📹 📼 🔍 🔎 🕯️ 💡 🔦 🏮 🪔 📔 📕 📖 📗 📘 📙 📚 📓 📒 📃 📜 📄 📰 🗞️ 📑 🔖 🏷️ 🪙 💰 🪎 💴 💵 💶 💷 💸 💳 🧾 💹 ✉️ 📧 📨 📩 📤 📥 📦 📫 📪 📬 📭 📮 🗳️ ✏️ ✒️ 🖋️ 🖊️ 🖌️ 🖍️ 📝 💼 📁 📂 🗂️ 📅 📆 🗒️ 🗓️ 📇 📈 📉 📊 📋 📌 📍 📎 🖇️ 📏 📐 ✂️ 🗃️ 🗄️ 🗑️ 🔒 🔓 🔏 🔐 🔑 🗝️ 🔨 🪓 ⛏️ ⚒️ 🛠️ 🗡️ ⚔️ 💣 🪃 🏹 🛡️ 🪚 🔧 🪛 🔩 ⚙️ 🗜️ ⚖️ 🦯 🔗 ⛓️‍💥 ⛓️ 🪝 🧰 🧲 🪜 🪏 ⚗️ 🧪 🧫 🧬 🔬 🔭 📡 💉 🩸 💊 🩹 🩼 🩺 🩻 🚪 🛗 🪞 🪟 🛏️ 🛋️ 🪑 🚽 🪠 🚿 🛁 🪤 🪒 🧴 🧷 🧹 🧺 🧻 🪣 🧼 🫧 🪥 🧽 🧯 🛒 🚬 ⚰️ 🪦 ⚱️ 🧿 🪬 🗿 🪧 🪪",
            "🔣" to "🏧 🚮 🚰 ♿ 🚹 🚺 🚻 🚼 🚾 🛂 🛃 🛄 🛅 ⚠️ 🚸 ⛔ 🚫 🚳 🚭 🚯 🚱 🚷 📵 🔞 ☢️ ☣️ ⬆️ ↗️ ➡️ ↘️ ⬇️ ↙️ ⬅️ ↖️ ↕️ ↔️ ↩️ ↪️ ⤴️ ⤵️ 🔃 🔄 🔙 🔚 🔛 🔜 🔝 🛐 ⚛️ 🕉️ ✡️ ☸️ ☯️ ✝️ ☦️ ☪️ ☮️ 🕎 🔯 🪯 ♈ ♉ ♊ ♋ ♌ ♍ ♎ ♏ ♐ ♑ ♒ ♓ ⛎ 🔀 🔁 🔂 ▶️ ⏩ ⏭️ ⏯️ ◀️ ⏪ ⏮️ 🔼 ⏫ 🔽 ⏬ ⏸️ ⏹️ ⏺️ ⏏️ 🎦 🔅 🔆 📶 🛜 📳 📴 ♀️ ♂️ ⚧️ ✖️ ➕ ➖ ➗ 🟰 ♾️ ‼️ ⁉️ ❓ ❔ ❕ ❗ 〰️ 💱 💲 ⚕️ ♻️ ⚜️ 🔱 📛 🔰 ⭕ ✅ ☑️ ✔️ ❌ ❎ ➰ ➿ 〽️ ✳️ ✴️ ❇️ ©️ ®️ ™️ 🫟 #️⃣ *️⃣ 0️⃣ 1️⃣ 2️⃣ 3️⃣ 4️⃣ 5️⃣ 6️⃣ 7️⃣ 8️⃣ 9️⃣ 🔟 🔠 🔡 🔢 🔣 🔤 🅰️ 🆎 🅱️ 🆑 🆒 🆓 ℹ️ 🆔 Ⓜ️ 🆕 🆖 🅾️ 🆗 🅿️ 🆘 🆙 🆚 🈁 🈂️ 🈷️ 🈶 🈯 🉐 🈹 🈚 🈲 🉑 🈸 🈴 🈳 ㊗️ ㊙️ 🈺 🈵 🔴 🟠 🟡 🟢 🔵 🟣 🟤 ⚫ ⚪ 🟥 🟧 🟨 🟩 🟦 🟪 🟫 ⬛ ⬜ ◼️ ◻️ ◾ ◽ ▪️ ▫️ 🔶 🔷 🔸 🔹 🔺 🔻 💠 🔘 🔳 🔲",
            "🏁" to "🇪🇹 🇪🇷 🇩🇯 🇸🇴 🇰🇪 🇸🇩 🇸🇸 🇺🇬 🇹🇿 🇷🇼 🇧🇮 🏁 🚩 🎌 🏴 🏳️ 🏳️‍🌈 🏳️‍⚧️ 🏴‍☠️ 🇦🇨 🇦🇩 🇦🇪 🇦🇫 🇦🇬 🇦🇮 🇦🇱 🇦🇲 🇦🇴 🇦🇶 🇦🇷 🇦🇸 🇦🇹 🇦🇺 🇦🇼 🇦🇽 🇦🇿 🇧🇦 🇧🇧 🇧🇩 🇧🇪 🇧🇫 🇧🇬 🇧🇭 🇧🇯 🇧🇱 🇧🇲 🇧🇳 🇧🇴 🇧🇶 🇧🇷 🇧🇸 🇧🇹 🇧🇻 🇧🇼 🇧🇾 🇧🇿 🇨🇦 🇨🇨 🇨🇩 🇨🇫 🇨🇬 🇨🇭 🇨🇮 🇨🇰 🇨🇱 🇨🇲 🇨🇳 🇨🇴 🇨🇵 🇨🇶 🇨🇷 🇨🇺 🇨🇻 🇨🇼 🇨🇽 🇨🇾 🇨🇿 🇩🇪 🇩🇬 🇩🇰 🇩🇲 🇩🇴 🇩🇿 🇪🇦 🇪🇨 🇪🇪 🇪🇬 🇪🇭 🇪🇸 🇪🇺 🇫🇮 🇫🇯 🇫🇰 🇫🇲 🇫🇴 🇫🇷 🇬🇦 🇬🇧 🇬🇩 🇬🇪 🇬🇫 🇬🇬 🇬🇭 🇬🇮 🇬🇱 🇬🇲 🇬🇳 🇬🇵 🇬🇶 🇬🇷 🇬🇸 🇬🇹 🇬🇺 🇬🇼 🇬🇾 🇭🇰 🇭🇲 🇭🇳 🇭🇷 🇭🇹 🇭🇺 🇮🇨 🇮🇩 🇮🇪 🇮🇱 🇮🇲 🇮🇳 🇮🇴 🇮🇶 🇮🇷 🇮🇸 🇮🇹 🇯🇪 🇯🇲 🇯🇴 🇯🇵 🇰🇬 🇰🇭 🇰🇮 🇰🇲 🇰🇳 🇰🇵 🇰🇷 🇰🇼 🇰🇾 🇰🇿 🇱🇦 🇱🇧 🇱🇨 🇱🇮 🇱🇰 🇱🇷 🇱🇸 🇱🇹 🇱🇺 🇱🇻 🇱🇾 🇲🇦 🇲🇨 🇲🇩 🇲🇪 🇲🇫 🇲🇬 🇲🇭 🇲🇰 🇲🇱 🇲🇲 🇲🇳 🇲🇴 🇲🇵 🇲🇶 🇲🇷 🇲🇸 🇲🇹 🇲🇺 🇲🇻 🇲🇼 🇲🇽 🇲🇾 🇲🇿 🇳🇦 🇳🇨 🇳🇪 🇳🇫 🇳🇬 🇳🇮 🇳🇱 🇳🇴 🇳🇵 🇳🇷 🇳🇺 🇳🇿 🇴🇲 🇵🇦 🇵🇪 🇵🇫 🇵🇬 🇵🇭 🇵🇰 🇵🇱 🇵🇲 🇵🇳 🇵🇷 🇵🇸 🇵🇹 🇵🇼 🇵🇾 🇶🇦 🇷🇪 🇷🇴 🇷🇸 🇷🇺 🇸🇦 🇸🇧 🇸🇨 🇸🇪 🇸🇬 🇸🇭 🇸🇮 🇸🇯 🇸🇰 🇸🇱 🇸🇲 🇸🇳 🇸🇷 🇸🇹 🇸🇻 🇸🇽 🇸🇾 🇸🇿 🇹🇦 🇹🇨 🇹🇩 🇹🇫 🇹🇬 🇹🇭 🇹🇯 🇹🇰 🇹🇱 🇹🇲 🇹🇳 🇹🇴 🇹🇷 🇹🇹 🇹🇻 🇹🇼 🇺🇦 🇺🇲 🇺🇳 🇺🇸 🇺🇾 🇺🇿 🇻🇦 🇻🇨 🇻🇪 🇻🇬 🇻🇮 🇻🇳 🇻🇺 🇼🇫 🇼🇸 🇽🇰 🇾🇪 🇾🇹 🇿🇦 🇿🇲 🇿🇼 🏴󠁧󠁢󠁥󠁮󠁧󠁿 🏴󠁧󠁢󠁳󠁣󠁴󠁿 🏴󠁧󠁢󠁷󠁬󠁳󠁿",
        ).map { (icon, all) ->
            icon to all.split(" ").filter {
                it !in dull && !sameSex(it) && !hidden(it) && (Build.VERSION.SDK_INT < 23 || paint.hasGlyph(it))
            } + (if (icon == "\uD83D\uDC64") FACES else emptyList())
        }
    }

    // Rainbow and transgender flags, the transgender symbol
    fun hidden(e: String): Boolean {
        val plain = e.replace("\uFE0F", "")
        if (plain == "\uD83C\uDFF3\u200D\uD83C\uDF08" || plain == "\uD83C\uDFF3\u200D\u26A7") return true
        if (plain == "\u26A7") return true // transgender symbol
        return false
    }

    // Same-gender couples, kisses and two-parent families are left out
    private fun sameSex(e: String): Boolean {
        val p = e.replace("\uFE0F", "").split("\u200D")
        val adult = p.size >= 3 && (p[0] == "👨" || p[0] == "👩")
        return adult && (p[1] == p[0] || (p[1] == "❤" && p.last() == p[0]))
    }

    val symAlts: Map<String, List<String>> = mapOf(
        "1" to listOf("1", "¹", "½", "⅓", "¼", "⅛", "፩"),
        "2" to listOf("2", "²", "⅔", "፪"),
        "3" to listOf("3", "³", "¾", "⅜", "፫"),
        "4" to listOf("4", "⁴", "፬"),
        "5" to listOf("5", "⁵", "⅝", "፭"),
        "6" to listOf("6", "⁶", "፮"),
        "7" to listOf("7", "⁷", "⅞", "፯"),
        "8" to listOf("8", "⁸", "፰"),
        "9" to listOf("9", "⁹", "፱"),
        "0" to listOf("0", "⁰", "°", "∅", "፲"),
        "$" to listOf("$", "€", "£", "¥", "₹", "¢", "฿"),
        "-" to listOf("-", "–", "—", "_", "·"),
        "+" to listOf("+", "±", "×", "÷", "="),
        "(" to listOf("(", "[", "{", "<", "«"),
        ")" to listOf(")", "]", "}", ">", "»"),
        "\"" to listOf("\"", "“", "”", "„", "«", "»"),
        "'" to listOf("'", "‘", "’", "‚"),
        ":" to listOf(":", "፡", "፥", "፦"),
        ";" to listOf(";", "፤"),
        "!" to listOf("!", "¡", "‼"),
        "?" to listOf("?", "¿", "፧", "⁉"),
        "," to listOf(",", "፣", "፤", "·"),
        "." to listOf(".", "።", "…", "፨"),
        "%" to listOf("%", "‰", "℅"),
        "/" to listOf("/", "\\", "|"),
        "=" to listOf("=", "≠", "≈", "≤", "≥"),
        "*" to listOf("*", "†", "‡", "•", "★")
    )

    fun sp(s: String): List<String> = s.map { it.toString() }

    fun valid(cp: Int): Boolean {
        if (cp !in 0x1200..0x137F) return false
        val ch = cp.toChar()
        return Character.isDefined(ch) && Character.getType(cp) != Character.UNASSIGNED.toInt()
    }
}

class FidelService : InputMethodService() {
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private lateinit var p: SharedPreferences
    private lateinit var body: LinearLayout
    private lateinit var strip: LinearLayout
    private lateinit var togBox: LinearLayout
    private lateinit var tray: LinearLayout
    private val togs = ArrayList<Pair<String, TextView>>()
    private var th = D.TH[1]
    private var tfAm: Typeface = Typeface.DEFAULT
    private var tfEn: Typeface = Typeface.DEFAULT
    private val fontCache = HashMap<String, Typeface?>()
    private var lang = "am"             // "am", "ti", "om" or "en"
    // Name on the EN key: ቃል → ማያ → ኒና → ቃል, moving on with every tap
    private val enNames = listOf("ቃል", "ማያ", "ኒና")
    private var enName = 0
    private fun countEnTap() {
        enName = (enName + 1) % enNames.size
    }

    private var ethLang = "am"          // the om/am/ti keyboard that EN/ቃል returns to
    private var downX = 0f
    private var layer = "abc"
    private var shift = 0
    private var auto = false
    private var capNext = false
    private var predSpace = false
    private var rendUp = false
    private var lastBase = -1
    private var lastStr = ""
    private var lastAutoSpace = false
    private var eTab = 1
    private val learned = HashMap<String, Int>()
    private var cfgStamp = ""
    private val h = Handler(Looper.getMainLooper())
    private var popup: PopupWindow? = null
    private var popItems = listOf<TextView>()
    private var hi = -1
    private var popSlick = false
    private var held = false
    private var showPredBar = false
    private val clipHistory = ArrayList<String>()
    private var lastAiOriginal: String? = null

    // ---------- fonts ----------
    private fun loadFont(o: FontOpt): Typeface? {
        if (fontCache.containsKey(o.id)) return fontCache[o.id]
        val f: Typeface? = when {
            o.asset != null -> try { Typeface.createFromAsset(assets, o.asset) } catch (e: Exception) { null }
            o.family != null -> Typeface.create(o.family, Typeface.NORMAL)
            else -> null
        }
        fontCache[o.id] = f
        return f
    }

    private fun effectiveFont(prefKey: String, list: List<FontOpt>, defaults: List<String>): FontOpt {
        val saved = p.getString(prefKey, null)
        val chosen = list.firstOrNull { it.id == saved }
        if (chosen != null && (Premium.isPremium(this) || chosen.id in Premium.FREE_FONTS) && loadFont(chosen) != null) return chosen
        for (d in defaults) {
            val o = list.firstOrNull { it.id == d }
            if (o != null && loadFont(o) != null) return o
        }
        return list.first { it.asset == null }
    }

    private fun isEth(s: String) = s.any { it.code in 0x1200..0x137F }
    private fun tfFor(s: String): Typeface = if (isEth(s)) tfAm else tfEn
    private fun boldOf(t: Typeface): Typeface = Typeface.create(t, Typeface.BOLD)

    // ---------- helpers ----------
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun col(i: Int) = Color.parseColor(th[i])

    private fun mix(a: Int, b: Int, t: Float): Int {
        val inv = 1f - t
        return Color.argb(
            (Color.alpha(a) * inv + Color.alpha(b) * t).toInt(),
            (Color.red(a) * inv + Color.red(b) * t).toInt(),
            (Color.green(a) * inv + Color.green(b) * t).toInt(),
            (Color.blue(a) * inv + Color.blue(b) * t).toInt()
        )
    }

    private fun onAcc(): Int {
        val lum = (0.299 * Color.red(col(4)) + 0.587 * Color.green(col(4)) + 0.114 * Color.blue(col(4))) / 255.0
        return if (lum > 0.4) Color.parseColor("#04141c") else Color.WHITE
    }

    private fun isDark(): Boolean {
        val c = col(1)
        val lum = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0
        return lum < 0.5
    }

    private fun rr(c: Int, r: Int = 10): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(c)
        g.cornerRadius = dp(r).toFloat()
        return g
    }

    // Key colour that stands out from the keyboard background
    private fun keyFace(style: Int): Int {
        val dark = isDark()
        return when {
            style == 2 -> col(4)
            style == 1 -> if (dark) mix(mix(col(2), col(3), 0.10f), col(1), 0.45f) else mix(col(2), col(3), 0.10f)
            else -> if (dark) mix(col(2), col(3), 0.12f) else col(2)
        }
    }

    // Raised key: face plus a darker lip at the bottom
    private fun keyDrawable(face: Int, radius: Int = 11): Drawable {
        val lip = mix(face, Color.BLACK, if (isDark()) 0.25f else 0.10f)
        val ld = LayerDrawable(arrayOf<Drawable>(rr(lip, radius), rr(face, radius)))
        ld.setLayerInset(1, 0, 0, 0, dp(1))
        return ld
    }

    private fun b(k: String, d: Boolean = true) = p.getBoolean(k, d)
    private fun keyLook(style: Int): Drawable {
        if (!b("borderless", false) || style == 2) return keyDrawable(keyFace(style))
        return android.graphics.drawable.StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), rr(mix(col(1), col(4), 0.3f), 11))
            addState(intArrayOf(), android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        }
    }

    private fun shiftIcon(on: Boolean): Drawable = object : Drawable() {
        private val pt = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        override fun draw(c: android.graphics.Canvas) {
            val x = bounds.exactCenterX()
            val y = bounds.exactCenterY()
            val rad = minOf(bounds.width(), bounds.height()) / 2f - dp(1)
            pt.style = android.graphics.Paint.Style.STROKE
            pt.strokeWidth = dp(2).toFloat()
            pt.strokeCap = android.graphics.Paint.Cap.ROUND
            pt.color = if (on) onAcc() else col(3)
            val h = rad * 0.37f
            c.drawLine(x, y + h, x, y - h, pt)
            c.drawLine(x, y - h, x - h * 0.8f, y - h * 0.2f, pt)
            c.drawLine(x, y - h, x + h * 0.8f, y - h * 0.2f, pt)
            if (shift == 2) c.drawLine(x - h * 0.8f, y + h * 1.4f, x + h * 0.8f, y + h * 1.4f, pt)
        }
        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(f: android.graphics.ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
    }

    private fun khDp() = p.getInt("kh", 56)
    private fun mode() = p.getString("mode", "sadis") ?: "sadis"
    private fun sh() = if (mode() == "sadis") 5 else 0
    private fun ch(base: Int) = (base + sh()).toChar().toString()
    private fun rb(c: Char) = 0x1200 + (((c.code - 0x1200) shr 3) shl 3)
    private fun geez() = lang == "am" || lang == "ti"
    private fun up() = !geez() && layer == "abc" && (shift > 0 || auto)
    private fun before(n: Int): String = currentInputConnection?.getTextBeforeCursor(n, 0)?.toString() ?: ""
    private fun word(): String =
        Regex("""[\u1200-\u135F]+$|[A-Za-z']+$""").find(before(30))?.value ?: ""

    // Vibrates and clicks by itself, so the keyboard's own switches work
    // even when the phone's system touch feedback is turned off.
    private fun fb(v: View) {
        if (b("vib")) {
            runCatching { vibrateKey() }
        }
        if (b("sound")) {
            val audio = getSystemService(AUDIO_SERVICE) as AudioManager
            // stay quiet when the phone is on silent or vibrate
            if (audio.ringerMode == AudioManager.RINGER_MODE_NORMAL)
                audio.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, 0.6f)
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateKey() {
        val motor = getSystemService(VIBRATOR_SERVICE) as android.os.Vibrator
        if (!motor.hasVibrator()) return
        if (Build.VERSION.SDK_INT < 26) { motor.vibrate(30L); return }
        val buzz = android.os.VibrationEffect.createOneShot(30, android.os.VibrationEffect.DEFAULT_AMPLITUDE)
        // media usage, so it still works when the system's touch vibration is off
        if (Build.VERSION.SDK_INT >= 33) motor.vibrate(
            buzz, android.os.VibrationAttributes.createForUsage(android.os.VibrationAttributes.USAGE_MEDIA))
        else motor.vibrate(buzz)
    }

    // ---------- lifecycle ----------
    override fun onCreate() {
        super.onCreate()
        D.emojiTf = try { Typeface.createFromAsset(assets, "fonts/NotoColorEmoji.ttf") } catch (e: Exception) { null }
        Thread { Lex.load(assets) }.start()
        runCatching { (getSystemService(AUDIO_SERVICE) as AudioManager).loadSoundEffects() }
    }

    override fun onCreateInputView(): View {
        p = getSharedPreferences("fb", MODE_PRIVATE)
        p.edit().remove("ai_key").apply() // the online fix was removed
        learned.clear()
        (p.getString("learn", "") ?: "").split("\n").forEach {
            val a = it.split("\t")
            if (a.size == 2) learned[a[0]] = a[1].toIntOrNull() ?: 1
        }
        return build()
    }

    override fun onEvaluateFullscreenMode() = false

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (::p.isInitialized) {
        val stamp = listOf("theme", "borderless", "kh", "mode", "fam", "fen", "rev").joinToString("|") { p.all[it].toString() }
            if (stamp != cfgStamp) {
                cfgStamp = stamp
                learned.clear()
                (p.getString("learn", "") ?: "").split("\n").forEach {
                    val a = it.split("\t")
                    if (a.size == 2) learned[a[0]] = a[1].toIntOrNull() ?: 1
                }
                setInputView(build())
            }
        }
        val cls = (info?.inputType ?: 0) and InputType.TYPE_MASK_CLASS
        layer = if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE || cls == InputType.TYPE_CLASS_DATETIME) "pad" else "abc"
        shift = 0
        lastBase = -1
        lastAutoSpace = false
        capNext = false
        if (::body.isInitialized) {
            render()
            afterEdit()
        }
    }

    override fun onUpdateSelection(a: Int, b2: Int, c: Int, d: Int, e: Int, f: Int) {
        super.onUpdateSelection(a, b2, c, d, e, f)
        if (::body.isInitialized) afterEdit()
    }

    private fun build(): View {
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val tn = p.getString("theme", null)?.takeIf { Premium.isPremium(this) || it in Premium.FREE_THEMES } ?: if (night) "Dark Mode" else "Sky Cloud"
        th = D.TH.firstOrNull { it[0] == tn } ?: D.TH[1]
        tfAm = loadFont(effectiveFont("fam", FontCat.AM, listOf("am_system"))) ?: Typeface.DEFAULT
        tfEn = loadFont(effectiveFont("fen", FontCat.EN, listOf("en_inter", "en_system"))) ?: Typeface.DEFAULT

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(col(1))
        if (Build.VERSION.SDK_INT >= 29) root.isForceDarkAllowed = false
        // Leave room only for the navigation bar this phone actually draws over the keyboard
        root.setPadding(dp(6), dp(6), dp(6), dp(6))
        root.setOnApplyWindowInsetsListener { v, insets ->
            @Suppress("DEPRECATION")
            val bar = if (Build.VERSION.SDK_INT >= 30)
                insets.getInsets(android.view.WindowInsets.Type.navigationBars()).bottom
            else insets.systemWindowInsetBottom
            v.setPadding(dp(6), dp(6), dp(6), dp(6) + bar)
            insets
        }

        tray = LinearLayout(this)
        tray.orientation = LinearLayout.VERTICAL
        tray.visibility = View.GONE
        root.addView(tray, LinearLayout.LayoutParams(MATCH, WRAP))

        strip = LinearLayout(this)
        strip.gravity = Gravity.CENTER_VERTICAL
        strip.minimumHeight = dp(42)
        root.addView(strip, LinearLayout.LayoutParams(MATCH, dp(42)))

        body = LinearLayout(this)
        body.orientation = LinearLayout.VERTICAL
        root.addView(body)

        render()
        refreshStrip()
        return root
    }

    // ---------- toolbar ----------
    private enum class VectorIcon { EMOJI, CHEVRON_RIGHT, CHEVRON_LEFT, PALETTE, CLIPBOARD, SETTINGS, AI }

    private fun vectorIconBtn(
        icon: VectorIcon,
        bgColor: Int = col(2),
        fgColor: Int = col(3),
        onClick: () -> Unit
    ): View {
        val v = object : View(this) {
            private val stroke = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = fgColor
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = dp(2).toFloat()
                strokeCap = android.graphics.Paint.Cap.ROUND
                strokeJoin = android.graphics.Paint.Join.ROUND
            }
            private val fill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = fgColor
                style = android.graphics.Paint.Style.FILL
            }

            override fun onDraw(c: android.graphics.Canvas) {
                super.onDraw(c)
                val cx = width / 2f
                val cy = height / 2f
                val r = dp(8).toFloat()

                when (icon) {
                    VectorIcon.EMOJI, VectorIcon.CLIPBOARD, VectorIcon.PALETTE, VectorIcon.SETTINGS, VectorIcon.AI -> glyph(c)
                    VectorIcon.CHEVRON_RIGHT -> {
                        val path = android.graphics.Path().apply {
                            moveTo(cx - dp(2), cy - dp(4))
                            lineTo(cx + dp(3), cy)
                            lineTo(cx - dp(2), cy + dp(4))
                        }
                        c.drawPath(path, stroke)
                    }
                    VectorIcon.CHEVRON_LEFT -> {
                        val path = android.graphics.Path().apply {
                            moveTo(cx + dp(2), cy - dp(4))
                            lineTo(cx - dp(3), cy)
                            lineTo(cx + dp(2), cy + dp(4))
                        }
                        c.drawPath(path, stroke)
                    }
                    else -> {}
                }
            }

            // Icons drawn on a 24 x 24 grid
            private fun glyph(c: android.graphics.Canvas) {
                val z = dp(22) / 24f
                c.save()
                c.translate(width / 2f - 12 * z, height / 2f - 12 * z)
                c.scale(z, z)
                stroke.strokeWidth = 1.6f
                val path = android.graphics.Path()
                when (icon) {
                    VectorIcon.EMOJI -> {
                        path.moveTo(14f, 21f); path.lineTo(6f, 21f); path.quadTo(3f, 21f, 3f, 18f)
                        path.lineTo(3f, 6f); path.quadTo(3f, 3f, 6f, 3f); path.lineTo(18f, 3f)
                        path.quadTo(21f, 3f, 21f, 6f); path.lineTo(21f, 14f); path.close()
                        path.moveTo(21f, 14f); path.quadTo(14f, 14f, 14f, 21f)
                        c.drawPath(path, stroke)
                        c.drawCircle(8.5f, 9.5f, 1.1f, fill); c.drawCircle(15f, 8f, 1.1f, fill)
                        c.drawArc(7f, 7f, 17f, 16f, 25f, 120f, false, stroke)
                    }
                    VectorIcon.CLIPBOARD -> {
                        c.drawRoundRect(4f, 4f, 20f, 22f, 2.5f, 2.5f, stroke)
                        c.drawRoundRect(8f, 2.5f, 16f, 6.5f, 1.5f, 1.5f, stroke)
                        c.drawLine(8f, 11f, 16f, 11f, stroke); c.drawLine(8f, 14.5f, 16f, 14.5f, stroke)
                        c.drawLine(8f, 18f, 13f, 18f, stroke)
                    }
                    VectorIcon.PALETTE -> {
                        path.moveTo(12f, 2f)
                        path.cubicTo(6f, 2f, 2f, 6.5f, 2f, 12f); path.cubicTo(2f, 17.5f, 6.5f, 22f, 12f, 22f)
                        path.cubicTo(15f, 22f, 14f, 19f, 14f, 18f); path.cubicTo(14f, 14f, 22f, 18f, 22f, 11f)
                        path.cubicTo(22f, 6f, 17.5f, 2f, 12f, 2f)
                        c.drawPath(path, stroke)
                        listOf(6.5f to 12f, 8.5f to 7.5f, 13.5f to 6f, 17.5f to 9.5f).forEach { (x, y) -> c.drawCircle(x, y, 1.2f, fill) }
                    }
                    VectorIcon.SETTINGS -> {
                        for (i in 0 until 24) {
                            val ang = Math.toRadians(i * 15.0 - 7.5)
                            val rad = if (i % 4 < 2) 10.5f else 8f
                            val x = 12f + rad * Math.cos(ang).toFloat()
                            val y = 12f + rad * Math.sin(ang).toFloat()
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        path.close()
                        c.drawPath(path, stroke)
                        c.drawCircle(12f, 12f, 3.2f, stroke)
                    }
                    else -> {
                        c.drawLine(4f, 19f, 9.5f, 5f, stroke); c.drawLine(9.5f, 5f, 15f, 19f, stroke)
                        c.drawLine(6f, 14.5f, 13f, 14.5f, stroke); c.drawLine(19.5f, 5f, 19.5f, 19f, stroke)
                    }
                }
                c.restore()
            }
        }
        v.background = rr(bgColor, 17)
        val lp = LinearLayout.LayoutParams(dp(34), dp(34))
        lp.setMargins(dp(2), 0, dp(2), 0)
        v.layoutParams = lp
        v.setOnClickListener { fb(it); onClick() }
        return v
    }

    // Three dots laid out horizontally (used only in the predictions row)
    private fun moreDotsBtn(onClick: (View) -> Unit): View {
        val v = object : View(this) {
            private val fill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = col(3)
                style = android.graphics.Paint.Style.FILL
            }

            override fun onDraw(c: android.graphics.Canvas) {
                super.onDraw(c)
                val cx = width / 2f
                val cy = height / 2f
                val gap = dp(6).toFloat()
                val r = dp(2).toFloat()
                c.drawCircle(cx - gap, cy, r, fill)
                c.drawCircle(cx, cy, r, fill)
                c.drawCircle(cx + gap, cy, r, fill)
            }
        }
        v.background = null
        val lp = LinearLayout.LayoutParams(dp(38), dp(34))
        lp.setMargins(dp(3), 0, dp(2), 0)
        v.layoutParams = lp
        v.setOnClickListener { fb(it); onClick(it) }
        return v
    }

    private fun styleTogs() {
        togs.forEach { (_, t) ->
            val on = mode() == "sadis"
            t.text = if (on) "ሳድስ" else "ሀለመ"
            t.setTextColor(col(3))
            t.background = rr(barColor(), 7).apply { setStroke(dp(3) / 2, col(3)) }
        }
    }

    private fun slot(v: View) {
        val f = android.widget.FrameLayout(this)
        f.addView(v, android.widget.FrameLayout.LayoutParams(v.layoutParams.width, v.layoutParams.height, Gravity.CENTER))
        strip.addView(f, LinearLayout.LayoutParams(0, MATCH, 1f))
    }

    private fun face() = rr(col(2), 12).apply { setStroke(dp(1), mix(col(2), col(4), 0.55f)) }

    private fun barColor() = col(1)

    private fun renderToolbarIntoStrip() {
        strip.removeAllViews()
        strip.background = null
        slot(vectorIconBtn(VectorIcon.EMOJI, barColor()) { emojiPanel() })
        slot(TextView(this).apply {
            text = "ፎ"
            textSize = 18f
            typeface = Typeface.DEFAULT
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTextColor(col(3))
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setOnClickListener { fb(it); fontsPanel() }
        })
        slot(vectorIconBtn(VectorIcon.CLIPBOARD, barColor()) { clipboardPanel() })
        slot(vectorIconBtn(VectorIcon.AI, barColor()) { aiPanel() })
        togs.clear()
        togBox = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            visibility = if (geez()) View.VISIBLE else View.GONE
        }
        val key = TextView(this).apply {
            textSize = 11.5f
            typeface = Typeface.DEFAULT
            gravity = Gravity.CENTER
            setOnClickListener {
                fb(it)
                p.edit().putString("mode", if (mode() == "sadis") "base" else "sadis").apply()
                styleTogs()
                render()
            }
        }
        togBox.addView(key, LinearLayout.LayoutParams(dp(38), dp(24)))
        togs.add("sadis" to key)
        styleTogs()
        strip.addView(togBox, LinearLayout.LayoutParams(0, MATCH, 1f))
        slot(vectorIconBtn(VectorIcon.PALETTE, barColor()) { themesPanel() })
        slot(vectorIconBtn(VectorIcon.SETTINGS, barColor()) { settingsPanel() })
    }

    // ---------- AI text fixer (on-device rules) ----------
    private var lastAiResult: String? = null

    private fun fixSpacing(t: String) = t
        .replace(Regex("""[ \t]{2,}"""), " ")
        .replace(Regex("""[ \t]+([,.!?;:።፣፤])(?=\s|$)"""), "$1")
        .replace(Regex("""([,;!?።፣፤])(?=\p{L})"""), "$1 ")
        .replace("::", "።").replace("፡፡", "።")

    // English only, so Afaan Oromoo text is never "corrected". Capitalised words (names),
    // web addresses, emails and words touching digits are left alone.
    private fun fixSpelling(t: String): String {
        if (lang == "om") return t
        return Regex("""(?<![\p{L}\p{N}_@/.'’-])[a-z]{3,}(?![\p{L}\p{N}_@/'’-]|\.\p{L})""")
            .replace(t) { Lex.correctEn(it.value) ?: it.value }
    }

    private fun fixGrammar(t: String, atStart: Boolean): String {
        var r = fixSpacing(t)
        r = r.replace(Regex("""(?<![\w.'’])i(?![\w.])"""), "I")
        "teh:the,recieve:receive,adress:address,seperate:separate,definately:definitely,occured:occurred,untill:until,wich:which,thier:their,becuase:because,freind:friend,tommorow:tomorrow,alot:a lot,pls:please,thx:thanks".split(",").forEach {
            val (bad, good) = it.split(":")
            r = r.replace(Regex("""\b$bad\b""", RegexOption.IGNORE_CASE)) { m -> if (m.value[0].isUpperCase()) cap1(good) else good }
        }
        val short = "dont:don't,cant:can't,wont:won't,im:I'm,ive:I've,doesnt:doesn't,didnt:didn't,isnt:isn't,arent:aren't,wasnt:wasn't,thats:that's,whats:what's,theyre:they're,youre:you're,couldnt:couldn't,shouldnt:shouldn't,wouldnt:wouldn't,havent:haven't"
        short.split(",").forEach {
            val (bad, good) = it.split(":")
            r = r.replace(Regex("""\b$bad\b""", RegexOption.IGNORE_CASE)) { m ->
                if (m.value[0].isUpperCase()) cap1(good) else good
            }
        }
        r = fixSpelling(r)
        r = r.replace(Regex("""\b(the|a|an|and|to|of|is|in) +\1\b""", RegexOption.IGNORE_CASE), "$1")
        r = r.replace(Regex("""\b([Aa]) (?=(?!(?:and|or|is|are|one|once|eu)\b)[aeio][a-z])"""), "$1n ")
        r = r.replace(Regex("""([.!?]\s+|\n)([a-z])""")) { it.groupValues[1] + it.groupValues[2].uppercase() }
        return if (atStart) cap1(r) else r
    }

    private fun punctuate(t: String): String {
        val r = fixSpacing(t).trimEnd()
        if (r.isEmpty() || !r.last().isLetterOrDigit()) return r
        return r + (if (isE(r.last())) "።" else ".")
    }

    // Optional on-device grammar model (English)
    private fun grammarCards(box: LinearLayout, sel: String?, src: String) {
        if (lang != "en") return
        fun label(s: String) = TextView(this).apply { text = s; textSize = 14f; setTextColor(col(3)) }
        val app = applicationContext
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        // refresh only while this panel is still on screen
        fun refresh() { main.post { if (box.isAttachedToWindow) aiPanel() } }
        if (GrammarModel.progress >= 0) {
            box.addView(card(false, label("Downloading grammar model… ${GrammarModel.progress}%")) { aiPanel() })
            // redraw every second so the percentage keeps moving
            main.postDelayed({ if (box.isAttachedToWindow) aiPanel() }, 1000)
        } else if (!GrammarModel.installed(app)) {
            box.addView(card(true, label("Download AI grammar (34 MB)\nRuns on your phone. Your text is not sent.")) {
                Thread {
                    val ok = GrammarModel.download(app, getString(R.string.model_base)) { refresh() }
                    if (ok) refresh() else main.post {
                        android.widget.Toast.makeText(app, "Download failed. Check your internet and try again.", android.widget.Toast.LENGTH_LONG).show()
                        if (box.isAttachedToWindow) aiPanel()
                    }
                }.start()
                main.postDelayed({ if (box.isAttachedToWindow) aiPanel() }, 200)
            })
        } else {
            if (src.isNotBlank()) {
                val tv = label("Checking…")
                tv.textSize = 16f
                var fixed: String? = null
                // plain text: no filled bar or border around the result
                val pad = (12 * resources.displayMetrics.density).toInt()
                tv.setPadding(pad, pad, pad, pad)
                tv.setOnClickListener {
                    val out = fixed
                    val ic = currentInputConnection
                    val now = sel?.let { ic?.getSelectedText(0)?.toString() } ?: before(src.length)
                    if (ic != null && out != null && out != src && now == src) {
                        if (sel == null) ic.deleteSurroundingText(src.length, 0)
                        ic.commitText(out, 1)
                        lastAiOriginal = src
                        lastAiResult = out
                        lastBase = -1
                        aiPanel()
                    }
                }
                box.addView(tv)
                Thread {
                    val out = runCatching { GrammarModel.correct(app, src) }.getOrNull()
                    main.post {
                        fixed = out
                        tv.text = when (out) {
                            null -> "Grammar check could not run. Delete the model in app settings and download it again."
                            src -> "✓ Looks good"
                            else -> marked(src, out)
                        }
                    }
                }.start()
            }
        }
    }

    // Word-by-word comparison: removed words struck out in red, new words in green
    private fun marked(old: String, new: String, context: Int = 5, hint: Boolean = true): CharSequence {
        val a = old.trim().split(Regex("\\s+"))
        val c = new.trim().split(Regex("\\s+"))
        val t = Array(a.size + 1) { IntArray(c.size + 1) }
        for (i in a.indices.reversed()) for (j in c.indices.reversed())
            t[i][j] = if (a[i] == c[j]) t[i + 1][j + 1] + 1 else maxOf(t[i + 1][j], t[i][j + 1])
        val words = ArrayList<Pair<Int, String>>() // 0 same, -1 removed, 1 added
        var i = 0
        var j = 0
        while (i < a.size || j < c.size) {
            if (i < a.size && j < c.size && a[i] == c[j]) { words.add(0 to a[i]); i++; j++ }
            else if (i < a.size && (j == c.size || t[i + 1][j] >= t[i][j + 1])) words.add(-1 to a[i++])
            else words.add(1 to c[j++])
        }
        val changed = words.indices.filter { words[it].first != 0 }
        val out = android.text.SpannableStringBuilder()
        var skipped = false
        for ((n, w) in words.withIndex()) {
            // show only a few words around each change
            if (changed.none { kotlin.math.abs(it - n) <= context }) { skipped = true; continue }
            if (skipped) out.append("… ")
            skipped = false
            val start = out.length
            out.append(w.second)
            val end = out.length
            if (w.first == -1) {
                out.setSpan(android.text.style.StrikethroughSpan(), start, end, 33)
                out.setSpan(android.text.style.ForegroundColorSpan(0xFFFF6E6E.toInt()), start, end, 33)
            } else if (w.first == 1) {
                out.setSpan(android.text.style.ForegroundColorSpan(0xFF4CC37A.toInt()), start, end, 33)
                out.setSpan(android.text.style.StyleSpan(Typeface.BOLD), start, end, 33)
            }
            out.append(" ")
        }
        if (skipped) out.append("…")
        if (hint) out.append("\n\nTap to accept")
        return out
    }

    private fun aiPanel() {
        val ic = currentInputConnection ?: return
        val sel = ic.getSelectedText(0)?.toString()?.takeIf { it.isNotEmpty() }
        val src = sel ?: before(2000)
        val atStart = sel != null || src.length < 2000
        val box = vbox()
        fun action(title: String, out: String) {
            val tv = TextView(this)
            if (out == src && src.isNotBlank()) return
            tv.text = if (out == src) title else "$title\n${out.takeLast(90)}"
            tv.textSize = 14f
            tv.setTextColor(col(3))
            box.addView(card(out != src, tv) {
                if (out != src) {
                    if (sel == null) ic.deleteSurroundingText(src.length, 0)
                    ic.commitText(out, 1)
                    lastAiOriginal = src
                    lastAiResult = out
                    lastBase = -1
                    aiPanel()
                }
            })
        }
        grammarCards(box, sel, src)
        val hasAi = lang == "en" && GrammarModel.installed(applicationContext)
        if (src.isBlank()) {
            action("Type or select some text first", src)
        } else if (!hasAi) {
            // one simple fix when the grammar model is not available
            action("✦ Quick fix", punctuate(fixGrammar(src, atStart)))
            if (box.childCount == 0) box.addView(TextView(this).apply { text = "✓ Looks good"; setTextColor(col(3)); gravity = Gravity.CENTER })
        }
        val old = lastAiOriginal
        val new = lastAiResult
        if (old != null && new != null && before(new.length) == new) {
            val u = TextView(this)
            u.text = "↶ Undo last fix"
            u.setTextColor(col(4))
            u.gravity = Gravity.CENTER
            box.addView(card(false, u) {
                ic.deleteSurroundingText(new.length, 0)
                ic.commitText(old, 1)
                lastAiResult = null
                aiPanel()
            })
        }
        if (hasAi) {
            // small link at the bottom left; a second tap within 3 seconds deletes
            val del = TextView(this)
            val d = resources.displayMetrics.density
            val normal = "Delete grammar model"
            var armed = false
            del.text = normal
            del.textSize = 12f
            del.alpha = 0.6f
            del.setTextColor(col(3))
            del.setPadding((12 * d).toInt(), (14 * d).toInt(), (12 * d).toInt(), (10 * d).toInt())
            val reset = Runnable { armed = false; del.text = normal; del.alpha = 0.6f }
            del.setOnClickListener {
                if (armed) {
                    del.removeCallbacks(reset)
                    GrammarModel.delete(applicationContext)
                    aiPanel()
                } else {
                    armed = true
                    del.text = "Tap again to delete (frees 34 MB)"
                    del.alpha = 1f
                    del.postDelayed(reset, 3000)
                }
            }
            box.addView(del, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { gravity = Gravity.START })
        }
        panel("AI WRITING FIX", box)
    }

    // ---------- text operations ----------
    // cap = true when the text just committed ends a sentence (next letter becomes a capital)
    private fun commit(s: String, cap: Boolean = false) {
        lastAutoSpace = false
        capNext = cap
        val w = if (s.isNotEmpty() && !s[0].isLetter()) word() else ""
        if (w.length > 1) learn(w)
        predSpace = false
        currentInputConnection?.commitText(s, 1)
        lastBase = -1
        afterEdit()
    }

    private fun commitF(s: String) {
        commit(s)
        lastBase = rb(s[0])
        lastStr = s
        refreshStrip()
    }

    // Punctuation is typed with no space after it, so 1.5 and .html stay intact.
    // Only the space added by a tapped suggestion is removed before it.
    private fun dot(s: String) {
        if (predSpace && before(1) == " ") currentInputConnection?.deleteSurroundingText(1, 0)
        commit(s, s == "." || s == "!" || s == "?")
    }

    // ---------- live grammar: after a pause, the current English sentence is checked in the background ----------
    private var liveBusy = false
    private var liveSeen: String? = null
    private var liveOld: String? = null
    private var liveNew: String? = null
    private val liveHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val liveCheck = Runnable { runLiveCheck() }

    // waits for a pause in typing; punctuation is not needed
    private fun checkSentence() {
        liveHandler.removeCallbacks(liveCheck)
        liveHandler.postDelayed(liveCheck, 1300)
    }

    private fun runLiveCheck() {
        val app = applicationContext
        if (lang != "en" || !b("suggest") || noCap() || isPrivateField() || !GrammarModel.installed(app)) return
        val sentence = before(300).trimEnd().split(Regex("""(?<=[.!?])\s+|\n""")).last().trim()
        if (sentence == liveSeen || sentence.split(Regex("""\s+""")).size < 3) return
        if (liveBusy) { checkSentence(); return }
        liveBusy = true
        liveSeen = sentence
        val ended = sentence.last() in ".!?"
        Thread {
            // the model expects a full stop, so one is lent to it and taken back afterwards
            var out = runCatching { GrammarModel.correct(app, if (ended) sentence else "$sentence.") }.getOrNull()
            if (!ended) out = out?.trimEnd('.', '!', '?')?.let {
                // no suggestion for a lone full stop, since you may still be typing
                val mark = GrammarModel.endMark(it)
                if (it != sentence || mark == "?") it + mark else it
            }
            liveHandler.post {
                liveBusy = false
                if (out != null && out != sentence) {
                    liveOld = sentence
                    liveNew = out
                    refreshStrip()
                }
            }
        }.start()
    }

    // The bar offering the fix, while the checked sentence is still just before the cursor
    private fun liveBar(): View? {
        val old = liveOld ?: return null
        val new = liveNew ?: return null
        if (lang != "en" || !before(old.length + 4).trimEnd().endsWith(old)) return null
        val tv = TextView(this)
        tv.text = marked(old, new, 0, false)
        tv.textSize = 16f
        tv.setTextColor(col(3))
        tv.gravity = Gravity.CENTER
        tv.maxLines = 1
        tv.ellipsize = android.text.TextUtils.TruncateAt.END
        tv.setOnClickListener {
            fb(it)
            val ic = currentInputConnection
            val t = before(old.length + 4)
            val at = t.lastIndexOf(old)
            liveOld = null
            if (ic != null && at >= 0) {
                val tail = t.substring(at + old.length)
                ic.deleteSurroundingText(old.length + tail.length, 0)
                ic.commitText(new + tail, 1)
                lastAiOriginal = old + tail
                lastAiResult = new + tail
                lastBase = -1
                afterEdit()
            }
        }
        return tv
    }

    private fun del() {
        lastAutoSpace = false
        capNext = false
        val ic = currentInputConnection ?: return
        if (!ic.getSelectedText(0).isNullOrEmpty()) ic.commitText("", 1)
        else {
            val t = before(2)
            predSpace = false
            ic.deleteSurroundingText(if (t.length == 2 && Character.isLowSurrogate(t[1])) 2 else 1, 0)
        }
        lastBase = -1
        afterEdit()
    }

    private fun space() {
        // the space after a full stop was already added automatically
        if (lastAutoSpace && before(1) == " ") {
            lastAutoSpace = false
            return
        }
        commit(" ")
    }

    private fun enter() {
        val ei = currentInputEditorInfo
        val a = (ei?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        if (ei != null && (ei.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0 &&
            a != EditorInfo.IME_ACTION_NONE && a != EditorInfo.IME_ACTION_UNSPECIFIED
        ) currentInputConnection?.performEditorAction(a) else commit("\n", true)
    }

    private var shiftAt = 0L

    // Tap: one capital. Quick double tap: caps lock. Tap again: lowercase.
    private fun shiftTap() {
        val now = android.os.SystemClock.uptimeMillis()
        val quick = now - shiftAt < 350
        shiftAt = now
        if (shift == 2) { shift = 0; auto = false }
        else if (quick) shift = 2
        else if (up()) { shift = 0; auto = false }
        else shift = 1
        render()
    }

    private fun typeCh(c: String) {
        val u = up() && layer == "abc"
        if (shift == 1) shift = 0
        commit(if (u) c.uppercase() else c)
    }

    // True at the start of a sentence: empty field, after a newline, or after . ! ? followed by a space
    private fun sentenceStart(): Boolean {
        val t = before(24)
        if (t.isEmpty()) return true
        if (t.endsWith("\n")) return true
        return Regex("""[.!?]["')\]]*\s+$""").containsMatchIn(t)
    }

    // No auto-capital in password / email / URL fields
    private fun noCap(): Boolean {
        val it = currentInputEditorInfo?.inputType ?: 0
        if ((it and InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return true
        val v = it and InputType.TYPE_MASK_VARIATION
        return v == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
            v == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
            v == InputType.TYPE_TEXT_VARIATION_URI
    }

    private fun afterEdit() {
        val sys = (currentInputConnection?.getCursorCapsMode(currentInputEditorInfo?.inputType ?: 0) ?: 0) != 0
        val prev = before(1)
        val flag = capNext && (prev.isEmpty() || prev.last().isWhitespace())
        auto = !geez() && b("caps") && !noCap() && (flag || sentenceStart() || sys)
        if (up() != rendUp) render()
        refreshStrip()
        checkSentence()
    }

    // ---------- prediction ----------
    // Never learn from password fields, or where the app asks keyboards not to
    private fun isPrivateField(): Boolean {
        val info = currentInputEditorInfo ?: return false
        if (info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0) return true
        if ((info.inputType and InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false
        val v = info.inputType and InputType.TYPE_MASK_VARIATION
        return v == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
    }

    private fun learn(w: String) {
        if (lang == "ti" || lang == "om") return
        if (w.length < 2 || isPrivateField()) return
        learned[w] = (learned[w] ?: 0) + 1
        if (learned.size > 1500) learned.remove(learned.keys.first())
        p.edit().putString("learn", learned.entries.joinToString("\n") { it.key + "\t" + it.value }).apply()
    }

    private fun isE(c: Char) = c.code in 0x1200..0x137F

    private fun cap1(s: String): String = s.replaceFirstChar { x -> x.uppercase() }

    private var predPopup: PopupWindow? = null

    private fun closePredPopup() {
        runCatching { predPopup?.dismiss() }
        predPopup = null
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        closePredPopup()
        runCatching { popup?.dismiss() }
        popup = null
        super.onFinishInputView(finishingInput)
    }

    private fun preds(limit: Int = 3): List<String> =
        runCatching { findPreds(limit) }.getOrDefault(emptyList())

    private fun findPreds(limit: Int): List<String> {
        if (lang == "ti" || lang == "om") {
            val typed = word()
            val om = lang == "om"
            val next = if (typed.isEmpty()) Lex.next(lang, before(60)) else emptyList()
            val found = if (next.isNotEmpty()) next.take(limit)
                else Lex.other(!om, if (om) typed.lowercase() else typed, limit)
            val capital = om && (if (typed.isEmpty()) up() else typed[0].isUpperCase())
            return if (capital) found.map { if (shift == 2) it.uppercase() else cap1(it) } else found
        }
        val w = word()
        if (w.isEmpty()) {
            val next = if (lang == "am") Lex.next(lang, before(60)) else emptyList()
            if (next.isNotEmpty()) return next.take(limit)
            val base = if (lang == "am") listOf("ሰላም", "እንዴት", "አመሰግናለሁ", "እሺ", "በጣም", "ጥሩ", "ዛሬ", "ነገ", "እባክህ")
            else listOf("I", "the", "Thank", "Hello", "Please", "Good", "Today", "Thanks", "Yes")
            val shown = if (up()) base.map { cap1(it) } else base
            return shown.take(limit)
        }
        val e = isE(w[0])
        val out = ArrayList<String>()
        fun add(c: String) {
            if (!c.equals(w, !e) && out.none { it.equals(c, !e) } && out.size < limit) out.add(c)
        }
        fun fits(c: String) = if (e) Lex.amFits(c, w) else c.startsWith(w, true)

        // 1. words used at least twice (one-off typos stay out)
        learned.entries.filter { it.value >= 2 && it.key.isNotEmpty() && isE(it.key[0]) == e && fits(it.key) }
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .forEach { add(it.key) }
        // 2. dictionary words, most common first
        if (out.size < limit) (if (e) Lex.amPrefix(w, limit * 2) else Lex.enPrefix(w, limit * 2)).forEach { add(it) }
        // 3. built-in list as a fallback
        if (out.size < limit) (if (e) D.AM else D.EN).filter { fits(it) }.forEach { add(it) }
        return if (!e && w[0].isUpperCase()) out.map { cap1(it) } else out
    }

    private fun refreshStrip() {
        if (!::strip.isInitialized) return
        closePredPopup()

        if (lastBase >= 0 && before(lastStr.length) != lastStr) {
            lastBase = -1
        }

        val activeWord = word()
        val hasVowelStrip = lastBase >= 0 && geez()
        val isTyping = activeWord.isNotEmpty() && b("suggest")
        tray.removeAllViews()
        // Amharic and Tigrinya also show likely next words right after a space
        val geezHasNext = geez() && !isTyping && b("suggest") && Lex.next(lang, before(60)).isNotEmpty()
        val amPreds = (lang == "am" || lang == "ti") && (hasVowelStrip || isTyping || geezHasNext) && b("suggest")
        tray.visibility = if (hasVowelStrip || amPreds) View.VISIBLE else View.GONE
        // While composing Amharic the tray takes the toolbar's place
        strip.visibility = tray.visibility.let { if (it == View.VISIBLE) View.GONE else View.VISIBLE }
        if (amPreds) tray.addView(predBar(), LinearLayout.LayoutParams(MATCH, dp(38)))
        if (hasVowelStrip) {
            // One flat row: family heads first, then every form of the current letter
            val row = LinearLayout(this)
            row.gravity = Gravity.CENTER_VERTICAL
            // Tigrinya: ሀ ቀ ቐ ከ ኸ ገ also offer their velar family
            val velars = mapOf(0x1200 to 0x1288, 0x1240 to 0x1248, 0x1250 to 0x1258,
                0x12A8 to 0x12B0, 0x12B8 to 0x12C0, 0x1308 to 0x1310)
            val main = velars.entries.firstOrNull { it.value == lastBase }?.key ?: lastBase
            val velar = if (lang == "ti") velars[main] else null
            val found = groups().firstOrNull { main in it } ?: emptyList()
            val group = if (found.isEmpty() && velar != null) listOf(main) else found
            val heads = group.size + (if (velar != null) 1 else 0)
            val eighth = if (lang == "ti") D.EIGHTH + mapOf(0x1250 to 0x125B, 0x12B8 to 0x12C3) else D.EIGHTH
            fun addChip(label: String, active: Boolean, main: Boolean, onClick: () -> Unit) {
                if (main && heads < 2) return
                val tv = TextView(this).apply {
                    text = label
                    textSize = if (main) 18f else 20f
                    typeface = tfAm
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                    maxLines = 1
                    setTextColor(if (active && main) onAcc() else if (active) col(4) else col(3))
                    background = if (main && active) rr(col(4), 10) else if (main) rr(mix(col(1), col(2), 0.5f), 10) else keyLook(0)
                    layoutParams = LinearLayout.LayoutParams(0, dp(if (main) 34 else 42), if (main) 0.75f else 1f).apply { setMargins(dp(1), 0, dp(1), 0) }
                    setOnClickListener { fb(it); onClick() }
                }
                if (!main && heads >= 2 && row.childCount == heads) {
                    row.addView(View(this).apply { setBackgroundColor(mix(col(3), col(1), 0.72f)) },
                        LinearLayout.LayoutParams(dp(1), dp(26)).apply { setMargins(dp(3), 0, dp(3), 0) })
                }
                row.addView(tv)
            }

            val ord = lastStr[0].code - lastBase
            val eighthNow = eighth[lastBase] == lastStr[0].code

            group.forEach { fam ->
                val cpv: Int? = if (eighthNow) eighth[fam] else (fam + ord).takeIf { D.valid(it) }
                if (cpv != null) {
                    addChip(cpv.toChar().toString(), fam == lastBase, true) { replaceStr(fam, cpv.toChar().toString()) }
                }
            }
            if (velar != null) {
                // the velar families have no 2nd or 7th order, so fall back to the 6th
                val cp = velar + (if (!eighthNow && D.valid(velar + ord)) ord else 5)
                addChip(cp.toChar().toString(), velar == lastBase, true) { replaceStr(velar, cp.toChar().toString()) }
            }
            for (o in 0..6) {
                if (D.valid(lastBase + o)) {
                    addChip((lastBase + o).toChar().toString(), !eighthNow && o == ord, false) { replaceLast(lastBase, o) }
                }
            }
            val e8 = eighth[lastBase]
            if (e8 != null) {
                addChip(e8.toChar().toString(), eighthNow, false) { replaceStr(lastBase, e8.toChar().toString()) }
            }
            tray.addView(row, LinearLayout.LayoutParams(MATCH, dp(46)))
            tray.addView(View(this).apply { setBackgroundColor(mix(col(3), col(1), 0.72f)) },
                LinearLayout.LayoutParams(MATCH, dp(1)).apply { setMargins(0, dp(1), 0, dp(1)) })
        }

        val fix = liveBar()
        if (fix != null) {
            tray.visibility = View.GONE
            strip.visibility = View.VISIBLE
            strip.removeAllViews()
            strip.background = null
            strip.addView(fix, LinearLayout.LayoutParams(MATCH, MATCH))
            return
        }

        // after a space, Afaan Oromoo also shows likely next words in place of the toolbar
        val hasNext = lang == "om" && !isTyping && b("suggest") && Lex.next(lang, before(60)).isNotEmpty()
        if (geez() || (!isTyping && !hasNext)) {
            renderToolbarIntoStrip()
            return
        }

        strip.removeAllViews()
        strip.background = null
        strip.addView(predBar(), LinearLayout.LayoutParams(MATCH, MATCH))
    }

    private fun predBar(): View {
        closePredPopup()
        val bar = LinearLayout(this)
        bar.gravity = Gravity.CENTER_VERTICAL
            val predRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val match = if (b("suggest")) emojiMatch() else null
            val emoji = match?.second
            // a typed emoji name takes the third slot
            val spell = if (b("suggest")) spellMatch() else null
            val words = if (!b("suggest")) emptyList()
                else (listOfNotNull(spell?.second) + preds(3)).distinct()
            // a correction takes the first slot, an emoji the third
            val topThree = if (emoji != null) words.take(2) + emoji else words.take(3)
            for (i in 0 until 3) {
                val w = topThree.getOrNull(i)
                val slot = TextView(this).apply {
                    text = w ?: ""
                    textSize = 16f
                    typeface = tfFor(w ?: "")
                    setTextColor(col(3))
                    gravity = Gravity.CENTER
                    maxLines = 1
                    layoutParams = LinearLayout.LayoutParams(0, MATCH, 1f)
                    if (w != null) {
                        setOnClickListener { fb(it); showPredBar = false; if (w == emoji) applyEmoji(w, match!!.first.length)
                            else if (w == spell?.second) applyFix(spell.first, w)
                            else applyPred(w) }
                    }
                }
                predRow.addView(slot)

                if (i < 2) {
                    predRow.addView(
                        View(this).apply { setBackgroundColor(mix(col(3), col(1), 0.72f)) },
                        LinearLayout.LayoutParams(dp(1), dp(20)).apply { setMargins(dp(2), 0, dp(2), 0) }
                    )
                }
            }
        bar.addView(predRow, LinearLayout.LayoutParams(0, MATCH, 1f))
        bar.addView(moreDotsBtn { anchor -> showMorePredictionsPopup(anchor) })
        return bar
    }

    private fun showMorePredictionsPopup(anchor: View) {
        val wasOpen = predPopup?.isShowing == true
        closePredPopup()
        if (wasOpen) return // second tap on the dots hides them
        if (anchor.windowToken == null) return
        val extra = preds(12).drop(3)
        val candidates = if (extra.isNotEmpty()) extra else preds(9)
        if (candidates.isEmpty()) return

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rr(col(1), 12)
            elevation = dp(8).toFloat()
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }

        candidates.chunked(3).forEach { rowWords ->
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            rowWords.forEach { w ->
                val chip = TextView(this).apply {
                    text = w
                    textSize = 15.5f
                    typeface = tfFor(w)
                    setTextColor(col(3))
                    gravity = Gravity.CENTER
                    background = rr(mix(col(2), col(1), 0.35f), 8)
                    setPadding(dp(12), dp(8), dp(12), dp(8))
                    layoutParams = LinearLayout.LayoutParams(WRAP, WRAP).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
                    setOnClickListener {
                        fb(it)
                        closePredPopup()
                        showPredBar = false
                        applyPred(w)
                    }
                }
                r.addView(chip, LinearLayout.LayoutParams(0, WRAP, 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
            }
            box.addView(r)
        }

        val lw = IntArray(2)
        anchor.getLocationInWindow(lw)
        val ls = IntArray(2)
        anchor.getLocationOnScreen(ls)
        val leftOff = ls[0] - lw[0]
        val sw = resources.displayMetrics.widthPixels
        val x = -leftOff + dp(6)
        val y = lw[1] + anchor.height + dp(4)
        val pw = PopupWindow(box, sw - dp(12), WRAP, false).apply {
            // not dismissed by outside touches, or tapping the dots would close and reopen it
            isOutsideTouchable = false
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        }
        runCatching { pw.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y) }
        predPopup = pw
    }

    private fun replaceStr(nb: Int, s: String) {
        currentInputConnection?.deleteSurroundingText(lastStr.length, 0)
        currentInputConnection?.commitText(s, 1)
        lastStr = s
        lastBase = nb
        refreshStrip()
    }

    private fun replaceLast(nb: Int, o: Int) {
        replaceStr(nb, (nb + o).toChar().toString())
    }

    // The misspelled word at the cursor, or just before one space: (characters to replace, correction)
    private fun spellMatch(): Pair<Int, String>? {
        if (lang == "om") return null
        val m = Regex("""(?<![\p{L}\p{N}_@/.'’-])([A-Za-z][a-z]{2,})( ?)$""").find(before(40)) ?: return null
        val typed = m.groupValues[1]
        val low = typed.lowercase()
        if ((learned[typed] ?: 0) >= 2 || (learned[low] ?: 0) >= 2) return null
        // while the word is still being typed, leave unfinished words to the completions
        if (m.groupValues[2].isEmpty() && Lex.enPrefix(low, 1).isNotEmpty()) return null
        val fix = Lex.correctEn(low) ?: return null
        return m.value.length to (if (typed[0].isUpperCase()) cap1(fix) else fix)
    }

    private fun applyFix(length: Int, w: String) {
        lastAutoSpace = false
        capNext = false
        currentInputConnection?.deleteSurroundingText(length, 0)
        currentInputConnection?.commitText("$w ", 1)
        predSpace = true
        learn(w)
        lastBase = -1
        afterEdit()
    }

    private fun applyPred(w: String) {
        lastAutoSpace = false
        capNext = false
        if (shift == 1) shift = 0
        val cw = word()
        currentInputConnection?.deleteSurroundingText(cw.length, 0)
        currentInputConnection?.commitText("$w ", 1)
        predSpace = true
        learn(w)
        lastBase = -1
        afterEdit()
    }

    // ---------- emoji by name (English, Amharic, Tigrinya, Afaan Oromoo) ----------
    private val EMOJI_NAMES: Map<String, String> = listOf(
        "❤️" to "love heart ፍቅር ፍቕሪ jaalala",
        "😂" to "laugh lol ሳቅ ሰሓቕ kolfa",
        "😊" to "happy smile ደስታ ሓጎስ gammachuu",
        "😢" to "sad cry ሀዘን ሓዘን gadda",
        "🔥" to "fire እሳት ሓዊ ibidda",
        "☕" to "coffee ቡና ቡን buna",
        "☀️" to "sun ፀሐይ ጸሀይ ፀሓይ ጸሓይ aduu",
        "🌙" to "moon ጨረቃ ወርሒ ji'a",
        "⭐" to "star ኮከብ urjii",
        "🌧️" to "rain ዝናብ ዝናም rooba",
        "🌸" to "flower አበባ ዕምባባ abaaboo",
        "🏠" to "house home ቤት ገዛ mana",
        "🚗" to "car መኪና መኪናይ konkolaataa",
        "🎂" to "cake birthday ኬክ ልደት",
        "🎉" to "party celebrate በዓል ayyaana",
        "🙏" to "thanks please አመሰግናለሁ የቐንየለይ galatoomi",
        "👍" to "ok good እሺ ጥሩ ጽቡቕ gaarii",
        "👋" to "hello hi ሰላም akkam",
        "📱" to "phone ስልክ bilbila",
        "📖" to "book መጽሐፍ መጽሓፍ kitaaba",
        "💰" to "money ገንዘብ qarshii",
        "⚽" to "football soccer ኳስ ኩዕሶ",
        "🐶" to "dog ውሻ ከልቢ saree",
        "🐱" to "cat ድመት ድሙ adurree",
        "🦁" to "lion አንበሳ leenca",
        "🇪🇹" to "ethiopia ኢትዮጵያ itoophiyaa",
        "🇪🇷" to "eritrea ኤርትራ eertiraa"
    ).flatMap { (emoji, names) -> names.split(" ").map { it to emoji } }.toMap()

    // The longest name (up to three words) ending at the cursor, with its emoji
    private fun emojiMatch(): Pair<String, String>? {
        val token = "(?:[\\u1200-\\u135F]+|[A-Za-z']+)"
        var text = Regex("$token(?: $token){0,2}$").find(before(60))?.value ?: return null
        while (true) {
            val key = text.lowercase()
            val e = EMOJI_NAMES[key] ?: Lex.emoji[key]
            // skip emoji that this phone's font cannot draw
            if (e != null && (Build.VERSION.SDK_INT < 23 || android.graphics.Paint().hasGlyph(e))) return text to e
            if (' ' !in text) return null
            text = text.substringAfter(' ')
        }
    }

    // Replaces the typed name with its emoji
    private fun applyEmoji(e: String, length: Int) {
        lastAutoSpace = false
        capNext = false
        currentInputConnection?.deleteSurroundingText(length, 0)
        currentInputConnection?.commitText("$e ", 1)
        predSpace = true
        lastBase = -1
        afterEdit()
    }

    // ---------- layouts ----------
    private fun tiHint(base: Int, sadis: Boolean): String? = when (base) {
        0x1200 -> if (sadis) "ሕ·ኅ" else "ሐ·ኀ"
        0x1260 -> if (sadis) "ቭ" else "ቨ"
        0x1230 -> if (sadis) "ሥ" else "ሠ"
        0x1320 -> if (sadis) "ጭ" else "ጨ"
        0x12A0 -> if (sadis) "ዕ" else "ዐ"
        0x12D8 -> if (sadis) "ዥ" else "ዠ"
        0x1338 -> if (sadis) "ፅ" else "ፀ"
        else -> null
    }

    private fun groups() = if (lang == "ti") D.G.filter { 0x12A8 !in it } else D.G

    private fun isSpace(k: K) = k.label == "English" || k.label == "አማርኛ" || k.label == "ትግርኛ" || k.label == "Afaan Oromoo"

    // Swipe the space bar: right goes to the next language, left to the previous one
    private fun swipeLanguage(step: Int) {
        val order = listOf("om", "am", "ti")
        ethLang = order[(order.indexOf(if (lang == "en") ethLang else lang) + step + 3) % 3]
        lang = ethLang
        layer = "abc"
        shift = 0
        lastBase = -1
        render()
        afterEdit()
    }

    private fun rel(base: Int): List<Int> {
        val g = groups().firstOrNull { base in it }?.filter { it != base } ?: emptyList()
        val extra = if (lang == "ti") D.TI_X[base.toChar()] else null
        return g + (D.X[base.toChar()] ?: emptyList()) + (extra ?: emptyList())
    }

    private fun ek(c: Char): K {
        val base = c.code
        val sevenOrders = (0..6).filter { D.valid(base + it) }.map { (base + it).toChar().toString() }
        val eighthOrder = listOfNotNull(D.EIGHTH[base]?.toChar()?.toString())
        val homophones = rel(base).map { ch(it) }
        val alts = (sevenOrders + eighthOrder + homophones).distinct()
        return K(ch(base), 1f, alts = alts, pick = { commitF(it) }, tap = { commitF(ch(base)) })
    }

    private fun ck(c: String, alts: String = ""): K =
        K(if (up() && layer == "abc") c.uppercase() else c, 1f, alts = D.sp(alts.ifEmpty { D.SA[c] ?: "" }), tap = { typeCh(c) })

    private val OM_PAIRS = mapOf('c' to "ch", 'd' to "dh", 'k' to "kh", 'n' to "ny",
        'p' to "ph", 's' to "sh", 't' to "ts", 'z' to "zh")

    // A Latin letter key; in Afaan Oromoo, holding a letter with a pair offers the pair first
    private fun latin(c: Char, first: String = ""): K {
        val k = ck(c.toString(), first + (D.EA[c] ?: ""))
        val pair = OM_PAIRS[c]
        if (lang != "om" || pair == null) return k
        val shown = if (shift == 2) pair.uppercase() else if (up()) cap1(pair) else pair
        val alts = listOf(shown) + D.sp(first + (D.EA[c] ?: ""))
        return K(k.label, 1f, alts = alts, pick = { x ->
            if (shift == 1) shift = 0
            commit(x)
        }, tap = { typeCh(c.toString()) })
    }

    private fun sy(s: String) = D.sp(s).map { ck(it) }
    private fun bs() = K("⌫", 1.5f, 1, rep = true, tap = { del() })
    private fun fnk(l: String, w: Float, f: () -> Unit) = K(l, w, 1, tap = f)

    private fun bottom(): List<K> {
        val abc = layer == "abc"
        val am = geez()
        val pc = if (am) "፣" else ","
        val dt = if (am) "።" else "."
        val keys = listOf(
            K(if (abc) "?123" else if (am) "ሀለሐ" else "ABC", 1.3f, 1, tall = false, tap = { layer = if (abc) "num" else "abc"; render() }),
            K(pc, 1f, 1, D.symAlts[pc] ?: emptyList(), tall = false, tap = { commit(pc) }),
            K("EN/ቃል", 1.2f, 1, tall = false, tap = { countEnTap(); lang = if (lang == "en") "am" else "en"; if (lang == "am") ethLang = "am"; layer = "abc"; shift = 0; lastBase = -1; render(); afterEdit() }),
            K(when (lang) { "om" -> "Afaan Oromoo"; "am" -> "አማርኛ"; "ti" -> "ትግርኛ"; else -> "English" }, 3.8f, 0, tall = false, tap = { space() }),
            K(dt, 1f, 1, D.symAlts[dt] ?: emptyList(), tall = false,
                pick = { s -> if (s == "." || s == "።" || s == "!" || s == "?") dot(s) else commit(s) },
                tap = { dot(dt) }),
            K("↵", 1.35f, 1, tall = false, tap = { enter() })
        )
        if (layer != "num" && layer != "sym") return keys
        // on numbers and symbols the EN/ቃል spot opens the number pad
        return keys.map { if (it.label == "EN/ቃል") K("1234", 1.2f, 1, tall = false, tap = { layer = "pad"; render() }) else it }
    }

    private fun render() {
        rendUp = up()
        if (::togBox.isInitialized) togBox.visibility = if (geez()) View.VISIBLE else View.GONE
        body.removeAllViews()
        val sk = { s: String -> K(s, 1f, 0, D.symAlts[s] ?: emptyList(), tap = { commit(s) }) }
        val rows: List<List<K>> = when {
            layer == "num" -> listOf(
                listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map(sk),
                listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/").map(sk),
                listOf(K("=\\<", 1.45f, 1, tap = { layer = "sym"; render() })) +
                    listOf("*", "\"", "'", ":", ";", "!", "?").map(sk) + bs()
            )
            layer == "pad" -> padRows()
            layer == "sym" -> listOf(
                listOf("~", "`", "|", "•", "√", "π", "÷", "×", "§", "∆").map(sk),
                listOf("£", "¢", "€", "¥", "^", "°", "=", "{", "}", "\\").map(sk),
                listOf(K("፩፪", 1.45f, 1, tap = { layer = "geez"; render() })) +
                    listOf("%", "©", "®", "™", "✓", "[", "]").map(sk) + bs()
            )
            layer == "geez" -> listOf(
                sy("፩፪፫፬፭፮፯፰፱፲"),
                sy("፳፴፵፶፷፸፹፺፻፼"),
                listOf(K("?123", 1.45f, 1, tap = { layer = "num"; render() })) + sy("።፣፤፥፦፧፨፡") + bs()
            )
            geez() -> listOf(
                D.ROWS[0].map { ek(it) },
                D.ROWS[1].map { ek(it) },
                (if (lang == "ti") D.TI_ROW3 else D.ROWS[2]).map { ek(it) } + bs()
            )
            else -> listOf(
                "qwertyuiop".mapIndexed { i, c -> latin(c, "${(i + 1) % 10}") },
                "asdfghjkl".map { latin(it) } + (if (lang == "om") listOf(ck("'")) else emptyList()),
                listOf(K(if (shift == 2) "⇪" else if (up()) "⬆" else "⇧", 1.45f, if (up()) 2 else 1, tap = { shiftTap() })) +
                    "zxcvbnm".map { latin(it) } + bs()
            )
        }
        val nums = if (!geez() && layer == "abc" && p.getBoolean("numrow", false))
            listOf("1234567890".map { sk(it.toString()) }) else emptyList()
        (if (layer == "pad") rows else nums + rows + listOf(bottom())).forEach { body.addView(rowView(it)) }
    }

    // Number pad for PINs, numeric passwords, phone numbers and dates
    private fun padRows(): List<List<K>> {
        val digit = { d: String -> K(d, 2f, 0, tap = { commit(d) }) }
        val side = { l: String, out: String, w: Float -> K(l, w, 1, tap = { commit(out) }) }
        return listOf(
            listOf("1", "2", "3").map(digit) + side("-", "-", 1.35f),
            listOf("4", "5", "6").map(digit) + side("␣", " ", 1.35f),
            listOf("7", "8", "9").map(digit) + K("⌫", 1.35f, 1, rep = true, tap = { del() }),
            listOf(
                K("EN/ቃል", 1f, 1, tap = { countEnTap(); lang = if (lang == "en") "am" else "en"; if (lang == "am") ethLang = "am"; layer = "abc"; shift = 0; lastBase = -1; render(); afterEdit() }),
                K("*#(", 1f, 1, tap = { layer = "num"; render() }),
                digit("0"),
                side(",", ",", 1f),
                side(".", ".", 1f),
                K("↵", 1.35f, 1, tap = { enter() })
            )
        )
    }

    // Two short labels, one above the other. For EN/ቃል, a divider and a brighter label show the active keyboard.
    private fun stacked(top: String, bottom: String): LinearLayout {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER
        val isLang = top == "EN"
        listOf(top, bottom).forEachIndexed { i, label ->
            val on = isLang && (if (i == 0) lang == "en" else lang != "en")
            val line = LinearLayout(this)
            line.gravity = Gravity.CENTER
            line.addView(TextView(this).apply {
                text = label
                textSize = 13f
                typeface = boldOf(tfFor(label))
                if (isEth(label)) {
                    // Ge'ez fonts draw thin; a light outline gives ቃል the same weight as EN
                    paint.style = android.graphics.Paint.Style.FILL_AND_STROKE
                    paint.strokeWidth = 0.5f * resources.displayMetrics.density
                }
                includeFontPadding = false
                maxLines = 1
                setTextColor(if (isLang && !on) mix(col(3), col(2), 0.6f) else col(3))
            })
            box.addView(line)
            if (isLang && i == 0) box.addView(View(this).apply { setBackgroundColor(mix(col(3), col(2), 0.6f)) },
                LinearLayout.LayoutParams(dp(24), dp(1)).apply { setMargins(0, dp(2), 0, dp(2)) })
        }
        return box
    }

    // Animations stay still when the phone has them turned off
    private fun moving() = Build.VERSION.SDK_INT < 26 || android.animation.ValueAnimator.areAnimatorsEnabled()
    private fun clock(ms: Int) = (android.os.SystemClock.uptimeMillis() % ms) / ms.toFloat()

    // One small shimmering arrow
    private fun arrow(left: Boolean, tint: Int): View = object : View(this) {
        private val pt = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = tint
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = dp(3) / 2f
            strokeCap = android.graphics.Paint.Cap.ROUND
        }
        private val path = android.graphics.Path()

        override fun onDraw(c: android.graphics.Canvas) {
            val t = clock(1400)
            pt.alpha = if (moving()) (65 + 190 * (1f - Math.abs(2f * t - 1f))).toInt() else 180
            val x = width / 2f
            val y = height / 2f
            val a = width * 0.3f
            val tip = if (left) x - a else x + a
            val end = if (left) x + a else x - a
            path.reset()
            path.moveTo(end, y - 1.6f * a)
            path.lineTo(tip, y)
            path.lineTo(end, y + 1.6f * a)
            c.drawPath(path, pt)
            if (moving()) postInvalidateDelayed(40)
        }
    }

    private fun rowView(ks: List<K>): View {
        val r = LinearLayout(this)
        ks.forEach { r.addView(keyView(it)) }
        return r
    }

    private fun keyView(k: K): View {
        val t = TextView(this)
        t.text = k.label
        t.gravity = Gravity.CENTER
        t.includeFontPadding = false
        val face = tfFor(k.label)
        t.typeface = face
        if (k.label == "-") t.textScaleX = 1.8f // longer dash on the key; it still types "-"

        val isShift = k.label in listOf("⇧", "⬆", "⇪")
        val isUtility = k.style == 1 || isShift || k.label == "⌫"
        t.textSize = when {
            isShift -> 14f
            k.style == 1 -> 14.5f
            isSpace(k) -> 15f
            isEth(k.label) -> 24f
            else -> 25f
        }
        if (isUtility && !isEth(k.label)) {
            t.typeface = boldOf(face)
        }
        t.setTextColor(if (k.label in listOf("⇧", "⬆", "⇪")) Color.TRANSPARENT else if (k.style == 2) onAcc() else col(3))

        // Every key is a raised tile that stands out from the keyboard background
        val keyBg: Drawable = if (k.label in listOf("⇧", "⬆", "⇪")) android.graphics.drawable.LayerDrawable(arrayOf(keyLook(k.style), shiftIcon(k.style == 2))) else keyLook(k.style)

        val lp = LinearLayout.LayoutParams(0, dp(khDp()), k.w)
        lp.height = dp(khDp() - 4)
        lp.setMargins(dp(3), dp(5), dp(3), dp(5))

        // Top-right corner homophone / symbol hint
        val topHintText: String? = when {
            k.label.length == 1 && k.label[0] in '0'..'9' -> k.alts.lastOrNull { isE(it[0]) }
            k.label == "?123" -> "፩፪፫"
            lang == "om" && layer == "abc" && k.style == 0 && k.label.length == 1 -> OM_PAIRS[k.label[0].lowercaseChar()]
            geez() && layer == "abc" && k.style == 0 && k.label.isNotEmpty() -> {
                val sadis = mode() == "sadis"
                if (lang == "ti") when (rb(k.label[0])) {
                    0x1240 -> "ቈ"
                    0x1250 -> "ቘ"
                    0x12A8 -> "ኰ"
                    0x12B8 -> "ዀ"
                    0x1308 -> "ጐ"
                    else -> tiHint(rb(k.label[0]), sadis)
                } else when (rb(k.label[0])) {
                    0x1200 -> if (sadis) "ሕ·ኅ" else "ሐ·ኀ"
                    0x12A8 -> if (sadis) "ኽ" else "ኸ"
                    0x1260 -> if (sadis) "ቭ" else "ቨ"
                    0x1230 -> if (sadis) "ሥ" else "ሠ"
                    0x1320 -> if (sadis) "ጭ" else "ጨ"
                    0x12A0 -> if (sadis) "ዕ" else "ዐ"
                    0x12D8 -> if (sadis) "ዥ" else "ዠ"
                    0x1338 -> if (sadis) "ፅ" else "ፀ"
                    else -> null
                }
            }
            (layer == "num" || layer == "sym") && k.style == 0 && k.alts.size > 1 -> k.alts[1]
            else -> null
        }

        val rootView: View = when {
            // Custom-drawn Backspace and Enter, same colours and weight as the other keys
            k.label == "⌫" || k.label == "↵" -> {
                val isEnter = k.label == "↵"
                val strokeCol = col(3)
                object : View(this) {
                    private val pStroke = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = strokeCol
                        style = android.graphics.Paint.Style.STROKE
                        strokeWidth = dp(2).toFloat()
                        strokeCap = android.graphics.Paint.Cap.ROUND
                        strokeJoin = android.graphics.Paint.Join.ROUND
                    }

                    override fun onDraw(c: android.graphics.Canvas) {
                        super.onDraw(c)
                        val cx = width / 2f
                        val unit = (minOf(width, height) / 2f - dp(1)) * 0.37f
                        val y = height / 2f
                        val path = android.graphics.Path()
                        // shapes traced from the reference symbols
                        pStroke.strokeJoin = android.graphics.Paint.Join.ROUND
                        val w = unit * 2.6f
                        val left = cx - w / 2f
                        val right = cx + w / 2f
                        val head = w * 0.305f
                        if (isEnter && layer == "pad") {
                            val top = y - w / 2f
                            val line = top + w * 0.70f
                            val bend = w * 0.22f
                            path.moveTo(right, top)
                            path.lineTo(right, line - bend)
                            path.quadTo(right, line, right - bend, line)
                            path.lineTo(left, line)
                            path.moveTo(left + w * 0.33f, line - head)
                            path.lineTo(left, line)
                            path.lineTo(left + w * 0.33f, line + head)
                        } else if (layer == "pad") {
                            path.moveTo(right, y)
                            path.lineTo(left, y)
                            path.moveTo(left + head, y - head)
                            path.lineTo(left, y)
                            path.lineTo(left + head, y + head)
                        } else if (isEnter) {
                            val a = unit * 1.15f
                            val line = y + a * 0.4f
                            path.moveTo(cx + a, y - a)
                            path.lineTo(cx + a, line - a * 0.42f)
                            path.quadTo(cx + a, line, cx + a * 0.58f, line)
                            path.lineTo(cx - a, line)
                            path.moveTo(cx - a * 0.32f, line - a * 0.6f)
                            path.lineTo(cx - a, line)
                            path.lineTo(cx - a * 0.32f, line + a * 0.6f)
                        } else {
                            // long shaft with a 45 degree head
                            val a = unit * 1.3f
                            path.moveTo(cx + a, y)
                            path.lineTo(cx - a, y)
                            path.moveTo(cx - a * 0.36f, y - a * 0.64f)
                            path.lineTo(cx - a, y)
                            path.lineTo(cx - a * 0.36f, y + a * 0.64f)
                        }
                        c.drawPath(path, pStroke)
                    }
                }.apply { background = keyBg }
            }

            isSpace(k) -> {
                val hi = col(3)
                val soft = mix(col(3), col(2), 0.4f)
                var fit: (Int) -> Unit = {}
                object : LinearLayout(this) {
                    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
                        super.onSizeChanged(w, h, oldW, oldH)
                        post { fit(w) } // after layout, so the new text size is measured
                    }
                }.apply {
                    gravity = Gravity.CENTER
                    background = keyBg
                    addView(arrow(true, hi), LinearLayout.LayoutParams(dp(8), dp(14)))
                    val name = object : TextView(this@FidelService) {
                        private val move = android.graphics.Matrix()
                        private var sweep: android.graphics.LinearGradient? = null
                        override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
                            super.onSizeChanged(w, h, oldW, oldH)
                            sweep = null // rebuilt for the new width
                        }

                        override fun onDraw(c: android.graphics.Canvas) {
                            val w = width.toFloat()
                            if (w > 0 && moving()) {
                                val g = sweep ?: android.graphics.LinearGradient(0f, 0f, w, 0f,
                                    intArrayOf(soft, soft, hi, soft, soft), floatArrayOf(0f, 0.35f, 0.5f, 0.65f, 1f),
                                    android.graphics.Shader.TileMode.CLAMP).also { sweep = it }
                                move.setTranslate(w * (2f * clock(2200) - 1f), 0f)
                                g.setLocalMatrix(move)
                                paint.shader = g
                            }
                            super.onDraw(c)
                            if (moving()) postInvalidateDelayed(40)
                        }
                    }
                    name.text = k.label
                    name.setSingleLine(true)
                    name.includeFontPadding = false
                    name.setTextColor(soft)
                    name.typeface = tfFor(k.label)
                    name.textSize = 13f
                    fit = { width ->
                        val room = width - dp(32) // two arrows and the gaps beside the name
                        var size = 16f
                        name.textSize = size
                        while (size > 8f && name.paint.measureText(k.label) > room) {
                            size -= 0.5f
                            name.textSize = size
                        }
                    }
                    addView(name, LinearLayout.LayoutParams(WRAP, WRAP).apply { setMargins(dp(6), 0, dp(6), 0) })
                    addView(arrow(false, hi), LinearLayout.LayoutParams(dp(8), dp(14)))
                }
            }

            // Language switch: shows the language you will switch to
            k.label == "EN/ቃል" -> stacked("EN", enNames[enName]).apply { background = keyBg }
            k.label == "1234" -> stacked("12", "34").apply { background = keyBg }

            // Top-right corner hint
            topHintText != null -> {
                FrameLayout(this).apply {
                    background = keyBg
                    addView(TextView(this@FidelService).apply {
                        text = topHintText
                        textSize = 10f
                        typeface = tfFor(topHintText)
                        setTextColor(mix(col(3), col(2), 0.30f))
                        gravity = Gravity.END
                        includeFontPadding = false
                        setPadding(0, 0, dp(4), 0)
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            Gravity.TOP or Gravity.END
                        ).apply { topMargin = dp(2) }
                    })
                    t.layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    ).apply { topMargin = dp(3); bottomMargin = dp(2) }
                    addView(t)
                }
            }

            else -> {
                t.background = keyBg
                t.setPadding(0, 0, 0, dp(2))
                t
            }
        }

        rootView.layoutParams = lp
        rootView.setOnTouchListener { v, e -> touch(v, e, k) }
        return rootView
    }

    // ---------- touch: tap, hold-to-repeat, long-press pop-out ----------
    private fun touch(v: View, e: MotionEvent, k: K): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                v.alpha = 0.6f
                closePredPopup()
                fb(v)
                held = false
                downX = e.rawX
                if (k.rep) {
                    k.tap()
                    val r = object : Runnable {
                        override fun run() {
                            k.tap()
                            h.postDelayed(this, 55)
                        }
                    }
                    h.postDelayed(r, 380)
                } else if (k.alts.isNotEmpty()) h.postDelayed({ held = true; showPop(v, k) }, 330)
            }
            MotionEvent.ACTION_MOVE -> if (popup != null) track(e)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                v.alpha = 1f
                h.removeCallbacksAndMessages(null)
                val pw = popup
                if (pw != null) {
                    val s = popItems.getOrNull(hi)?.text?.toString()
                    pw.dismiss()
                    popup = null
                    if (s != null && e.actionMasked == MotionEvent.ACTION_UP) {
                        val f: (String) -> Unit = k.pick ?: { x -> commit(x) }
                        f(s)
                    }
                } else if (isSpace(k) && e.actionMasked == MotionEvent.ACTION_UP && Math.abs(e.rawX - downX) > dp(30)) {
                    swipeLanguage(if (e.rawX > downX) 1 else -1)
                } else if (!held && !k.rep && e.actionMasked == MotionEvent.ACTION_UP) k.tap()
            }
        }
        return true
    }

    // Compact pop-up that grows up out of the key, sitting directly on top of it
    private fun showPop(v: View, k: K) {
        val items = ArrayList<TextView>()
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        val slick = k.label.none { it.code in 0x1200..0x135F }
        popSlick = slick
        val bg = rr(if (slick) mix(col(2), col(3), 0.08f) else mix(col(2), col(1), 0.15f), if (slick) 6 else 9)
        if (!slick) bg.setStroke(dp(1), col(4))
        box.background = bg
        if (slick) box.elevation = dp(6).toFloat() // lifts the strip off the keys on every theme
        box.setPadding(dp(if (slick) 6 else 2), dp(2), dp(if (slick) 6 else 2), dp(2))
        // the slick strip is always one row, so cells narrow when there are many choices
        val cell = minOf(dp(40), (resources.displayMetrics.widthPixels - dp(16)) / maxOf(1, k.alts.size))
        k.alts.chunked(if (slick) maxOf(1, k.alts.size) else 8).forEach { chunk ->
            val r = LinearLayout(this)
            chunk.forEach { s ->
                val t = TextView(this)
                t.text = s
                t.textSize = if (!slick) 15f else if (cell < dp(34)) 18f else 23f
                t.gravity = Gravity.CENTER
                t.includeFontPadding = false
                t.typeface = tfFor(s)
                // many fonts draw the long dash short, so stretch it to clearly longer than the en dash
                if (s == "—") t.textScaleX = maxOf(1f, maxOf(1.3f * t.textSize, 2.2f * t.paint.measureText("–")) / t.paint.measureText("—"))
                t.setTextColor(col(3))
                t.layoutParams = if (slick) LinearLayout.LayoutParams(cell, dp(42))
                    else LinearLayout.LayoutParams(dp(26), dp(30)).apply { setMargins(dp(1), dp(1), dp(1), dp(1)) }
                val c0 = s.firstOrNull()?.code ?: 0
                val main = isEth(s) && isEth(k.label) && !D.EIGHTH.containsValue(c0) &&
                    (s == k.label || rb(s[0]) != rb(k.label[0]))
                t.tag = main
                if (main && !slick) { t.setTextColor(col(4)); t.background = rr(mix(col(2), col(4), 0.25f), 8) }
                items.add(t)
                r.addView(t)
            }
            box.addView(r)
        }

        box.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)

        // PopupWindow offsets are relative to the keyboard's own window, so use window coordinates
        val lw = IntArray(2)
        v.getLocationInWindow(lw)
        val ls = IntArray(2)
        v.getLocationOnScreen(ls)
        val leftOff = ls[0] - lw[0]
        val topOff = ls[1] - lw[1]
        val sw = resources.displayMetrics.widthPixels
        val bw = box.measuredWidth
        val bh = box.measuredHeight
        val maxX = maxOf(-leftOff, sw - leftOff - bw)
        val x = (lw[0] + v.width / 2 - bw / 2).coerceIn(-leftOff, maxX)
        val y = maxOf(-topOff, lw[1] - bh - dp(2))

        box.pivotX = bw / 2f
        box.pivotY = bh.toFloat()
        box.alpha = 0f
        box.scaleX = 0.7f
        box.scaleY = 0.5f

        val pw = PopupWindow(box, WRAP, WRAP)
        pw.isTouchable = false
        pw.showAtLocation(v, Gravity.NO_GRAVITY, x, y)
        box.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(120)
            .setInterpolator(DecelerateInterpolator())
            .start()
        popup = pw
        popItems = items
        hi = -1
        if (slick && items.isNotEmpty()) hi = 0
    }

    private fun track(e: MotionEvent) {
        hi = -1
        popItems.forEachIndexed { i, t ->
            val l = IntArray(2)
            t.getLocationOnScreen(l)
            val inside = e.rawX >= l[0] && e.rawX <= l[0] + t.width && e.rawY >= l[1] && e.rawY <= l[1] + t.height
            if (popSlick) {
                if (inside) hi = i
                return@forEachIndexed
            }
            val main = t.tag == true
            t.background = if (inside) rr(col(4), 8) else if (main) rr(mix(col(2), col(4), 0.25f), 8) else null
            t.setTextColor(if (inside) onAcc() else if (main) col(4) else col(3))
            if (inside) hi = i
        }
        if (popSlick) {
            if (hi < 0 && popItems.isNotEmpty()) hi = 0
        }
    }

    // ---------- panels ----------
    private fun panel(title: String, content: View) {
        closePredPopup()
        body.removeAllViews()
        val hd = LinearLayout(this)
        hd.gravity = Gravity.CENTER_VERTICAL
        hd.setPadding(dp(8), dp(4), dp(8), dp(4))
        val tt = TextView(this)
        tt.text = "● $title"
        tt.textSize = 16f
        tt.setTextColor(col(3))
        tt.typeface = Typeface.DEFAULT_BOLD
        hd.addView(tt, LinearLayout.LayoutParams(0, WRAP, 1f))
        val dn = TextView(this)
        dn.text = "Done"
        dn.textSize = 15f
        dn.typeface = Typeface.DEFAULT_BOLD
        dn.setTextColor(col(3))
        // same colour as the panel behind it, outlined in a see-through version of the text colour
        // thin, even outline on a fixed-size pill, with the word centred in it
        dn.background = rr(Color.TRANSPARENT, 15).apply {
            setStroke(maxOf(2, (1.5f * resources.displayMetrics.density).toInt()),
                (col(3) and 0x00FFFFFF) or (0xBF shl 24))
        }
        dn.gravity = Gravity.CENTER
        dn.includeFontPadding = false
        dn.setOnClickListener { fb(it); render() }
        hd.addView(dn, LinearLayout.LayoutParams(dp(60), dp(30)))
        val sc = ScrollView(this)
        sc.addView(content)
        body.addView(hd)
        body.addView(sc, LinearLayout.LayoutParams(MATCH, dp(khDp() * 4 + 8)))
    }

    private fun vbox(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.setPadding(dp(6), dp(4), dp(6), dp(4))
        return c
    }

    private fun card(on: Boolean, v: View, tint: Boolean = true, f: () -> Unit): View {
        val c = LinearLayout(this)
        val bg = rr(if (on && tint) mix(col(2), col(4), 0.25f) else col(2), 14)
        bg.setStroke(dp(2), if (on) col(4) else Color.TRANSPARENT)
        c.background = bg
        c.setPadding(dp(14), dp(10), dp(14), dp(10))
        c.addView(v, LinearLayout.LayoutParams(MATCH, WRAP))
        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.setMargins(0, dp(4), 0, dp(4))
        c.layoutParams = lp
        c.setOnClickListener { fb(it); f() }
        return c
    }

    private fun captureSystemClipboard() {
        try {
            val cm = getSystemService(CLIPBOARD_SERVICE) as? android.content.ClipboardManager
            val text = cm?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim()
            if (!text.isNullOrEmpty() && !clipHistory.contains(text)) {
                clipHistory.add(0, text)
                if (clipHistory.size > 25) clipHistory.removeAt(clipHistory.lastIndex)
            }
        } catch (_: Exception) {}
    }

    private fun clipboardPanel() {
        captureSystemClipboard()
        val box = vbox()

        if (clipHistory.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "Clipboard is empty.\nCopy any text and tap ⊞ to paste it here."
                textSize = 14f
                setTextColor(col(3))
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(28), dp(16), dp(28))
            }
            box.addView(emptyTv)
        } else {
            clipHistory.forEachIndexed { idx, clipText ->
                val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                val preview = TextView(this).apply {
                    text = clipText
                    textSize = 14.5f
                    maxLines = 2
                    setTextColor(col(3))
                }
                row.addView(preview, LinearLayout.LayoutParams(0, WRAP, 1f))

                val delBtn = TextView(this).apply {
                    text = "✕"
                    textSize = 15f
                    setTextColor(col(4))
                    setPadding(dp(12), dp(4), dp(4), dp(4))
                    setOnClickListener {
                        fb(it)
                        clipHistory.removeAt(idx)
                        clipboardPanel()
                    }
                }
                row.addView(delBtn)

                box.addView(card(false, row) {
                    commit(clipText)
                    render()
                })
            }

            val clearBtn = TextView(this).apply {
                text = "Clear Clipboard History"
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(col(4))
            }
            box.addView(card(false, clearBtn) {
                clipHistory.clear()
                clipboardPanel()
            })
        }

        panel("CLIPBOARD", box)
    }

    // Two columns: Amharic fonts on the left, English fonts on the right
    private fun fontsPanel() {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(dp(2), dp(2), dp(2), dp(2))

        fun column(title: String, list: List<FontOpt>, prefKey: String, defaults: List<String>, sample: String): View {
            val box = vbox()
            val head = TextView(this)
            head.text = title
            head.textSize = 14f
            head.typeface = Typeface.DEFAULT_BOLD
            head.setTextColor(col(4))
            head.setPadding(dp(6), dp(2), dp(6), dp(4))
            box.addView(head)

            val cur = effectiveFont(prefKey, list, defaults).id
            list.filter { it.id in Premium.FREE_FONTS }.forEach { o ->
                val f = loadFont(o)
                val ok = f != null
                val dim = mix(col(3), col(2), 0.55f)
                val v = LinearLayout(this)
                v.orientation = LinearLayout.VERTICAL
                val a = TextView(this)
                a.text = if (ok) o.name else o.name + " (not installed)"
                a.textSize = 12.5f
                a.typeface = Typeface.DEFAULT_BOLD
                a.setTextColor(if (ok) col(3) else dim)
                val s = TextView(this)
                s.text = sample
                s.textSize = 17f
                s.maxLines = 1
                s.typeface = f ?: Typeface.DEFAULT
                s.setTextColor(if (ok) col(3) else dim)
                v.addView(a)
                v.addView(s)
                box.addView(card(o.id == cur, v, tint = false) {
                    if (ok) {
                        p.edit().putString(prefKey, o.id).apply()
                        setInputView(build())
                        fontsPanel()
                    } else {
                        Toast.makeText(this, "Missing file: " + (o.asset ?: ""), Toast.LENGTH_SHORT).show()
                    }
                })
            }
            return box
        }

        row.addView(
            column("ግዕዝ", FontCat.AM, "fam", listOf("am_system"), "ሰላም ሀሁ"),
            LinearLayout.LayoutParams(0, WRAP, 1f)
        )
        row.addView(
            column("Latin", FontCat.EN, "fen", listOf("en_inter", "en_system"), "Hello Abc"),
            LinearLayout.LayoutParams(0, WRAP, 1f)
        )
        panel("FONTS", row)
    }

    private fun themesPanel() {
        val box = vbox()
        D.TH.filter { it[0] in Premium.FREE_THEMES }.chunked(3).forEach { row ->
            val r = LinearLayout(this)
            row.forEach { t ->
                val on = t[0] == th[0]
                val accent = Color.parseColor(t[4])
                val tile = LinearLayout(this)
                tile.orientation = LinearLayout.VERTICAL
                tile.gravity = Gravity.CENTER
                tile.background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor(t[1]), Color.parseColor(t[2]))).apply {
                    cornerRadius = dp(16).toFloat()
                    setStroke(dp(if (on) 2 else 1), if (on) accent else mix(Color.parseColor(t[2]), accent, 0.35f))
                }
                tile.addView(View(this).apply { background = rr(accent, 3) }, LinearLayout.LayoutParams(dp(if (on) 44 else 22), dp(4)))
                tile.addView(TextView(this).apply {
                    text = t[0]
                    textSize = 11f
                    maxLines = 1
                    gravity = Gravity.CENTER
                    letterSpacing = 0.04f
                    setTextColor(Color.parseColor(t[3]))
                    setPadding(dp(2), dp(8), dp(2), 0)
                })
                tile.setOnClickListener { fb(it); p.edit().putString("theme", t[0]).apply(); setInputView(build()); themesPanel() }
                r.addView(tile, LinearLayout.LayoutParams(0, dp(58), 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
            }
            repeat(3 - row.size) { r.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f).apply { setMargins(dp(3), 0, dp(3), 0) }) }
            box.addView(r)
        }
        panel("THEMES", box)
    }

    private fun settingsPanel() {
        val box = vbox()
        listOf(
            "vib" to "Vibration", "sound" to "Key sound", "caps" to "Auto-caps",
            "numrow" to "Number row", "suggest" to "Suggestions",
            "borderless" to "Borderless keys"
        ).chunked(2).forEach { pair ->
            val r = LinearLayout(this)
            pair.forEach { (key, title) ->
                val on = p.getBoolean(key, key != "numrow" && key != "borderless")
                val t = TextView(this)
                t.text = (if (on) "●  " else "○  ") + title
                t.textSize = 13f
                t.gravity = Gravity.CENTER_VERTICAL
                t.setPadding(dp(12), 0, dp(8), 0)
                t.setTextColor(if (on) col(3) else mix(col(3), col(1), 0.4f))
                t.background = rr(mix(col(1), col(2), 0.7f), 10).apply { if (on) setStroke(dp(1), col(4)) }
                t.setOnClickListener { fb(it); p.edit().putBoolean(key, !on).apply(); setInputView(build()); settingsPanel() }
                r.addView(t, LinearLayout.LayoutParams(0, dp(38), 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
            }
            if (pair.size == 1) r.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
            box.addView(r)
        }
        val ht = TextView(this)
        ht.text = "Key height  ${khDp()} dp"
        ht.textSize = 13f
        ht.setTextColor(col(3))
        ht.setPadding(dp(14), dp(6), 0, 0)
        box.addView(ht)
        val bar = android.widget.SeekBar(this)
        bar.max = 22
        bar.progress = khDp() - 42
        bar.progressTintList = android.content.res.ColorStateList.valueOf(col(4))
        bar.thumbTintList = android.content.res.ColorStateList.valueOf(col(4))
        bar.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: android.widget.SeekBar, v: Int, user: Boolean) { ht.text = "Key height  ${v + 42} dp" }
            override fun onStartTrackingTouch(sb: android.widget.SeekBar) {}
            override fun onStopTrackingTouch(sb: android.widget.SeekBar) {
                p.edit().putInt("kh", sb.progress + 42).apply()
                setInputView(build())
                settingsPanel()
            }
        })
        box.addView(bar, LinearLayout.LayoutParams(MATCH, dp(36)))
        fun action(t: String, f: () -> Unit) {
            val a = TextView(this)
            a.text = t
            a.textSize = 15f
            a.gravity = Gravity.CENTER
            a.setTextColor(col(3))
            box.addView(card(false, a) { f() })
        }
        action("Clear Learned Dictionary") {
            learned.clear()
            p.edit().remove("learn").apply()
            Toast.makeText(this, "Dictionary cleared", Toast.LENGTH_SHORT).show()
        }
        action("Factory Defaults") {
            p.edit().clear().apply()
            learned.clear()
            setInputView(build())
            settingsPanel()
        }
        panel("FIDELBYTE CONTROL CORE", box)
    }

    // ---------- emoji ----------
    // Category icons: recent, smileys, people, hands, nature, food, travel, sport, objects, symbols, flags
    private fun tabIcon(kind: Int, on: Boolean): View {
        val set = if (isDark()) EmojiIcons.dark else EmojiIcons.light
        val png = android.util.Base64.decode(set[kind.coerceIn(0, set.size - 1)], android.util.Base64.DEFAULT)
        return android.widget.ImageView(this).apply {
            setImageBitmap(android.graphics.BitmapFactory.decodeByteArray(png, 0, png.size))
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            setPadding(0, dp(if (on) 2 else 5), 0, dp(if (on) 2 else 5))
            background = rr(if (on) Color.argb(70, 255, 196, 38) else Color.TRANSPARENT, 10)
        }
    }

    private fun emojiPanel() {
        closePredPopup()
        if (eTab > D.EM.size) eTab = 1
        body.removeAllViews()
        val icons = listOf("🕒") + D.EM.map { it.first }
        if (eTab !in icons.indices) eTab = 1

        // Top bar: ABC, spaced category tabs (swipe for more), delete
        val top = LinearLayout(this)
        top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(dp(4), dp(4), dp(4), dp(4))
        top.background = null

        val back = TextView(this)
        back.text = "ABC"
        back.textSize = 13f
        back.typeface = boldOf(tfEn)
        back.gravity = Gravity.CENTER
        back.setTextColor(col(3))
        back.background = null
        back.setOnClickListener { fb(it); render() }
        val blp = LinearLayout.LayoutParams(dp(46), dp(34))
        blp.setMargins(0, 0, dp(4), 0)
        top.addView(back, blp)

        val tabs = LinearLayout(this)
        tabs.gravity = Gravity.CENTER_VERTICAL
        icons.indices.forEach { i ->
            val t = tabIcon(i, i == eTab)
            t.setOnClickListener { fb(it); eTab = i; emojiPanel() }
            tabs.addView(t, LinearLayout.LayoutParams(dp(30), dp(34)).apply { setMargins(dp(5), 0, dp(5), 0) })
        }
        // spaced-out icons can be wider than the screen, so the strip swipes sideways
        val strip = android.widget.HorizontalScrollView(this)
        strip.isHorizontalScrollBarEnabled = false
        strip.addView(tabs)
        strip.post { strip.scrollTo((eTab * dp(40) + dp(20) - strip.width / 2).coerceAtLeast(0), 0) }
        top.addView(strip, LinearLayout.LayoutParams(0, WRAP, 1f))
        val erase = object : View(this) {
            private val pt = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = col(3)
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = dp(2).toFloat()
                strokeCap = android.graphics.Paint.Cap.ROUND
            }
            override fun onDraw(c: android.graphics.Canvas) {
                val x = width / 2f
                val y = height / 2f
                val h = dp(9).toFloat()
                c.drawLine(x - h, y, x + h, y, pt)
                c.drawLine(x - h, y, x - h * 0.2f, y - h * 0.8f, pt)
                c.drawLine(x - h, y, x - h * 0.2f, y + h * 0.8f, pt)
            }
        }
        erase.background = null
        // tap deletes once, holding repeats
        val again = object : Runnable {
            override fun run() {
                del()
                erase.postDelayed(this, 60)
            }
        }
        erase.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { fb(v); del(); v.postDelayed(again, 400) }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.removeCallbacks(again)
            }
            true
        }
        top.addView(erase, LinearLayout.LayoutParams(dp(40), dp(34)).apply { setMargins(dp(4), 0, 0, 0) })
        body.addView(top)

        val list: List<String> = when (eTab) {
            0 -> (p.getString("rc", "") ?: "").split(",").filter { it.isNotEmpty() && !D.hidden(it) }
            else -> D.EM[eTab - 1].second
        }

        val gridH = dp(khDp() * 4 - 16)
        if (list.isEmpty()) {
            val e = TextView(this)
            e.text = "No recent emoji yet"
            e.setTextColor(col(3))
            e.gravity = Gravity.CENTER
            e.setPadding(dp(12), dp(12), dp(12), dp(12))
            body.addView(e, LinearLayout.LayoutParams(MATCH, gridH))
            return
        }

        val gv = GridView(this)
        gv.numColumns = 7
        gv.stretchMode = GridView.STRETCH_COLUMN_WIDTH
        gv.verticalSpacing = 0
        gv.horizontalSpacing = 0
        gv.isVerticalScrollBarEnabled = false
        gv.isVerticalFadingEdgeEnabled = false
        gv.cacheColorHint = Color.TRANSPARENT
        gv.selector = android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
        gv.overScrollMode = View.OVER_SCROLL_NEVER
        gv.adapter = object : BaseAdapter() {
            override fun getCount() = list.size
            override fun getItem(position: Int): Any = list[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val t = (convertView as? TextView) ?: TextView(this@FidelService).apply {
                    gravity = Gravity.CENTER
                    textSize = 28f
                    setTextColor(Color.BLACK) // fully opaque; some phones' default is faded
                    includeFontPadding = false
                    typeface = D.emojiTf
                    layoutParams = AbsListView.LayoutParams(MATCH, dp(48))
                }
                val e = list[position]
                if (e in D.FACES) {
                    // two rows of small faces so the whole family fits in one cell
                    val half = e.offsetByCodePoints(0, 2)
                    t.textSize = 15f
                    t.text = e.substring(0, half) + "\n" + e.substring(half)
                } else {
                    t.textSize = 28f
                    t.text = e
                }
                return t
            }
        }
        gv.setOnItemClickListener { _, view, pos, _ ->
            fb(view)
            val s = list[pos]
            commit(s)
            val rc = listOf(s) + (p.getString("rc", "") ?: "").split(",").filter { x -> x.isNotEmpty() && x != s }
            p.edit().putString("rc", rc.take(30).joinToString(",")).apply()
        }
        body.addView(gv, LinearLayout.LayoutParams(MATCH, gridH))
    }
}
