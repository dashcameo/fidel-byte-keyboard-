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

    // Frequency rank of each word (0 = most common), from the Leipzig Corpora Collection
    @Volatile private var enRank: Map<String, Int> = emptyMap()
    @Volatile private var amRank: Map<String, Int> = emptyMap()

    private fun readRank(am: AssetManager, path: String): Map<String, Int> =
        readLines(am, path).withIndex().associate { it.value to it.index }

    // Tigrinya and Afaan Oromoo lists, most common word first
    @Volatile private var tiWords: List<String> = emptyList()
    @Volatile private var omWords: List<String> = emptyList()

    fun other(tigrinya: Boolean, prefix: String, limit: Int): List<String> =
        (if (tigrinya) tiWords else omWords).asSequence()
            .filter { it.startsWith(prefix) && it != prefix }.take(limit).toList()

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
        try { enRank = readRank(am, "dict/freq_en.txt") } catch (e: Throwable) { }
        try { amRank = readRank(am, "dict/freq_am.txt") } catch (e: Throwable) { }
        try { tiWords = readLines(am, "dict/freq_ti.txt") } catch (e: Throwable) { }
        try { omWords = readLines(am, "dict/freq_om.txt") } catch (e: Throwable) { }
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

    fun enPrefix(p: String, limit: Int): List<String> {
        val words = enWords
        if (words.isEmpty() || p.isEmpty()) return emptyList()
        val q = p.lowercase()
        var i = lower(words, q)
        val found = ArrayList<String>()
        while (i < words.size && words[i].startsWith(q) && found.size < 6000) {
            if (words[i].length > q.length) found.add(words[i])
            i++
        }
        return found.sortedWith(compareBy<String>({ enRank[it] ?: Int.MAX_VALUE }, { it.length }, { it })).take(limit)
    }

    fun amPrefix(p: String, limit: Int): List<String> {
        val keys = amKeys
        val words = amWords
        if (keys.isEmpty() || p.isEmpty() || keys.size != words.size) return emptyList()
        val q = fold(p)
        var i = lower(keys, q)
        val found = ArrayList<String>()
        while (i < keys.size && keys[i].startsWith(q) && found.size < 6000) {
            val w = words[i]
            if (w.length > p.length) found.add(w)
            i++
        }
        return found.sortedWith(compareBy<String>({ amRank[it] ?: Int.MAX_VALUE }, { it.length }, { it })).take(limit)
    }
}

object D {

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
    private fun cp(c: Int): String = String(Character.toChars(c))
    private fun seq(vararg c: Int): String = c.joinToString("") { cp(it) }

    private const val ISO = "AC AD AE AF AG AI AL AM AO AQ AR AS AT AU AW AX AZ BA BB BD BE BF BG BH BI BJ BL BM BN BO BQ BR BS BT BV BW BY BZ " +
        "CA CC CD CF CG CH CI CK CL CM CN CO CP CR CU CV CW CX CY CZ DE DG DJ DK DM DO DZ EA EC EE EG EH ER ES ET EU FI FJ FK FM FO FR " +
        "GA GB GD GE GF GG GH GI GL GM GN GP GQ GR GS GT GU GW GY HK HM HN HR HT HU IC ID IE IL IM IN IO IQ IR IS IT JE JM JO JP " +
        "KE KG KH KI KM KN KP KR KW KY KZ LA LB LC LI LK LR LS LT LU LV LY MA MC MD ME MF MG MH MK ML MM MN MO MP MQ MR MS MT MU MV MW MX MY MZ " +
        "NA NC NE NF NG NI NL NO NP NR NU NZ OM PA PE PF PG PH PK PL PM PN PR PS PT PW PY QA RE RO RS RU RW " +
        "SA SB SC SD SE SG SH SI SJ SK SL SM SN SO SR SS ST SV SX SY SZ TA TC TD TF TG TH TJ TK TL TM TN TO TR TT TV TW TZ " +
        "UA UG UM UN US UY UZ VA VC VE VG VI VN VU WF WS XK YE YT ZA ZM ZW"

    private fun flagOf(cc: String): String {
        val a = Character.codePointAt(cc, 0) - 0x41 + 0x1F1E6
        val b = Character.codePointAt(cc, 1) - 0x41 + 0x1F1E6
        return cp(a) + cp(b)
    }

    // Built from Unicode emoji blocks and filtered by what this phone's emoji font can actually draw.
    val EM: List<Pair<String, List<String>>> by lazy {
        val full = BASE.map { if (it.first == "👤") it.first to (it.second + people(it.second)) else it }
        // Sort every other emoji into its own category (flags keep their list)
        val paint = android.graphics.Paint()
        val joined = listOf(
            1 to "🖕",
            0 to "😶\u200D🌫\uFE0F", 0 to "😮\u200D💨", 0 to "😵\u200D💫", 0 to "🙂\u200D↔\uFE0F", 0 to "🙂\u200D↕\uFE0F",
            3 to "🐦\u200D🔥", 3 to "🐦\u200D⬛", 3 to "🐈\u200D⬛", 3 to "🐕\u200D🦺", 3 to "🐻\u200D❄\uFE0F",
            4 to "🍋\u200D🟩", 4 to "🍄\u200D🟫", 7 to "⛓\uFE0F\u200D💥", 8 to "❤\uFE0F\u200D🔥", 8 to "❤\uFE0F\u200D🩹"
        ).filter { Build.VERSION.SDK_INT >= 23 && paint.hasGlyph(it.second) }
        val extra = more(full).map { groupOf(it.codePointAt(0)) to it } + joined
        val dull = setOf("👤", "👥") // flat silhouettes that vanish on dark themes
        val sorted = full.mapIndexed { i, c ->
            c.first to (c.second + extra.filter { it.first == i }.map { it.second }).distinct().filter { it !in dull && !sameSex(it) }
        }
        // same order as the category icons: people before hand gestures, travel before sport
        listOf(0, 2, 1, 3, 4, 6, 5, 7, 8, 9).filter { it < sorted.size }.map { sorted[it] }
    }

    // Same-gender couples, kisses and two-parent families are left out
    private fun sameSex(e: String): Boolean {
        val p = e.replace("\uFE0F", "").split("\u200D")
        val adult = p.size >= 3 && (p[0] == "👨" || p[0] == "👩")
        return adult && (p[1] == p[0] || (p[1] == "❤" && p.last() == p[0]))
    }

    // 0 smileys, 1 hands, 2 people, 3 animals and nature, 4 food, 5 activities, 6 travel, 7 objects, 8 symbols
    private fun groupOf(c: Int): Int = when (c) {
        0x2764, in 0x1F493..0x1F49F, 0x1F90D, 0x1F90E, 0x1F9E1, in 0x1FA75..0x1FA77 -> 8
        in 0x1F600..0x1F644, in 0x1F910..0x1F917, in 0x1F920..0x1F925, in 0x1F927..0x1F92F, in 0x1F970..0x1F97A,
        0x1F9D0, in 0x1FAE0..0x1FAEF, in 0x1F479..0x1F480, in 0x1F47B..0x1F47F, 0x1F4A9, 0x2639, 0x263A -> 0
        in 0x1F440..0x1F450, 0x1F485, 0x1F4AA, 0x1F590, 0x1F595, 0x1F596, 0x1F64C, 0x1F64F, 0x261D, in 0x270A..0x270D,
        0x1F90C, 0x1F90F, in 0x1F918..0x1F91F, 0x1F932, 0x1F933, in 0x1F9B4..0x1F9BF, in 0x1FAF0..0x1FAFF -> 1
        in 0x1F466..0x1F487, in 0x1F645..0x1F64E, 0x1F926, in 0x1F930..0x1F939, 0x1F977,
        in 0x1F9D1..0x1F9DF, in 0x1FAC0..0x1FAC5 -> 2
        in 0x1F32D..0x1F330, in 0x1F345..0x1F37F, in 0x1F950..0x1F96F, in 0x1F9C0..0x1F9CB, in 0x1FAD0..0x1FADF -> 4
        in 0x1F331..0x1F344, in 0x1F400..0x1F43F, 0x1F940, in 0x1F980..0x1F9AE, in 0x1FAB0..0x1FABF,
        0x1FACE, 0x1FACF -> 3
        in 0x1F380..0x1F3D3, in 0x1F93A..0x1F94F, 0x26BD, 0x26BE, 0x26F3, in 0x26F7..0x26F9, 0x1F9E9, 0x1F9F8,
        0x1FA80, 0x1FA81, in 0x1FA84..0x1FA86 -> 5
        in 0x1F300..0x1F32C, in 0x1F3D4..0x1F3F0, in 0x1F5FA..0x1F5FF, in 0x1F680..0x1F6A8, in 0x1F6D1..0x1F6FF,
        in 0x2600..0x2604, 0x26A1, 0x26C4, 0x26C5, 0x26EA, in 0x26F0..0x26F5, 0x26FA, 0x26FD, 0x2708,
        0x231A, 0x231B, in 0x23F0..0x23F3, 0x1F9ED, 0x1F9F3 -> 6
        in 0x2194..0x2BFF, in 0x1F000..0x1F2FF, in 0x1F4A0..0x1F4AF, in 0x1F500..0x1F53D, in 0x1F6A9..0x1F6CF,
        in 0x1F7E0..0x1F7F0 -> 8
        else -> 7
    }

    // Jobs, gestures, activities and families; only those this phone can draw
    private fun people(have: List<String>): List<String> {
        val join = "\u200D"
        val who = listOf("🧑", "👨", "👩")
        val out = ArrayList<String>()
        fun words(t: String) = t.split(" ")
        out.addAll(words("🤴 👸 🫅 🧔 🧓 👲 🧕 🤰 🫃 🫄 🤱 🎅 🤶 💃 🕺 🕴\uFE0F 🛀 🛌 🫂 👣"))
        for (role in words("⚕\uFE0F 🎓 🏫 ⚖\uFE0F 🌾 🍳 🔧 🏭 💼 🔬 💻 🎤 🎨 ✈\uFE0F 🚀 🚒 🍼 🎄 🦰 🦱 🦳 🦲 🦯 🦼 🦽"))
            who.forEach { out.add(it + join + role) }
        for (act in words("👮 🕵 💂 👷 👳 👱 🤵 👰 🙍 🙎 🙅 🙆 💁 🙋 🧏 🙇 🤦 🤷 💆 💇 🚶 🧍 🧎 🏃 👯 🧖 🧗 🏌 🏄 🚣 🏊 ⛹ 🏋 🚴 🚵 🤸 🤼 🤽 🤾 🤹 🧘 🦸 🦹 🧙 🧚 🧛 🧜 🧝 🧞 🧟")) {
            val plain = if (act in listOf("🕵", "🏌", "⛹", "🏋")) act + "\uFE0F" else act
            out.add(plain)
            out.add(plain + join + "♂\uFE0F")
            out.add(plain + join + "♀\uFE0F")
        }
        // couples, kisses and families
        val heart = join + "❤\uFE0F" + join
        out.addAll(words("👫 👭 👬 💑 💏 👪"))
        for (pair in listOf("👩 👨")) {
            val (a, c) = words(pair)
            out.add(a + heart + c)
            out.add(a + heart + "💋" + join + c)
        }
        for (parents in listOf("👨 👩", "👩", "👨"))
            for (kids in listOf("👦", "👧", "👧 👦", "👦 👦", "👧 👧"))
                out.add((words(parents) + words(kids)).joinToString(join))
        val seen = have.map { it.replace("\uFE0F", "") }.toHashSet()
        val paint = android.graphics.Paint()
        return out.filter {
            it.replace("\uFE0F", "") !in seen && (Build.VERSION.SDK_INT < 23 || paint.hasGlyph(it))
        }
    }

    // Every other emoji this phone can draw (flags left out)
    private fun more(have: List<Pair<String, List<String>>>): List<String> {
        if (Build.VERSION.SDK_INT < 28) return emptyList()
        val seen = have.flatMap { it.second }.map { it.replace("\uFE0F", "") }.toHashSet()
        val flags = setOf(0x1F3C1, 0x1F6A9, 0x1F38C, 0x1F3F3, 0x1F3F4)
        val paint = android.graphics.Paint()
        val out = ArrayList<String>()
        for (c in (0x2194..0x2BFF) + (0x1F000..0x1FAFF)) {
            if (c in flags || c in 0x1F1E6..0x1F1FF || c in 0x1F3FB..0x1F3FF) continue
            if (!android.icu.lang.UCharacter.hasBinaryProperty(c, android.icu.lang.UProperty.EMOJI)) continue
            val plain = String(Character.toChars(c))
            if (plain in seen) continue
            val s = if (android.icu.lang.UCharacter.hasBinaryProperty(c, android.icu.lang.UProperty.EMOJI_PRESENTATION)) plain else plain + "\uFE0F"
            if (paint.hasGlyph(s)) out.add(s)
        }
        return out
    }

    private val BASE: List<Pair<String, List<String>>> by lazy {
        val paint = android.graphics.Paint()

        fun make(strict: Boolean): List<Pair<String, List<String>>> {
            fun ok(s: String): Boolean {
                if (!strict || Build.VERSION.SDK_INT < 23) return true
                return try { paint.hasGlyph(s) } catch (e: Throwable) { true }
            }

            fun cat(rs: List<IntRange>, vs: List<Int> = emptyList(), seqs: List<String> = emptyList()): List<String> {
                val out = LinkedHashSet<String>()
                for (rg in rs) for (c in rg) {
                    val s = cp(c)
                    if (ok(s)) out.add(s)
                }
                for (c in vs) {
                    val s = cp(c) + "\uFE0F"
                    if (ok(s)) out.add(s)
                }
                for (s in seqs) if (ok(s)) out.add(s)
                return out.toList()
            }

            val smileys = cat(
                listOf(
                    0x1F600..0x1F644, 0x1F648..0x1F64A, 0x1F910..0x1F917, 0x1F920..0x1F925, 0x1F927..0x1F92F,
                    0x1F970..0x1F976, 0x1F978..0x1F97A, 0x1F9D0..0x1F9D0, 0x1FAE0..0x1FAE8,
                    0x1F479..0x1F47B, 0x1F47D..0x1F47F, 0x1F480..0x1F480, 0x1F48B..0x1F48B,
                    0x1F493..0x1F49F, 0x1F4A2..0x1F4AF, 0x1F5A4..0x1F5A4, 0x1F90D..0x1F90E,
                    0x1F9E1..0x1F9E1, 0x1FA75..0x1FA77, 0x1F525..0x1F525, 0x2728..0x2728
                ),
                vs = listOf(0x263A, 0x2639, 0x2620, 0x2763, 0x2764),
                seqs = listOf(seq(0x2764, 0xFE0F, 0x200D, 0x1F525), seq(0x2764, 0xFE0F, 0x200D, 0x1FA79))
            )

            // Hand gestures only
            val hands = cat(
                listOf(
                    0x1F446..0x1F450, 0x1F64C..0x1F64C, 0x1F64F..0x1F64F, 0x1F595..0x1F596, 0x1F90C..0x1F90C,
                    0x1F90F..0x1F90F, 0x1F918..0x1F91F, 0x1F932..0x1F933, 0x1FAF0..0x1FAF8, 0x270A..0x270B,
                    0x1F4AA..0x1F4AA
                ),
                vs = listOf(0x261D, 0x270C, 0x270D, 0x1F590)
            )

            // People, body parts and activities done by people
            val people = cat(
                listOf(
                    0x1F440..0x1F445, 0x1F464..0x1F478, 0x1F47C..0x1F47C, 0x1F481..0x1F483, 0x1F485..0x1F487,
                    0x1F57A..0x1F57A, 0x1F645..0x1F64B, 0x1F64D..0x1F64E, 0x1F6A3..0x1F6A3, 0x1F6B4..0x1F6B6,
                    0x1F6C0..0x1F6C0, 0x1F6CC..0x1F6CC, 0x1F926..0x1F926, 0x1F930..0x1F931, 0x1F934..0x1F939,
                    0x1F93C..0x1F93E, 0x1F977..0x1F977, 0x1F9B0..0x1F9B9, 0x1F9BB..0x1F9BB, 0x1F9BE..0x1F9BF,
                    0x1F9CC..0x1F9CF, 0x1F9D1..0x1F9DF, 0x1F9E0..0x1F9E0, 0x1FAC0..0x1FAC5
                ),
                vs = listOf(0x1F441, 0x1F574, 0x1F575, 0x1F3CB, 0x1F3CC, 0x26F7, 0x26F9, 0x1F5E3)
            )

            val nature = cat(
                listOf(
                    0x1F300..0x1F320, 0x1F330..0x1F335, 0x1F337..0x1F344, 0x1F400..0x1F43E, 0x1F490..0x1F490,
                    0x1F4A7..0x1F4A7, 0x1F940..0x1F940, 0x1F980..0x1F9AE, 0x1FAB0..0x1FABF, 0x26A1..0x26A1,
                    0x26C4..0x26C5, 0x2B50..0x2B50
                ),
                vs = listOf(0x2600, 0x2601, 0x2602, 0x2603, 0x2604, 0x2618, 0x2744, 0x26C8, 0x1F321, 0x1F324, 0x1F325,
                    0x1F326, 0x1F327, 0x1F328, 0x1F329, 0x1F32A, 0x1F32B, 0x1F32C, 0x1F43F, 0x1F54A, 0x1F577, 0x1F578),
                seqs = listOf(seq(0x1F43B, 0x200D, 0x2744, 0xFE0F), seq(0x1F426, 0x200D, 0x2B1B))
            )

            val food = cat(
                listOf(
                    0x1F32D..0x1F32F, 0x1F345..0x1F37C, 0x1F37E..0x1F37F, 0x1F942..0x1F944, 0x1F950..0x1F96F,
                    0x1F9C0..0x1F9CB, 0x1FAD0..0x1FADB, 0x2615..0x2615
                ),
                vs = listOf(0x1F336, 0x1F37D)
            )

            val activity = cat(
                listOf(
                    0x1F383..0x1F393, 0x1F3A0..0x1F3CA, 0x1F3CF..0x1F3D3, 0x1F3F8..0x1F3F9, 0x1F93F..0x1F93F,
                    0x1F941..0x1F941, 0x1F945..0x1F945, 0x1F947..0x1F94F, 0x1F004..0x1F004, 0x1F0CF..0x1F0CF,
                    0x26BD..0x26BE, 0x26F3..0x26F3
                ),
                vs = listOf(0x1F396, 0x1F397, 0x1F39E, 0x1F39F, 0x26F8, 0x265F, 0x2660, 0x2663, 0x2665, 0x2666)
            )

            val travel = cat(
                listOf(
                    0x1F3E0..0x1F3F0, 0x1F54B..0x1F54E, 0x1F5FB..0x1F5FF, 0x1F680..0x1F6A9, 0x1F6B2..0x1F6B2,
                    0x1F6D0..0x1F6D7, 0x1F6DC..0x1F6DF, 0x1F6EB..0x1F6EC, 0x1F6F4..0x1F6FC, 0x2693..0x2693,
                    0x26EA..0x26EA, 0x26F2..0x26F2, 0x26F5..0x26F5, 0x26FA..0x26FA, 0x26FD..0x26FD
                ),
                vs = listOf(0x1F3CD, 0x1F3CE, 0x1F3D4, 0x1F3D5, 0x1F3D6, 0x1F3D7, 0x1F3D8, 0x1F3D9, 0x1F3DA, 0x1F3DB,
                    0x1F3DC, 0x1F3DD, 0x1F3DE, 0x1F3DF, 0x1F5FA, 0x1F6E3, 0x1F6E4, 0x1F6E5, 0x1F6E9, 0x1F6F0, 0x1F6F3,
                    0x26E9, 0x26F0, 0x26F1, 0x26F4, 0x2708)
            )

            val objects = cat(
                listOf(
                    0x1F451..0x1F463, 0x1F484..0x1F484, 0x1F488..0x1F48A, 0x1F48C..0x1F48E, 0x1F4A1..0x1F4A1,
                    0x1F4B0..0x1F4B8, 0x1F4BA..0x1F4F2, 0x1F4F7..0x1F4FC, 0x1F4FF..0x1F4FF, 0x1F50B..0x1F513,
                    0x1F516..0x1F517, 0x1F526..0x1F52E, 0x1F6AA..0x1F6AA, 0x1F6BD..0x1F6BD, 0x1F6BF..0x1F6BF,
                    0x1F6C1..0x1F6C1, 0x1F6D2..0x1F6D2, 0x1F9AF..0x1F9AF, 0x1F9BA..0x1F9BA, 0x1F9BC..0x1F9BD,
                    0x1F9E2..0x1F9FF, 0x1FA70..0x1FA74, 0x1FA78..0x1FA7C, 0x1FA80..0x1FA88, 0x1FA90..0x1FAAF,
                    0x1F3FA..0x1F3FA, 0x231A..0x231B, 0x23F0..0x23F0, 0x23F3..0x23F3
                ),
                vs = listOf(0x2328, 0x260E, 0x2692, 0x2694, 0x2696, 0x2697, 0x2699, 0x26CF, 0x26D1, 0x26D3, 0x2702,
                    0x2709, 0x270F, 0x2712, 0x1F56F, 0x1F570, 0x1F5A5, 0x1F5A8, 0x1F5B1, 0x1F5B2, 0x1F5BC, 0x1F5C2,
                    0x1F5C3, 0x1F5C4, 0x1F5D1, 0x1F5D2, 0x1F5D3, 0x1F5DC, 0x1F5DD, 0x1F5DE, 0x1F5E1, 0x1F5F3,
                    0x1F6CB, 0x1F6CD, 0x1F6CE, 0x1F6CF, 0x1F6E0, 0x1F6E1, 0x1F6E2, 0x1F3F7, 0x1F4FD, 0x1F58A,
                    0x1F58B, 0x1F58C, 0x1F58D)
            )

            val symbols = cat(
                listOf(
                    0x2705..0x2705, 0x274C..0x274C, 0x274E..0x274E, 0x2753..0x2755, 0x2757..0x2757, 0x2795..0x2797,
                    0x27B0..0x27B0, 0x27BF..0x27BF, 0x2B1B..0x2B1C, 0x2B55..0x2B55, 0x23E9..0x23EC, 0x25FD..0x25FE,
                    0x2648..0x2653, 0x26CE..0x26CE, 0x26D4..0x26D4, 0x26AA..0x26AB, 0x267F..0x267F, 0x1F18E..0x1F18E,
                    0x1F191..0x1F19A, 0x1F201..0x1F201, 0x1F21A..0x1F21A, 0x1F22F..0x1F22F, 0x1F232..0x1F236,
                    0x1F238..0x1F23A, 0x1F250..0x1F251, 0x1F4B1..0x1F4B2, 0x1F4B9..0x1F4B9, 0x1F4DB..0x1F4DB,
                    0x1F4F3..0x1F4F6, 0x1F500..0x1F50A, 0x1F514..0x1F515, 0x1F518..0x1F524, 0x1F52F..0x1F53D,
                    0x1F6AB..0x1F6B1, 0x1F6B3..0x1F6B3, 0x1F6B7..0x1F6BC, 0x1F6BE..0x1F6BE, 0x1F6C2..0x1F6C5,
                    0x1F7E0..0x1F7EB, 0x1F7F0..0x1F7F0
                ),
                vs = listOf(0xA9, 0xAE, 0x2122, 0x2139, 0x2194, 0x2195, 0x2196, 0x2197, 0x2198, 0x2199, 0x21A9, 0x21AA,
                    0x2934, 0x2935, 0x23CF, 0x23ED, 0x23EE, 0x23EF, 0x23F1, 0x23F2, 0x23F8, 0x23F9, 0x23FA, 0x24C2,
                    0x25AA, 0x25AB, 0x25B6, 0x25C0, 0x25FB, 0x25FC, 0x2640, 0x2642, 0x2695, 0x267B, 0x269C, 0x2668,
                    0x262A, 0x262E, 0x262F, 0x2626, 0x271D, 0x2721, 0x2638, 0x2622, 0x2623, 0x26A0, 0x2B05, 0x2B06,
                    0x2B07, 0x2716, 0x2733, 0x2734, 0x2747, 0x203C, 0x2049, 0x3030, 0x303D, 0x3297, 0x3299, 0x267E,
                    0x1F170, 0x1F171, 0x1F17E, 0x1F17F, 0x1F202, 0x1F237, 0x27A1),
                seqs = ("0123456789#*").map { it + "\uFE0F\u20E3" }
            )

            val isoList = ISO.split(" ").filter { it.length == 2 }
            val firstFlags = listOf("ET", "ER", "DJ", "SO", "KE", "SD", "SS")
            val flagCodes = firstFlags + isoList.filter { it !in firstFlags }
            val flags = LinkedHashSet<String>()
            flagCodes.forEach { val s = flagOf(it); if (ok(s)) flags.add(s) }
            listOf(
                seq(0x1F3F4, 0xE0067, 0xE0062, 0xE0065, 0xE006E, 0xE0067, 0xE007F), // England
                seq(0x1F3F4, 0xE0067, 0xE0062, 0xE0073, 0xE0063, 0xE0074, 0xE007F), // Scotland
                seq(0x1F3F4, 0xE0067, 0xE0062, 0xE0077, 0xE006C, 0xE0073, 0xE007F), // Wales
                cp(0x1F3C1), cp(0x1F6A9), cp(0x1F38C), cp(0x1F3F4),
                seq(0x1F3F3, 0xFE0F),
                seq(0x1F3F4, 0x200D, 0x2620, 0xFE0F)
            ).forEach { if (ok(it)) flags.add(it) }

            return listOf(
                "😀" to smileys, "👋" to hands, "👤" to people, "🐻" to nature, "🍔" to food,
                "⚽" to activity, "🚗" to travel, "💡" to objects, "🔣" to symbols, "🏁" to flags.toList()
            )
        }

        val strict = make(true)
        if (strict.sumOf { it.second.size } < 50) make(false) else strict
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
        "$" to listOf("$", "€", "£", "¥", "₹", "¢", "ብር"),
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
    private var lang = "am"
    private var layer = "abc"
    private var shift = 0
    private var auto = false
    private var capNext = false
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

    private fun khDp() = p.getInt("kh", 50)
    private fun mode() = p.getString("mode", "sadis") ?: "sadis"
    private fun sh() = if (mode() == "sadis") 5 else 0
    private fun ch(base: Int) = (base + sh()).toChar().toString()
    private fun rb(c: Char) = 0x1200 + (((c.code - 0x1200) shr 3) shl 3)
    private fun up() = lang == "en" && layer == "abc" && (shift > 0 || auto)
    private fun before(n: Int): String = currentInputConnection?.getTextBeforeCursor(n, 0)?.toString() ?: ""
    private fun word(): String =
        Regex("""[\u1200-\u135F]+$|[A-Za-z']+$""").find(before(30))?.value ?: ""

    // Vibrates and clicks by itself, so the keyboard's own switches work
    // even when the phone's system touch feedback is turned off.
    private fun fb(v: View) {
        if (b("vib")) {
            @Suppress("DEPRECATION")
            val motor = getSystemService(VIBRATOR_SERVICE) as android.os.Vibrator
            if (motor.hasVibrator()) motor.vibrate(
                android.os.VibrationEffect.createOneShot(18, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
        }
        if (b("sound")) {
            val audio = getSystemService(AUDIO_SERVICE) as AudioManager
            // stay quiet when the phone is on silent or vibrate
            if (audio.ringerMode == AudioManager.RINGER_MODE_NORMAL)
                audio.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, 0.6f)
        }
    }

    // ---------- lifecycle ----------
    override fun onCreate() {
        super.onCreate()
        Thread { Lex.load(assets) }.start()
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
            visibility = if (lang == "am") View.VISIBLE else View.GONE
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

    // On-device English proofreading (ML Kit GenAI, supported phones only)
    private fun offlineFixCard(box: LinearLayout, sel: String?, src: String) {
        if (Build.VERSION.SDK_INT < 26 || src.isBlank() || src.any { isE(it) }) return
        val kind = (currentInputEditorInfo?.inputType ?: 0) and android.text.InputType.TYPE_MASK_VARIATION
        if (kind == android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            kind == android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
            kind == android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD) return
        val status = TextView(this).apply {
            text = "📴 Offline grammar fix (English)"
            textSize = 14f
            setTextColor(col(3))
        }
        var busy = false
        var result: String? = null
        box.addView(card(true, status) {
            val ready = result
            val ic = currentInputConnection
            if (ready != null && ic != null) {
                val same = if (sel != null) ic.getSelectedText(0)?.toString() == sel else before(src.length) == src
                if (same) {
                    if (sel == null) ic.deleteSurroundingText(src.length, 0)
                    ic.commitText(ready, 1)
                    lastAiOriginal = src
                    lastAiResult = ready
                    lastBase = -1
                    aiPanel()
                } else status.text = "Text changed. Open AI again"
            } else if (!busy) {
                busy = true
                status.text = "Checking…"
                Thread {
                    val out = runCatching { proofread(src.trim()) }
                    status.post {
                        busy = false
                        out.onSuccess {
                            val fixed = it + src.takeLastWhile { ch -> ch.isWhitespace() }
                            if (fixed == src) status.text = "✓ No mistakes found"
                            else { result = fixed; status.text = "Tap to apply:\n$fixed" }
                        }.onFailure { status.text = it.message ?: "Offline fix failed" }
                    }
                }.start()
            }
        })
    }

    // Runs on a background thread. The first use may download Google's model.
    private fun proofread(text: String): String {
        val options = com.google.mlkit.genai.proofreading.ProofreaderOptions.builder(this)
            .setInputType(com.google.mlkit.genai.proofreading.ProofreaderOptions.InputType.KEYBOARD)
            .setLanguage(com.google.mlkit.genai.proofreading.ProofreaderOptions.Language.ENGLISH)
            .build()
        val client = com.google.mlkit.genai.proofreading.Proofreading.getClient(options)
        try {
            val state = client.checkFeatureStatus().get()
            if (state == com.google.mlkit.genai.common.FeatureStatus.UNAVAILABLE)
                throw IllegalStateException("This phone doesn't support offline grammar fix")
            if (state != com.google.mlkit.genai.common.FeatureStatus.AVAILABLE) {
                client.downloadFeature(object : com.google.mlkit.genai.common.DownloadCallback {
                    override fun onDownloadStarted(bytesToDownload: Long) {}
                    override fun onDownloadProgress(totalBytesDownloaded: Long) {}
                    override fun onDownloadCompleted() {}
                    override fun onDownloadFailed(e: com.google.mlkit.genai.common.GenAiException) {}
                }).get()
            }
            val request = com.google.mlkit.genai.proofreading.ProofreadingRequest.builder(text).build()
            return client.runInference(request).get().results.firstOrNull()?.text ?: text
        } finally {
            client.close()
        }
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
        offlineFixCard(box, sel, src)
        if (src.isBlank()) {
            action("Type or select some text first", src)
        } else {
            action("✦ Fix everything", punctuate(fixGrammar(src, atStart)))
            action("Grammar", fixGrammar(src, atStart))
            action("Spacing", fixSpacing(src))
            action("Punctuation", punctuate(src))
            action("Title Case", Regex("""(?<![\p{L}'’])[a-z]""").replace(src) { it.value.uppercase() })
            action("UPPERCASE", src.uppercase())
            action("lowercase", src.lowercase())
            if (box.childCount == 0) box.addView(TextView(this).apply { text = "✓ Text looks clean"; setTextColor(col(3)); gravity = Gravity.CENTER })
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
        panel("AI WRITING FIX", box)
    }

    // ---------- text operations ----------
    // cap = true when the text just committed ends a sentence (next letter becomes a capital)
    private fun commit(s: String, cap: Boolean = false) {
        lastAutoSpace = false
        capNext = cap
        val w = if (s.isNotEmpty() && !s[0].isLetter()) word() else ""
        if (w.length > 1) learn(w)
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

    // Full stop: removes a stray space before it, then adds the mark plus a space
    private fun dot(s: String) {
        // attach the mark to the last word, however many spaces follow it
        val t = before(16)
        val spaces = t.length - t.trimEnd(' ').length
        if (spaces > 0 && spaces < t.length) currentInputConnection?.deleteSurroundingText(spaces, 0)
        commit("$s ", s == "." || s == "!" || s == "?")
        lastAutoSpace = true
    }

    private fun del() {
        lastAutoSpace = false
        capNext = false
        val ic = currentInputConnection ?: return
        if (!ic.getSelectedText(0).isNullOrEmpty()) ic.commitText("", 1)
        else {
            val t = before(2)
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
        val t = before(2)
        if (b("dsp") && t.length == 2 && t[1] == ' ' && !t[0].isWhitespace() && t[0] !in ".።!?,") {
            currentInputConnection?.deleteSurroundingText(1, 0)
            commit(if (lang == "am") "። " else ". ", lang == "en")
        } else commit(" ")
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
        auto = lang == "en" && b("caps") && !noCap() && (flag || sentenceStart() || sys)
        if (up() != rendUp) render()
        refreshStrip()
    }

    // ---------- prediction ----------
    private fun learn(w: String) {
        if (isTi || isOm) return
        if (w.length < 2) return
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
        if (isTi || isOm) {
            val typed = word()
            val found = Lex.other(isTi, if (isOm) typed.lowercase() else typed, limit)
            val capital = isOm && (if (typed.isEmpty()) up() else typed[0].isUpperCase())
            return if (capital) found.map { cap1(it) } else found
        }
        val w = word()
        if (w.isEmpty()) {
            val base = if (lang == "am") listOf("ሰላም", "እንዴት", "አመሰግናለሁ", "እሺ", "በጣም", "ጥሩ", "ዛሬ", "ነገ", "እባክህ")
            else listOf("I", "the", "Thank", "Hello", "Please", "Good", "Today", "Thanks", "Yes")
            val shown = if (lang == "en" && up()) base.map { cap1(it) } else base
            return shown.take(limit)
        }
        val e = isE(w[0])
        val out = ArrayList<String>()
        fun add(c: String) {
            if (c != w && !out.contains(c) && out.size < limit) out.add(c)
        }

        val learnedPool = learned.entries.sortedByDescending { it.value }.map { it.key }.filter { it.isNotEmpty() && isE(it[0]) == e }
        val builtin = if (e) D.AM else D.EN
        for (c in learnedPool + builtin) {
            if (out.size >= limit) break
            val ok = if (e) c.length >= w.length && w.indices.all { ((c[it].code - 0x1200) shr 3) == ((w[it].code - 0x1200) shr 3) }
            else c.startsWith(w, true)
            if (ok) add(c)
        }
        if (out.size < limit) {
            val extra = if (e) Lex.amPrefix(w, limit * 2) else Lex.enPrefix(w, limit * 2)
            for (c in extra) add(c)
        }
        return if (!e && w[0].isUpperCase()) out.map { cap1(it) } else out
    }

    private fun refreshStrip() {
        if (!::strip.isInitialized) return

        if (lastBase >= 0 && before(lastStr.length) != lastStr) {
            lastBase = -1
        }

        val activeWord = word()
        val hasVowelStrip = lastBase >= 0 && lang == "am"
        val isTyping = activeWord.isNotEmpty() && b("suggest")
        tray.removeAllViews()
        val amPreds = lang == "am" && (hasVowelStrip || isTyping) && b("suggest")
        tray.visibility = if (hasVowelStrip || amPreds) View.VISIBLE else View.GONE
        // While composing Amharic the tray takes the toolbar's place
        strip.visibility = tray.visibility.let { if (it == View.VISIBLE) View.GONE else View.VISIBLE }
        if (amPreds) tray.addView(predBar(), LinearLayout.LayoutParams(MATCH, dp(38)))
        if (hasVowelStrip) {
            // One flat row: family heads first, then every form of the current letter
            val row = LinearLayout(this)
            row.gravity = Gravity.CENTER_VERTICAL
            val heads = groups().firstOrNull { lastBase in it }?.size ?: 0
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
            val eighthNow = D.EIGHTH[lastBase] == lastStr[0].code
            val group = groups().firstOrNull { lastBase in it } ?: emptyList()

            group.forEach { fam ->
                val cpv: Int? = if (eighthNow) D.EIGHTH[fam] else (fam + ord).takeIf { D.valid(it) }
                if (cpv != null) {
                    addChip(cpv.toChar().toString(), fam == lastBase, true) { replaceStr(fam, cpv.toChar().toString()) }
                }
            }
            for (o in 0..6) {
                if (D.valid(lastBase + o)) {
                    addChip((lastBase + o).toChar().toString(), !eighthNow && o == ord, false) { replaceLast(lastBase, o) }
                }
            }
            val e8 = D.EIGHTH[lastBase]
            if (e8 != null) {
                addChip(e8.toChar().toString(), eighthNow, false) { replaceStr(lastBase, e8.toChar().toString()) }
            }
            tray.addView(row, LinearLayout.LayoutParams(MATCH, dp(46)))
            tray.addView(View(this).apply { setBackgroundColor(mix(col(3), col(1), 0.72f)) },
                LinearLayout.LayoutParams(MATCH, dp(1)).apply { setMargins(0, dp(1), 0, dp(1)) })
        }

        if (lang == "am" || !isTyping) {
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
            val topThree = if (b("suggest")) preds(3) else emptyList()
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
                        setOnClickListener { fb(it); showPredBar = false; applyPred(w) }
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
        closePredPopup()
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
            isOutsideTouchable = true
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

    private fun applyPred(w: String) {
        lastAutoSpace = false
        capNext = false
        if (shift == 1) shift = 0
        val cw = word()
        currentInputConnection?.deleteSurroundingText(cw.length, 0)
        currentInputConnection?.commitText("$w ", 1)
        learn(w)
        lastBase = -1
        afterEdit()
    }

    // ---------- layouts ----------
    // Tigrinya and Afaan Oromoo share the Ethiopic and Latin layouts with a few differences
    private var downX = 0f
    private var tigFlag = false
    private var oroFlag = false
    private val isTi get() = lang == "am" && tigFlag
    private val isOm get() = lang == "en" && oroFlag
    private val spaceNames = listOf("English", "አማርኛ", "ትግርኛ", "Afaan Oromoo")

    private fun tongue() = if (isTi) 2 else if (isOm) 3 else if (lang == "am") 1 else 0

    private fun cycleLanguage(step: Int) {
        val next = (tongue() + step + 4) % 4
        lang = if (next == 1 || next == 2) "am" else "en"
        tigFlag = next == 2
        oroFlag = next == 3
        layer = "abc"; shift = 0; lastBase = -1
        render()
        afterEdit()
    }

    // In Tigrinya ኸ is a letter of its own, so it is not tucked under ከ
    private fun groups(): List<List<Int>> = if (isTi) D.G.filter { it[0] != 0x12A8 } else D.G

    // Amharic keeps only ኈ; Tigrinya adds its velar families
    private fun velars(base: Int): List<Int> = when {
        !isTi -> if (base == 0x1200) D.X['ሀ'] ?: emptyList() else emptyList()
        base == 0x1250 -> listOf(0x1258) // ቘ
        base == 0x12B8 -> listOf(0x12C0) // ዀ
        else -> D.X[base.toChar()] ?: emptyList()
    }

    private fun rel(base: Int): List<Int> {
        val g = groups().firstOrNull { base in it }?.filter { it != base } ?: emptyList()
        return g + velars(base)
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

    private fun sy(s: String) = D.sp(s).map { ck(it) }
    private fun bs() = K("⌫", 1.5f, 1, rep = true, tap = { del() })
    private fun fnk(l: String, w: Float, f: () -> Unit) = K(l, w, 1, tap = f)

    private fun bottom(): List<K> {
        val abc = layer == "abc"
        val am = lang == "am"
        val pc = if (am) "፣" else ","
        val dt = if (am) "።" else "."
        val keys = listOf(
            K(if (abc) "?123" else if (am) "ሀለሐ" else "ABC", 1.3f, 1, tall = false, tap = { layer = if (abc) "num" else "abc"; render() }),
            K(pc, 1f, 1, D.symAlts[pc] ?: emptyList(), tall = false, tap = { commit(pc) }),
            K("AB/ሀሁ", 1.2f, 1, tall = false, tap = { lang = if (am) "en" else "am"; tigFlag = false; oroFlag = false; layer = "abc"; shift = 0; lastBase = -1; render(); afterEdit() }),
            K(spaceNames[tongue()], 3.8f, 0, tall = false, tap = { space() }),
            K(dt, 1f, 1, D.symAlts[dt] ?: emptyList(), tall = false,
                pick = { s -> if (s == "." || s == "።" || s == "!" || s == "?") dot(s) else commit(s) },
                tap = { dot(dt) }),
            K("↵", 1.35f, 1, tall = false, tap = { enter() })
        )
        if (layer != "num" && layer != "sym") return keys
        // on numbers and symbols the AB/ሀሁ spot opens the number pad
        return keys.map { if (it.label == "AB/ሀሁ") K("1234", 1.2f, 1, tall = false, tap = { layer = "pad"; render() }) else it }
    }

    private fun render() {
        rendUp = up()
        if (::togBox.isInitialized) togBox.visibility = if (lang == "am") View.VISIBLE else View.GONE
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
            lang == "am" -> listOf(
                D.ROWS[0].map { ek(it) },
                D.ROWS[1].map { ek(it) },
                (if (isTi) D.ROWS[2] + listOf('ቐ', 'ኸ') else D.ROWS[2]).map { ek(it) } + bs()
            )
            else -> listOf(
                "qwertyuiop".mapIndexed { i, c -> ck(c.toString(), "${(i + 1) % 10}" + (D.EA[c] ?: "")) },
                "asdfghjkl".map { ck(it.toString(), D.EA[it] ?: "") } +
                    (if (isOm) listOf(K("'", 1f, tap = { commit("'") })) else emptyList()),
                listOf(K(if (shift == 2) "⇪" else if (up()) "⬆" else "⇧", 1.45f, if (up()) 2 else 1, tap = { shiftTap() })) +
                    "zxcvbnm".map { ck(it.toString(), D.EA[it] ?: "") } + bs()
            )
        }
        val nums = if (lang == "en" && layer == "abc" && p.getBoolean("numrow", false))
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
                K("AB/ሀሁ", 1f, 1, tap = { lang = if (lang == "am") "en" else "am"; tigFlag = false; oroFlag = false; layer = "abc"; shift = 0; lastBase = -1; render(); afterEdit() }),
                K("*#(", 1f, 1, tap = { layer = "num"; render() }),
                digit("0"),
                side(",", ",", 1f),
                side(".", ".", 1f),
                K("↵", 1.35f, 1, tap = { enter() })
            )
        )
    }

    // Two short labels, one above the other. For AB/ሀሁ, a divider and green shine show the active keyboard.
    private fun stacked(top: String, bottom: String): LinearLayout {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER
        val isLang = top == "AB"
        listOf(top, bottom).forEachIndexed { i, label ->
            val on = isLang && (if (i == 0) lang == "en" else lang == "am")
            val line = LinearLayout(this)
            line.gravity = Gravity.CENTER
            line.addView(TextView(this).apply {
                text = label
                textSize = 13f
                typeface = boldOf(tfFor(label))
                includeFontPadding = false
                maxLines = 1
                setTextColor(if (isLang && !on) mix(col(3), col(2), 0.6f) else col(3))
                if (on) {
                    // green shine; a deeper green keeps it readable on light themes
                    setTextColor(Color.parseColor(if (isDark()) "#5DFF8A" else "#0A8F3C"))
                    setShadowLayer(dp(6).toFloat(), 0f, 0f, Color.parseColor("#22E65C"))
                    setPadding(dp(4), 0, dp(4), 0)
                }
            })
            box.addView(line)
            if (isLang && i == 0) box.addView(View(this).apply { setBackgroundColor(mix(col(3), col(2), 0.6f)) },
                LinearLayout.LayoutParams(dp(24), dp(1)).apply { setMargins(0, dp(2), 0, dp(2)) })
        }
        return box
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

        val isShift = k.label in listOf("⇧", "⬆", "⇪")
        val isUtility = k.style == 1 || isShift || k.label == "⌫"
        t.textSize = when {
            isShift -> 14f
            k.style == 1 -> 14.5f
            k.label in spaceNames -> 15f
            isEth(k.label) -> 24f
            else -> 25f
        }
        if (isUtility) {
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
            lang == "am" && layer == "abc" && k.style == 0 && k.label.isNotEmpty() -> {
                val sadis = mode() == "sadis"
                val velar = if (!isTi) null else when (rb(k.label[0])) {
                    0x1240 -> "ቈ"; 0x12A8 -> "ኰ"; 0x1310 -> "ጐ"; 0x1250 -> "ቘ"; 0x12B8 -> "ዀ"
                    else -> null
                }
                velar ?: if (isTi && rb(k.label[0]) == 0x12A8) null else when (rb(k.label[0])) {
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

            // Language switch: shows the language you will switch to
            k.label == "AB/ሀሁ" -> stacked("AB", "ሀሁ").apply { background = keyBg }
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
                downX = e.rawX
                fb(v)
                held = false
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
                val dx = e.rawX - downX
                if (k.label in spaceNames && e.actionMasked == MotionEvent.ACTION_UP && Math.abs(dx) > dp(40)) {
                    cycleLanguage(if (dx > 0) 1 else -1)
                    return true
                }
                val pw = popup
                if (pw != null) {
                    val s = popItems.getOrNull(hi)?.text?.toString()
                    pw.dismiss()
                    popup = null
                    if (s != null && e.actionMasked == MotionEvent.ACTION_UP) {
                        val f: (String) -> Unit = k.pick ?: { x -> commit(x) }
                        f(s)
                    }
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
        val bg = rr(mix(col(2), col(1), 0.15f), 9)
        bg.setStroke(dp(1), col(4))
        box.background = bg
        box.setPadding(dp(2), dp(2), dp(2), dp(2))
        k.alts.chunked(8).forEach { chunk ->
            val r = LinearLayout(this)
            chunk.forEach { s ->
                val t = TextView(this)
                t.text = s
                t.textSize = 15f
                t.gravity = Gravity.CENTER
                t.includeFontPadding = false
                t.typeface = tfFor(s)
                t.setTextColor(col(3))
                t.layoutParams = LinearLayout.LayoutParams(dp(26), dp(30)).apply {
                    setMargins(dp(1), dp(1), dp(1), dp(1))
                }
                val c0 = s.firstOrNull()?.code ?: 0
                val main = isEth(s) && isEth(k.label) && !D.EIGHTH.containsValue(c0) &&
                    (s == k.label || rb(s[0]) != rb(k.label[0]))
                t.tag = main
                if (main) { t.setTextColor(col(4)); t.background = rr(mix(col(2), col(4), 0.25f), 8) }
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
    }

    private fun track(e: MotionEvent) {
        hi = -1
        popItems.forEachIndexed { i, t ->
            val l = IntArray(2)
            t.getLocationOnScreen(l)
            val inside = e.rawX >= l[0] && e.rawX <= l[0] + t.width && e.rawY >= l[1] && e.rawY <= l[1] + t.height
            val main = t.tag == true
            t.background = if (inside) rr(col(4), 8) else if (main) rr(mix(col(2), col(4), 0.25f), 8) else null
            t.setTextColor(if (inside) onAcc() else if (main) col(4) else col(3))
            if (inside) hi = i
        }
    }

    // ---------- panels ----------
    private fun panel(title: String, content: View) {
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
        dn.textSize = 16f
        dn.setTextColor(onAcc())
        dn.background = rr(col(4), 20)
        dn.setPadding(dp(22), dp(8), dp(22), dp(8))
        dn.setOnClickListener { fb(it); render() }
        hd.addView(dn)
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

    private fun card(on: Boolean, v: View, f: () -> Unit): View {
        val c = LinearLayout(this)
        val bg = rr(if (on) mix(col(2), col(4), 0.25f) else col(2), 14)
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
                box.addView(card(o.id == cur, v) {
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
            column("አማርኛ", FontCat.AM, "fam", listOf("am_system"), "ሰላም ሀሁ"),
            LinearLayout.LayoutParams(0, WRAP, 1f)
        )
        row.addView(
            column("English", FontCat.EN, "fen", listOf("en_inter", "en_system"), "Hello Abc"),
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
            "dsp" to "Double-space .", "numrow" to "Number row", "suggest" to "Suggestions",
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
        if (eTab > D.EM.size) eTab = 1
        body.removeAllViews()
        val icons = listOf("🕒") + D.EM.map { it.first }
        if (eTab !in icons.indices) eTab = 1

        // Top bar: ABC button + all category tabs share the width, nothing scrolls out of sight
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
            tabs.addView(t, LinearLayout.LayoutParams(0, dp(34), 1f))
        }
        top.addView(tabs, LinearLayout.LayoutParams(0, WRAP, 1f))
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
            0 -> (p.getString("rc", "") ?: "").split(",").filter { it.isNotEmpty() }
            1 -> (listOf("🫠", "🤪", "😜", "😝", "😛") + D.EM[0].second).distinct()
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
                    layoutParams = AbsListView.LayoutParams(MATCH, dp(48))
                }
                t.text = list[position]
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
