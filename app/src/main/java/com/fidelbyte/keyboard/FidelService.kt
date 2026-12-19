package com.fidelbyte.keyboard

import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
import android.widget.HorizontalScrollView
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
    )

    // Each font: Triple(displayName, tag, familyName). "inter" is loaded from assets/fonts/Inter.ttf
        // Triple(displayName, styleTag, assetFileNameOrSystemFamily)
    val AM_FONTS: List<Triple<String, String, String>> = listOf(
        Triple("Noto Sans Ethiopic", "Modern Clean", "fonts/NotoSansEthiopic-Regular.ttf"),
        Triple("Noto Serif Ethiopic", "Classic Serif", "fonts/NotoSerifEthiopic-Regular.ttf"),
        Triple("Abyssinica SIL", "Book & Manuscript", "fonts/AbyssinicaSIL-Regular.ttf"),
        Triple("Menbere", "Bold Geometric", "fonts/Menbere-Regular.ttf"),
        Triple("System Ethiopic", "Default", "sans-serif")
    )

    val EN_FONTS: List<Triple<String, String, String>> = listOf(
        Triple("Inter", "Modern UI", "fonts/Inter-Regular.ttf"),
        Triple("Poppins", "Rounded Sans", "fonts/Poppins-Regular.ttf"),
        Triple("Merriweather", "Editorial Serif", "fonts/Merriweather-Regular.ttf"),
        Triple("JetBrains Mono", "Code Mono", "fonts/JetBrainsMono-Regular.ttf"),
        Triple("System Serif", "Classic", "serif")
    )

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
    val EIGHTH: Map<Int, Int> = mapOf(
        0x1208 to 0x120F, // ሏ
        0x1210 to 0x1217, // ሗ
        0x1218 to 0x121F, // ሟ
        0x1220 to 0x1227, // ሧ
        0x1228 to 0x122F, // ሯ
        0x1230 to 0x1237, // ሷ
        0x1238 to 0x123F, // ሿ
        0x1240 to 0x124B, // ቋ
        0x1260 to 0x1267, // ቧ
        0x1268 to 0x126F, // ቯ
        0x1270 to 0x1277, // ቷ
        0x1278 to 0x127F, // ቿ
        0x1280 to 0x128B, // ኋ
        0x1290 to 0x1297, // ኗ
        0x1298 to 0x129F, // ኛ
        0x12A0 to 0x12A7, // ኧ
        0x12A8 to 0x12B3, // ኳ
        0x12D8 to 0x12DF, // ዟ
        0x12E0 to 0x12E7, // ዧ
        0x12F0 to 0x12F7, // ዷ
        0x1300 to 0x1307, // ጇ
        0x1308 to 0x1313, // ጓ
        0x1320 to 0x1327, // ጧ
        0x1328 to 0x132F, // ጯ
        0x1330 to 0x1337, // ጷ
        0x1338 to 0x133F, // ጿ
        0x1348 to 0x134F, // ፏ
        0x1350 to 0x1357  // ፗ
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

    val AM: List<String> = listOf(
        "ሠላም", "ሰላም", "ሕዝብ", "ሀገር", "ኢትዮጵያ", "አዲስ", "አበባ", "አዳማ", "እንዴት", "ነህ", "ነሽ", "ናችሁ",
        "ደህና", "እግዚአብሔር", "ይመስገን", "አመሰግናለሁ", "እባክህ", "እባክሽ", "ይቅርታ", "መልካም", "ቀን", "ሌሊት",
        "ጠዋት", "ምሽት", "ዛሬ", "ነገ", "ትናንት", "አሁን", "ሁልጊዜ", "በጣም", "ጥሩ", "ቆንጆ", "ፍቅር", "ቤተሰብ",
        "እናት", "አባት", "ወንድም", "እህት", "ልጅ", "ጓደኛ", "ሰው", "ስራ", "ትምህርት", "ቤት", "መጽሐፍ", "ቋንቋ",
        "አማርኛ", "ግዕዝ", "ፊደል", "ታሪክ", "ባህል", "ሙዚቃ", "ቡና", "እንጀራ", "ውሃ", "ምግብ", "ገንዘብ", "ብር",
        "ስልክ", "መልእክት", "ጊዜ", "ዓመት", "ወር", "ሳምንት", "ሰዓት", "ቦታ", "መንገድ", "ከተማ", "ዓለም", "ህይወት",
        "ተስፋ", "እውነት", "ሰማይ", "ምድር", "ፀሐይ", "ጨረቃ", "ኮከብ", "ዝናብ", "ንፋስ", "ተራራ", "ወንዝ", "ሐይቅ",
        "መጣ", "ሄደ", "አለ", "ነበር", "ይሆናል", "ፈለገ", "ወደደ", "አወቀ", "ሰማ", "አየ", "ተናገረ", "ጻፈ", "አነበበ"
    )

    val EN: List<String> = listOf(
        "the", "and", "you", "that", "was", "for", "are", "with", "his", "they", "this", "have",
        "from", "one", "had", "word", "but", "not", "what", "all", "were", "when", "your", "can",
        "said", "there", "use", "each", "which", "she", "how", "their", "will", "other", "about",
        "out", "many", "then", "them", "these", "some", "her", "would", "make", "like", "him",
        "into", "time", "has", "look", "two", "more", "write", "see", "number", "way", "could",
        "people", "than", "first", "water", "been", "call", "who", "now", "find", "long", "down",
        "day", "did", "get", "come", "made", "may", "part", "hello", "thanks", "thank", "please",
        "good", "morning", "night", "today", "tomorrow", "love", "family", "friend", "work", "home",
        "phone", "message", "keyboard", "elephant", "Ethiopia", "Addis", "Adama", "FidelByte"
    )

    // ---------- emoji ----------
    private fun cp(c: Int): String = String(Character.toChars(c))
    private fun seq(vararg c: Int): String = c.joinToString("") { cp(it) }
    private fun o(c: Int): IntRange = c..c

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

            val hands = cat(
                listOf(
                    0x1F44B..0x1F450, 0x1F4AA..0x1F4AA, 0x1F595..0x1F596, 0x1F64C..0x1F64F,
                    0x1F90C..0x1F90F, 0x1F918..0x1F91F, 0x1F932..0x1F932, 0x1FAF0..0x1FAF8,
                    0x270A..0x270B
                ),
                vs = listOf(0x261D, 0x270C, 0x270D, 0x1F590)
            )

            val people = cat(
                listOf(
                    0x1F440..0x1F440, 0x1F442..0x1F44A, 0x1F464..0x1F478, 0x1F47C..0x1F47C, 0x1F481..0x1F483,
                    0x1F485..0x1F487, 0x1F57A..0x1F57A, 0x1F645..0x1F647, 0x1F6A3..0x1F6A3, 0x1F6B4..0x1F6B6,
                    0x1F6C0..0x1F6C0, 0x1F6CC..0x1F6CC, 0x1F926..0x1F926, 0x1F930..0x1F931, 0x1F933..0x1F939,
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
                seq(0x1F3F3, 0xFE0F, 0x200D, 0x1F308),
                seq(0x1F3F3, 0xFE0F, 0x200D, 0x26A7, 0xFE0F),
                seq(0x1F3F4, 0x200D, 0x2620, 0xFE0F)
            ).forEach { if (ok(it)) flags.add(it) }

        return listOf(
                "😀" to smileys, "👋" to hands, "🧑" to people, "🌿" to nature, "🍔" to food,
                "⚽" to activity, "✈️" to travel, "💡" to objects, "🔣" to symbols, "🏁" to flags.toList()
            )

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
    private val togs = ArrayList<Pair<String, TextView>>()
    private var th = D.TH[1]
    private var tf: Typeface = Typeface.DEFAULT
    private var lang = "am"
    private var layer = "abc"
    private var shift = 0
    private var auto = false
    private var rendUp = false
    private var lastBase = -1
    private var lastStr = ""
    private var lastAutoSpace = false
    private var eTab = 1
    private val learned = HashMap<String, Int>()
    private val h = Handler(Looper.getMainLooper())
    private var popup: PopupWindow? = null
    private var popItems = listOf<TextView>()
    private var hi = -1
    private var held = false
    private var showPredBar = false
    private val clipHistory = ArrayList<String>()
    private val dictAm = ArrayList<String>()
    private val dictEn = ArrayList<String>()
    private val wordFamilyMap = HashMap<String, List<String>>()

    // Inter font: put Inter.ttf in app/src/main/assets/fonts/
        private val tfCache = HashMap<String, Typeface>()

    private fun loadTf(spec: String): Typeface = tfCache.getOrPut(spec) {
        if (spec.startsWith("fonts/")) {
            try {
                Typeface.createFromAsset(assets, spec)
            } catch (_: Exception) {
                when {
                    spec.contains("Serif", true) || spec.contains("Abyssinica", true) || spec.contains("Merriweather", true) -> Typeface.SERIF
                    spec.contains("Mono", true) -> Typeface.MONOSPACE
                    else -> Typeface.SANS_SERIF
                }
            }
        } else {
            Typeface.create(spec, Typeface.NORMAL)
        }
    }

    private fun activeTf(): Typeface {
        val key = if (lang == "am") "amFont" else "enFont"
        val def = if (lang == "am") "fonts/NotoSansEthiopic-Regular.ttf" else "fonts/Inter-Regular.ttf"
        return loadTf(p.getString(key, def) ?: def)
    }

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

    private fun rr(c: Int, r: Int = 10): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(c)
        g.cornerRadius = dp(r).toFloat()
        return g
    }

    private fun b(k: String, d: Boolean = true) = p.getBoolean(k, d)
    private fun khDp() = p.getInt("kh", 50)
    private fun mode() = p.getString("mode", "sadis") ?: "sadis"
    private fun sh() = if (mode() == "sadis") 5 else 0
    private fun ch(base: Int) = (base + sh()).toChar().toString()
    private fun rb(c: Char) = 0x1200 + (((c.code - 0x1200) shr 3) shl 3)
    private fun up() = lang == "en" && layer == "abc" && (shift > 0 || auto)
    private fun before(n: Int): String = currentInputConnection?.getTextBeforeCursor(n, 0)?.toString() ?: ""
    private fun word(): String =
        Regex("""[\u1200-\u137F]+$|[A-Za-z']+$""").find(before(30))?.value ?: ""

    private fun fb(v: View) {
        if (b("vib")) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (b("sound")) (getSystemService(AUDIO_SERVICE) as AudioManager).playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD)
    }

    // ---------- lifecycle ----------
    override fun onCreateInputView(): View {
        p = getSharedPreferences("fb", MODE_PRIVATE)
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
        layer = if (info != null && (info.inputType and InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_NUMBER) "num" else "abc"
        shift = 0
        lastBase = -1
        lastAutoSpace = false
        if (::body.isInitialized) {
            afterEdit()
            render()
        }
    }

    override fun onUpdateSelection(a: Int, b2: Int, c: Int, d: Int, e: Int, f: Int) {
        super.onUpdateSelection(a, b2, c, d, e, f)
        if (::body.isInitialized) afterEdit()
    }
    
    private fun loadDictionariesAsync() {
        if (dictAm.isNotEmpty() || dictEn.isNotEmpty()) return
        Thread {
            val loadedEn = ArrayList<String>()
            val loadedAm = ArrayList<String>()
            loadDictionarySmart("dict/en_US.aff", "dict/en_US.dic", loadedEn)
            loadDictionarySmart("dict/am_ET.aff", "dict/am_ET.dic", loadedAm)
            h.post {
                dictEn.clear()
                dictEn.addAll(loadedEn)
                dictAm.clear()
                dictAm.addAll(loadedAm)
                if (::strip.isInitialized) refreshStrip()
            }
        }.start()
    }

    private fun loadDictionarySmart(affPath: String, dicPath: String, targetList: MutableList<String>) {
        val suffixes = HashMap<Char, MutableList<Pair<String, String>>>()
        val prefixes = HashMap<Char, MutableList<Pair<String, String>>>()
        val seen = HashSet<String>()

        runCatching {
            assets.open(affPath).bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { raw ->
                    val parts = raw.trim().split(Regex("\\s+"))
                    if (parts.size >= 5 && (parts[0] == "SFX" || parts[0] == "PFX")) {
                        val flag = parts[1].firstOrNull() ?: return@forEach
                        val strip = if (parts[2] == "0") "" else parts[2]
                        val add = if (parts[3] == "0") "" else parts[3].substringBefore("/")
                        val map = if (parts[0] == "SFX") suffixes else prefixes
                        map.getOrPut(flag) { mutableListOf() }.add(strip to add)
                    }
                }
            }
        }

        runCatching {
            assets.open(dicPath).bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEachIndexed { index, raw ->
                    val line = raw.trim()
                    if (line.isEmpty() || line.startsWith("#") || (index == 0 && line.all { it.isDigit() })) {
                        return@forEachIndexed
                    }
                    val token = line.split(Regex("\\s+")).first()
                    val slashIdx = token.indexOf('/')
                    val baseWord = if (slashIdx == -1) token else token.substring(0, slashIdx)
                    val flags = if (slashIdx == -1) "" else token.substring(slashIdx + 1)
                    if (baseWord.isBlank()) return@forEachIndexed

                    val family = LinkedHashSet<String>()
                    family.add(baseWord)

                    for (flag in flags) {
                        suffixes[flag]?.forEach { (strip, add) ->
                            if (baseWord.endsWith(strip)) family.add(baseWord.removeSuffix(strip) + add)
                        }
                        prefixes[flag]?.forEach { (strip, add) ->
                            if (baseWord.startsWith(strip)) family.add(add + baseWord.removePrefix(strip))
                        }
                    }

                    val familyList = family.toList()
                    if (familyList.size > 1) {
                        wordFamilyMap[baseWord.lowercase()] = familyList
                    }
                    for (item in familyList) {
                        if (seen.add(item)) targetList.add(item)
                    }
                }
            }
        }
    }

    private fun build(): View {
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val tn = p.getString("theme", null) ?: if (night) "Aqua Night" else "Sky Cloud"
        th = D.TH.firstOrNull { it[0] == tn } ?: D.TH[1]
        tf = fontFor(p.getString("font", "inter") ?: "inter")

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(col(1))
        root.fitsSystemWindows = true
        root.setPadding(dp(6), dp(6), dp(6), dp(52))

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
    private enum class VectorIcon { EMOJI, CHEVRON_RIGHT, CHEVRON_LEFT, PALETTE, CLIPBOARD, SETTINGS }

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
                    VectorIcon.EMOJI -> {
                        c.drawCircle(cx, cy, r, stroke)
                        c.drawCircle(cx - dp(3), cy - dp(2), dp(1).toFloat(), fill)
                        c.drawCircle(cx + dp(3), cy - dp(2), dp(1).toFloat(), fill)
                        val arc = android.graphics.RectF(cx - dp(4), cy - dp(3), cx + dp(4), cy + dp(4))
                        c.drawArc(arc, 20f, 140f, false, stroke)
                    }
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
                    VectorIcon.PALETTE -> {
                        c.drawCircle(cx, cy, r, stroke)
                        c.drawCircle(cx - dp(3), cy - dp(2), dp(1).toFloat(), fill)
                        c.drawCircle(cx + dp(2), cy - dp(3), dp(1).toFloat(), fill)
                        c.drawCircle(cx + dp(3), cy + dp(1), dp(1).toFloat(), fill)
                    }
                    VectorIcon.CLIPBOARD -> {
                        val b = dp(3).toFloat()
                        val g = dp(2).toFloat()
                        c.drawRoundRect(cx - g - b, cy - g - b, cx - g, cy - g, 2f, 2f, stroke)
                        c.drawRoundRect(cx + g, cy - g - b, cx + g + b, cy - g, 2f, 2f, stroke)
                        c.drawRoundRect(cx - g - b, cy + g, cx - g, cy + g + b, 2f, 2f, stroke)
                        c.drawRoundRect(cx + g, cy + g, cx + g + b, cy + g + b, 2f, 2f, stroke)
                    }
                    VectorIcon.SETTINGS -> {
                        c.drawCircle(cx, cy, 6f, stroke)
                        for (i in 0 until 8) {
                            val a = Math.toRadians(i * 45.0)
                            c.drawLine(
                                (cx + Math.cos(a) * dp(5)).toFloat(),
                                (cy + Math.sin(a) * dp(5)).toFloat(),
                                (cx + Math.cos(a) * dp(8)).toFloat(),
                                (cy + Math.sin(a) * dp(8)).toFloat(),
                                stroke
                            )
                        }
                    }
                }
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
                color = col(4)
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
        v.background = rr(mix(col(2), col(4), 0.16f), 17)
        val lp = LinearLayout.LayoutParams(dp(38), dp(34))
        lp.setMargins(dp(3), 0, dp(2), 0)
        v.layoutParams = lp
        v.setOnClickListener { fb(it); onClick(it) }
        return v
    }

    private fun styleTogs() {
        togs.forEach { (m, t) ->
            val on = m == mode()
            t.setTextColor(if (on) col(3) else mix(col(3), col(1), 0.45f))
            t.background = if (on) rr(mix(col(2), col(4), 0.22f), 11) else null
        }
    }

    private fun renderToolbarIntoStrip() {
        strip.removeAllViews()

        strip.addView(vectorIconBtn(VectorIcon.EMOJI) { emojiPanel() })

        val fontBtn = TextView(this).apply {
            text = "ፎ"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(col(3))
            background = rr(col(2), 17)
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                setMargins(dp(2), 0, dp(3), 0)
            }
            setOnClickListener { fb(it); fontsPanel() }
        }
        strip.addView(fontBtn)

        togBox = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = rr(mix(col(1), col(2), 0.55f), 13).apply {
                setStroke(dp(1), mix(col(2), col(3), 0.14f))
            }
            setPadding(dp(2), dp(2), dp(2), dp(2))
            layoutParams = LinearLayout.LayoutParams(WRAP, dp(26)).apply {
                setMargins(dp(2), 0, dp(2), 0)
            }
            visibility = if (lang == "am") View.VISIBLE else View.GONE
        }
        togs.clear()
        for ((lab, m) in listOf("ሀለመ" to "base", "ሳድስ" to "sadis")) {
            val t = TextView(this).apply {
                text = lab
                textSize = 11f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(7), 0, dp(7), 0)
                layoutParams = LinearLayout.LayoutParams(WRAP, MATCH)
                setOnClickListener {
                    fb(it)
                    p.edit().putString("mode", m).apply()
                    styleTogs()
                    render()
                }
            }
            togs.add(m to t)
            togBox.addView(t)
        }
        styleTogs()
        strip.addView(togBox)

        strip.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))

        strip.addView(
            vectorIconBtn(VectorIcon.CHEVRON_RIGHT, mix(col(1), col(4), 0.25f), col(4)) {
                showPredBar = true
                refreshStrip()
            }
        )
        strip.addView(vectorIconBtn(VectorIcon.PALETTE) { themesPanel() })
        strip.addView(vectorIconBtn(VectorIcon.CLIPBOARD) { clipboardPanel() })
        strip.addView(vectorIconBtn(VectorIcon.SETTINGS) { settingsPanel() })
    }

    // ---------- text operations ----------
    private fun commit(s: String) {
        lastAutoSpace = false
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

    // Full stop: removes a stray space before it, then adds the dot plus a space
    private fun dot(s: String) {
        val t = before(2)
        if (t.length == 2 && t[1] == ' ' && !t[0].isWhitespace()) {
            currentInputConnection?.deleteSurroundingText(1, 0)
        }
        commit("$s ")
        lastAutoSpace = true
    }

    private fun del() {
        lastAutoSpace = false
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
            commit(if (lang == "am") "። " else ". ")
        } else commit(" ")
    }

    private fun enter() {
        val ei = currentInputEditorInfo
        val a = (ei?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        if (ei != null && (ei.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0 &&
            a != EditorInfo.IME_ACTION_NONE && a != EditorInfo.IME_ACTION_UNSPECIFIED
        ) currentInputConnection?.performEditorAction(a) else commit("\n")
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
        auto = lang == "en" && b("caps") && !noCap() && (sentenceStart() || sys)
        if (up() != rendUp) render()
        refreshStrip()
    }

    // ---------- prediction ----------
    private fun learn(w: String) {
        if (w.length < 2) return
        learned[w] = (learned[w] ?: 0) + 1
        if (learned.size > 1500) learned.remove(learned.keys.first())
        p.edit().putString("learn", learned.entries.joinToString("\n") { it.key + "\t" + it.value }).apply()
    }

    private fun isE(c: Char) = c.code in 0x1200..0x137F

    private fun preds(limit: Int = 3): List<String> {
        val w = word()
        if (w.isEmpty()) {
            val base = if (lang == "am") listOf("ሰላም", "እንዴት", "አመሰግናለሁ", "እሺ", "በጣም", "ጥሩ", "ዛሬ", "ነገ", "እባክህ")
            else listOf("I", "the", "Thank", "Hello", "Please", "Good", "Today", "Thanks", "Yes")
            return base.take(limit)
        }
        val e = isE(w[0])
        val extraDict = if (e) dictAm else dictEn
        val fallbackDict = if (e) D.AM else D.EN
        val familyMatches = wordFamilyMap[w.lowercase()] ?: emptyList()

        val pool = (
            learned.entries.sortedByDescending { it.value }.map { it.key }.filter { isE(it[0]) == e } +
            familyMatches +
            fallbackDict +
            extraDict
        )

        val out = ArrayList<String>()
        for (c in pool) {
            if (out.size >= limit) break
            if (c == w || out.contains(c)) continue
            val ok = if (e) c.length >= w.length && w.indices.all { ((c[it].code - 0x1200) shr 3) == ((w[it].code - 0x1200) shr 3) }
            else c.startsWith(w, true)
            if (ok) out.add(c)
        }
        return if (!e && w[0].isUpperCase()) out.map { it.replaceFirstChar { x -> x.uppercase() } } else out
    }

    private fun chip(t: String, on: Boolean, f: () -> Unit) {
        val v = TextView(this)
        v.text = t
        v.textSize = 19f
        v.typeface = tf
        v.setTextColor(if (on) onAcc() else col(3))
        v.background = rr(if (on) col(4) else col(2), 12)
        v.setPadding(dp(14), dp(6), dp(14), dp(6))
        val lp = LinearLayout.LayoutParams(WRAP, WRAP)
        lp.setMargins(dp(3), dp(3), dp(3), dp(3))
        v.layoutParams = lp
        v.setOnClickListener { fb(it); f() }
        strip.addView(v)
    }

    private fun sep() {
        val v = View(this)
        v.setBackgroundColor(mix(col(1), col(3), 0.3f))
        val lp = LinearLayout.LayoutParams(dp(1), dp(26))
        lp.setMargins(dp(4), 0, dp(4), 0)
        strip.addView(v, lp)
    }

    private fun refreshStrip() {
        if (!::strip.isInitialized) return

        if (lastBase >= 0 && before(lastStr.length) != lastStr) {
            lastBase = -1
        }

        val activeWord = word()
        val hasVowelStrip = lastBase >= 0 && lang == "am"
        val isTyping = activeWord.isNotEmpty() || hasVowelStrip

        if (!isTyping && !showPredBar) {
            renderToolbarIntoStrip()
            return
        }

        strip.removeAllViews()

        strip.addView(
            vectorIconBtn(VectorIcon.CHEVRON_LEFT, col(2), col(3)) {
                showPredBar = false
                lastBase = -1
                renderToolbarIntoStrip()
            }
        )

        if (hasVowelStrip) {
            val scroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
            val inner = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }

        fun addChip(label: String, active: Boolean, onClick: () -> Unit) {
                val tv = TextView(this).apply {
                    text = label
                    textSize = 14.5f
                    typeface = tf
                    setTextColor(if (active) onAcc() else col(3))
                    background = rr(if (active) col(4) else col(2), 8)
                    setPadding(dp(7), dp(3), dp(7), dp(3))
                    layoutParams = LinearLayout.LayoutParams(WRAP, WRAP).apply { setMargins(dp(1), dp(2), dp(1), dp(2)) }
                    setOnClickListener { fb(it); onClick() }
                }
                inner.addView(tv)
            }

            val ord = lastStr[0].code - lastBase
            val group = D.G.firstOrNull { lastBase in it } ?: emptyList()

            group.filter { D.valid(it + ord) }.forEach { fam ->
                addChip((fam + ord).toChar().toString(), fam == lastBase) { replaceLast(fam, ord) }
            }
            if (group.isNotEmpty()) {
                inner.addView(View(this).apply { setBackgroundColor(mix(col(1), col(3), 0.3f)) },
                    LinearLayout.LayoutParams(dp(1), dp(22)).apply { setMargins(dp(4), 0, dp(4), 0) })
            }

            for (o in 0..6) {
                if (D.valid(lastBase + o)) {
                    addChip((lastBase + o).toChar().toString(), o == ord) { replaceLast(lastBase, o) }
                }
            }
            D.EIGHTH[lastBase]?.let { cp8 ->
                val ch8 = cp8.toChar().toString()
                addChip(ch8, lastStr == ch8) {
                    currentInputConnection?.deleteSurroundingText(lastStr.length, 0)
                    currentInputConnection?.commitText(ch8, 1)
                    lastStr = ch8
                    refreshStrip()
                }
            }

            scroll.addView(inner)
            strip.addView(scroll, LinearLayout.LayoutParams(0, MATCH, 1f))
            // no "more" button here: it belongs to the predictions row only
        } else {
            val predRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val topThree = preds(3)
            for (i in 0 until 3) {
                val w = topThree.getOrNull(i)
                val slot = TextView(this).apply {
                    text = w ?: ""
                    textSize = 16f
                    typeface = tf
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
            strip.addView(predRow, LinearLayout.LayoutParams(0, MATCH, 1f))
            strip.addView(moreDotsBtn { anchor -> showMorePredictionsPopup(anchor) })
        }
    }

    private fun showMorePredictionsPopup(anchor: View) {
        popup?.dismiss()
        val extra = preds(12).drop(3)
        val candidates = if (extra.isNotEmpty()) extra else preds(9)
        if (candidates.isEmpty()) return

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rr(col(2), 12).apply { setStroke(dp(1), col(4)) }
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }

        candidates.chunked(3).forEach { rowWords ->
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            rowWords.forEach { w ->
                val chip = TextView(this).apply {
                    text = w
                    textSize = 15.5f
                    typeface = tf
                    setTextColor(col(3))
                    gravity = Gravity.CENTER
                    background = rr(mix(col(2), col(1), 0.35f), 8)
                    setPadding(dp(12), dp(8), dp(12), dp(8))
                    layoutParams = LinearLayout.LayoutParams(WRAP, WRAP).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
                    setOnClickListener {
                        fb(it)
                        popup?.dismiss()
                        popup = null
                        showPredBar = false
                        applyPred(w)
                    }
                }
                r.addView(chip)
            }
            box.addView(r)
        }

        box.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val loc = IntArray(2)
        anchor.getLocationOnScreen(loc)
        val sw = resources.displayMetrics.widthPixels
        val x = (sw - box.measuredWidth - dp(6)).coerceAtLeast(dp(6))
        val y = loc[1] + anchor.height + dp(4)
        val pw = PopupWindow(box, WRAP, WRAP, true).apply {
            isOutsideTouchable = true
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        }
        pw.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y)
        popup = pw
    }

    private fun replaceLast(nb: Int, o: Int) {
        val s = (nb + o).toChar().toString()
        currentInputConnection?.deleteSurroundingText(lastStr.length, 0)
        currentInputConnection?.commitText(s, 1)
        lastStr = s
        lastBase = nb
        refreshStrip()
    }

    private fun applyPred(w: String) {
        lastAutoSpace = false
        val cw = word()
        currentInputConnection?.deleteSurroundingText(cw.length, 0)
        currentInputConnection?.commitText("$w ", 1)
        learn(w)
        lastBase = -1
        afterEdit()
    }

    // ---------- layouts ----------
    private fun rel(base: Int): List<Int> {
        val g = D.G.firstOrNull { base in it }?.filter { it != base } ?: emptyList()
        return g + (D.X[base.toChar()] ?: emptyList())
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
        return listOf(
            K(if (abc) "?123" else if (am) "ሀለሐ" else "ABC", 1.3f, 1, tall = false, tap = { layer = if (abc) "num" else "abc"; render() }),
            K(pc, 1f, 1, D.symAlts[pc] ?: emptyList(), tall = false, tap = { commit(pc) }),
            K("AB/ሀሁ", 1.2f, 1, tall = false, tap = { lang = if (am) "en" else "am"; layer = "abc"; shift = 0; lastBase = -1; afterEdit(); render(); refreshStrip() }),
            K(if (am) "አማርኛ" else "English", 3.8f, 0, tall = false, tap = { space() }),
            K(dt, 1f, 1, D.symAlts[dt] ?: emptyList(), tall = false,
                pick = { s -> if (s == "." || s == "።" || s == "!" || s == "?") dot(s) else commit(s) },
                tap = { dot(dt) }),
            K("↵", 1.35f, 1, tall = false, tap = { enter() })
        )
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
                D.ROWS[2].map { ek(it) } + bs()
            )
            else -> listOf(
                "qwertyuiop".mapIndexed { i, c -> ck(c.toString(), "${(i + 1) % 10}" + (D.EA[c] ?: "")) },
                "asdfghjkl".map { ck(it.toString(), D.EA[it] ?: "") },
                listOf(K(when (shift) { 2 -> "ABC̲"; 1 -> "ABC"; else -> "abc" }, 1.45f, if (up()) 2 else 1, tap = { shift = (shift + 1) % 3; render() })) +
                    "zxcvbnm".map { ck(it.toString(), D.EA[it] ?: "") } + bs()
            )
        }
        (rows + listOf(bottom())).forEach { body.addView(rowView(it)) }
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
        t.typeface = tf

        val isShift = k.label in listOf("abc", "ABC", "ABC̲")
        val isUtility = k.style == 1 || isShift || k.label == "⌫"
        t.textSize = when {
            isShift -> 14f
            k.style == 1 -> 14.5f
            k.label == "English" || k.label == "አማርኛ" -> 14.5f
            else -> 23f
        }
        t.setTypeface(tf, Typeface.BOLD)
        t.setTextColor(if (k.style == 2) onAcc() else col(3))

        // Backspace and Enter share the exact same look as the other function keys
        val keyBg = rr(
            when {
                k.style == 2 -> col(4)
                k.style == 1 -> mix(col(2), col(1), 0.22f)
                else -> mix(col(2), Color.WHITE, 0.08f)
            },
            11
        ).apply {
            setStroke(dp(1), mix(col(3), col(2), 0.78f))
        }

        val lp = LinearLayout.LayoutParams(0, dp(khDp()), k.w)
        lp.setMargins(dp(2), dp(3), dp(2), dp(3))

        // Top-right corner homophone / symbol hint
        val topHintText: String? = when {
            lang == "am" && layer == "abc" && k.style == 0 && k.label.isNotEmpty() -> {
                val sadis = mode() == "sadis"
                when (rb(k.label[0])) {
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
                        strokeWidth = dp(2).toFloat() * 0.85f
                        strokeCap = android.graphics.Paint.Cap.ROUND
                        strokeJoin = android.graphics.Paint.Join.ROUND
                    }

                    override fun onDraw(c: android.graphics.Canvas) {
                        super.onDraw(c)
                        val cx = width / 2f
                        val cy = height / 2f
                        if (isEnter) {
                            val path = android.graphics.Path().apply {
                                moveTo(cx + dp(7), cy - dp(5))
                                lineTo(cx + dp(7), cy + dp(2))
                                lineTo(cx - dp(6), cy + dp(2))
                                moveTo(cx - dp(2), cy - dp(2))
                                lineTo(cx - dp(6), cy + dp(2))
                                lineTo(cx - dp(2), cy + dp(6))
                            }
                            c.drawPath(path, pStroke)
                        } else {
                            val shield = android.graphics.Path().apply {
                                moveTo(cx - dp(10), cy)
                                lineTo(cx - dp(4), cy - dp(6))
                                lineTo(cx + dp(9), cy - dp(6))
                                lineTo(cx + dp(9), cy + dp(6))
                                lineTo(cx - dp(4), cy + dp(6))
                                close()
                            }
                            c.drawPath(shield, pStroke)
                            c.drawLine(cx - dp(1), cy - dp(2), cx + dp(4), cy + dp(2), pStroke)
                            c.drawLine(cx + dp(4), cy - dp(2), cx - dp(1), cy + dp(2), pStroke)
                        }
                    }
                }.apply { background = keyBg }
            }

            // Stacked AB / ሀሁ language switcher
            k.label == "AB/ሀሁ" -> {
                LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = keyBg
                    setPadding(dp(4), dp(3), dp(4), dp(3))
                    addView(TextView(this@FidelService).apply {
                        text = "AB"
                        textSize = 10.5f
                        setTypeface(tf, Typeface.BOLD)
                        setTextColor(if (lang == "en") col(3) else mix(col(3), col(2), 0.35f))
                        gravity = Gravity.CENTER
                        includeFontPadding = false
                    })
                    addView(View(this@FidelService).apply {
                        setBackgroundColor(mix(col(3), col(2), 0.55f))
                        layoutParams = LinearLayout.LayoutParams(dp(18), dp(1)).apply {
                            setMargins(0, dp(2), 0, dp(2))
                        }
                    })
                    addView(TextView(this@FidelService).apply {
                        text = "ሀሁ"
                        textSize = 10.5f
                        setTypeface(tf, Typeface.BOLD)
                        setTextColor(if (lang == "am") col(3) else mix(col(3), col(2), 0.35f))
                        gravity = Gravity.CENTER
                        includeFontPadding = false
                    })
                }
            }

            // Top-right corner hint
            topHintText != null -> {
                FrameLayout(this).apply {
                    background = keyBg
                    addView(TextView(this@FidelService).apply {
                        text = topHintText
                        textSize = 9f
                        typeface = tf
                        setTextColor(mix(col(3), col(2), 0.42f))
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
                    ).apply { topMargin = dp(4) }
                    addView(t)
                }
            }

            else -> {
                t.background = keyBg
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

    // Compact pop-up that grows up out of the key with a quick fade-and-slide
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
                t.typeface = tf
                t.setTextColor(col(3))
                t.layoutParams = LinearLayout.LayoutParams(dp(28), dp(32)).apply {
                    setMargins(dp(1), dp(1), dp(1), dp(1))
                }
                items.add(t)
                r.addView(t)
            }
            box.addView(r)
        }

        box.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val loc = IntArray(2)
        v.getLocationOnScreen(loc)
        val sw = resources.displayMetrics.widthPixels
        val xOff = (v.width - box.measuredWidth) / 2
        val clampedX = (loc[0] + xOff).coerceIn(dp(4), maxOf(dp(4), sw - box.measuredWidth - dp(4))) - loc[0]
        val yOff = -(v.height + box.measuredHeight + dp(4))

        box.pivotX = box.measuredWidth / 2f
        box.pivotY = box.measuredHeight.toFloat()
        box.alpha = 0f
        box.scaleX = 0.7f
        box.scaleY = 0.5f

        val pw = PopupWindow(box, WRAP, WRAP)
        pw.isTouchable = false
        pw.showAsDropDown(v, clampedX, yOff)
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
            t.background = if (inside) rr(col(4), 8) else null
            t.setTextColor(if (inside) onAcc() else col(3))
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

     private fun fontsPanel() {
        val columns = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }

        fun buildColumn(
            header: String,
            prefKey: String,
            defaultSpec: String,
            sample: String,
            items: List<Triple<String, String, String>>
        ): LinearLayout {
            val colBox = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(3), 0, dp(3), 0)
            }
            val titleTv = TextView(this).apply {
                text = header
                textSize = 13f
                setTextColor(col(4))
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(6), dp(2), dp(6), dp(6))
            }
            colBox.addView(titleTv)

            val cur = p.getString(prefKey, defaultSpec)
            items.forEach { (name, tag, spec) ->
                val v = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                val a = TextView(this).apply {
                    text = name
                    textSize = 13f
                    setTextColor(col(3))
                    typeface = Typeface.DEFAULT_BOLD
                    maxLines = 1
                }
                val sub = TextView(this).apply {
                    text = tag
                    textSize = 10.5f
                    setTextColor(mix(col(3), col(1), 0.35f))
                }
                val s = TextView(this).apply {
                    text = sample
                    textSize = 16f
                    setTextColor(col(3))
                    typeface = loadTf(spec)
                    setPadding(0, dp(3), 0, 0)
                }
                v.addView(a)
                v.addView(sub)
                v.addView(s)

                colBox.addView(card(cur == spec, v) {
                    p.edit().putString(prefKey, spec).apply()
                    tf = activeTf()
                    render()
                    fontsPanel()
                })
            }
            return colBox
        }

        columns.addView(
            buildColumn("አማርኛ (Amharic)", "amFont", "fonts/NotoSansEthiopic-Regular.ttf", "ሰላም • ሀ ሁ ሂ ሃ", D.AM_FONTS),
            LinearLayout.LayoutParams(0, WRAP, 1f)
        )
        columns.addView(
            buildColumn("English", "enFont", "fonts/Inter-Regular.ttf", "Hello • Aa Bb Gg", D.EN_FONTS),
            LinearLayout.LayoutParams(0, WRAP, 1f)
        )

        panel("FONTS (አማርኛ / ENGLISH)", columns)
    }

    private fun themesPanel() {
        val box = vbox()
        D.TH.toList().chunked(2).forEach { pair ->
            val r = LinearLayout(this)
            pair.forEach { t ->
                val v = TextView(this)
                val sp = SpannableString(t[0] + "  ●")
                sp.setSpan(ForegroundColorSpan(Color.parseColor(t[4])), sp.length - 1, sp.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                v.text = sp
                v.textSize = 15f
                v.setTextColor(Color.parseColor(t[3]))
                v.typeface = Typeface.DEFAULT_BOLD
                val bg = rr(Color.parseColor(t[1]), 14)
                bg.setStroke(dp(2), if (t[0] == th[0]) col(4) else Color.parseColor(t[2]))
                v.background = bg
                v.gravity = Gravity.CENTER_VERTICAL
                v.setPadding(dp(14), 0, dp(14), 0)
                val lp = LinearLayout.LayoutParams(0, dp(64), 1f)
                lp.setMargins(dp(4), dp(4), dp(4), dp(4))
                v.layoutParams = lp
                v.setOnClickListener { fb(it); p.edit().putString("theme", t[0]).apply(); setInputView(build()); themesPanel() }
                r.addView(v)
            }
            box.addView(r)
        }
        panel("${D.TH.size} CHROMATIC THEMES", box)
    }

    private fun settingsPanel() {
        val box = vbox()
        listOf(
            Triple("vib", "Vibration", "Tactile pulse"),
            Triple("sound", "Key Sound", "Acoustic click"),
            Triple("caps", "Auto-Caps", "Start of sentence"),
            Triple("dsp", "Double-Space .", "Inserts ። or .")
        ).forEach { (key, title, sub) ->
            val row = LinearLayout(this)
            row.gravity = Gravity.CENTER_VERTICAL
            val tx = TextView(this)
            tx.text = "$title\n$sub"
            tx.textSize = 15f
            tx.setTextColor(col(3))
            row.addView(tx, LinearLayout.LayoutParams(0, WRAP, 1f))
            val on = b(key)
            val sw = TextView(this)
            sw.text = if (on) "ON" else "OFF"
            sw.textSize = 14f
            sw.typeface = Typeface.DEFAULT_BOLD
            sw.setTextColor(if (on) onAcc() else col(3))
            sw.background = rr(if (on) col(4) else mix(col(2), col(3), 0.2f), 16)
            sw.setPadding(dp(16), dp(6), dp(16), dp(6))
            row.addView(sw)
            box.addView(card(false, row) { p.edit().putBoolean(key, !on).apply(); settingsPanel() })
        }
        val hr = LinearLayout(this)
        hr.gravity = Gravity.CENTER_VERTICAL
        val ht = TextView(this)
        ht.text = "Key height: ${khDp()} dp"
        ht.textSize = 15f
        ht.setTextColor(col(3))
        hr.addView(ht, LinearLayout.LayoutParams(0, WRAP, 1f))
        for ((lab, dlt) in listOf("−" to -2, "+" to 2)) {
            val bt = TextView(this)
            bt.text = lab
            bt.textSize = 22f
            bt.gravity = Gravity.CENTER
            bt.setTextColor(col(3))
            bt.background = rr(mix(col(2), col(4), 0.3f), 12)
            bt.setOnClickListener { fb(it); p.edit().putInt("kh", (khDp() + dlt).coerceIn(42, 64)).apply(); setInputView(build()); settingsPanel() }
            val lp = LinearLayout.LayoutParams(dp(48), dp(40))
            lp.setMargins(dp(4), 0, dp(4), 0)
            hr.addView(bt, lp)
        }
        box.addView(card(false, hr) {})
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
    private fun emojiPanel() {
        body.removeAllViews()
        val icons = listOf("🕒") + D.EM.map { it.first }
        if (eTab !in icons.indices) eTab = 1

        // Top bar: ABC button + all category tabs share the width, nothing scrolls out of sight
        val top = LinearLayout(this)
        top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(dp(2), dp(2), dp(2), dp(2))

        val back = TextView(this)
        back.text = "ABC"
        back.textSize = 13f
        back.typeface = Typeface.create(tf, Typeface.BOLD)
        back.gravity = Gravity.CENTER
        back.setTextColor(onAcc())
        back.background = rr(col(4), 10)
        back.setOnClickListener { fb(it); render() }
        val blp = LinearLayout.LayoutParams(dp(46), dp(34))
        blp.setMargins(0, 0, dp(4), 0)
        top.addView(back, blp)

        val tabs = LinearLayout(this)
        tabs.gravity = Gravity.CENTER_VERTICAL
        icons.forEachIndexed { i, ic ->
            val t = TextView(this)
            t.text = ic
            t.textSize = 17f
            t.gravity = Gravity.CENTER
            t.includeFontPadding = false
            t.background = rr(if (i == eTab) mix(col(2), col(4), 0.45f) else Color.TRANSPARENT, 10)
            t.setOnClickListener { fb(it); eTab = i; emojiPanel() }
            val lp = LinearLayout.LayoutParams(0, dp(34), 1f)
            lp.setMargins(dp(1), 0, dp(1), 0)
            tabs.addView(t, lp)
        }
        top.addView(tabs, LinearLayout.LayoutParams(0, WRAP, 1f))
        body.addView(top)

        val list: List<String> = when (eTab) {
            0 -> (p.getString("rc", "") ?: "").split(",").filter { it.isNotEmpty() }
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
        gv.numColumns = 8
        gv.stretchMode = GridView.STRETCH_COLUMN_WIDTH
        gv.verticalSpacing = 0
        gv.horizontalSpacing = 0
        gv.isVerticalScrollBarEnabled = false
        gv.adapter = object : BaseAdapter() {
            override fun getCount() = list.size
            override fun getItem(position: Int): Any = list[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val t = (convertView as? TextView) ?: TextView(this@FidelService).apply {
                    gravity = Gravity.CENTER
                    textSize = 24f
                    includeFontPadding = false
                    layoutParams = AbsListView.LayoutParams(MATCH, dp(44))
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
