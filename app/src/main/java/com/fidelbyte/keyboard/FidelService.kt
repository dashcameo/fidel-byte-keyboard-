package com.fidelbyte.keyboard

import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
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
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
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

    // Each font: Triple(displayName, tag, familyName)
    val FONTS: List<Triple<String, String, String>> = listOf(
        Triple("System Sans", "Clean UI", "sans-serif"),
        Triple("Serif Classic", "Book Style", "serif"),
        Triple("Monospace", "Fixed Width", "monospace")
    )

    val ROWS: List<List<Char>> = listOf(
        listOf('ሀ', 'ለ', 'መ', 'ረ', 'ሰ', 'ሸ', 'ቀ', 'በ', 'ተ', 'ቸ'),
        listOf('ነ', 'ኘ', 'አ', 'ከ', 'ወ', 'ዘ', 'የ', 'ደ', 'ጀ'),
        listOf('ገ', 'ጠ', 'ጰ', 'ጸ', 'ፈ', 'ፐ')
    )

    val G: List<List<Int>> = listOf(
        listOf(0x1200, 0x1210, 0x1280), // ሀ, ሐ, ኀ
        listOf(0x1230, 0x1238),         // ሰ, ሠ
        listOf(0x1260, 0x1268),         // በ, ቨ
        listOf(0x12A0, 0x12D0),         // አ, ዐ
        listOf(0x12A8, 0x12B8),         // ከ, ኸ
        listOf(0x12D8, 0x12E0),         // ዘ, ዠ
        listOf(0x1320, 0x1328),         // ጠ, ጨ
        listOf(0x1330, 0x1338)          // ጸ, ፀ
    )

    val X: Map<Char, List<Int>> = mapOf(
        'ሀ' to listOf(0x1208), // ሑ/ሁ series helper
        'ለ' to listOf(0x1218), // ሏ/ሉ series helper
        'መ' to listOf(0x1220),
        'ቀ' to listOf(0x1240),
        'ተ' to listOf(0x1270),
        'ቸ' to listOf(0x1278),
        'ነ' to listOf(0x1290),
        'ኘ' to listOf(0x1298),
        'ወ' to listOf(0x12C8),
        'የ' to listOf(0x12E8),
        'ደ' to listOf(0x12F0),
        'ጀ' to listOf(0x1300),
        'ገ' to listOf(0x1308),
        'ጰ' to listOf(0x1340),
        'ፈ' to listOf(0x1348),
        'ፐ' to listOf(0x1350)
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

    val FLAGS: List<String> by lazy {
        val codes = listOf(
            "ET", "ER", "DJ", "SO", "KE", "SD", "SS", "UG", "TZ", "RW", "BI", "EG", "LY", "TN", "DZ", "MA",
            "NG", "GH", "ZA", "SN", "CI", "CM", "CD", "CG", "AO", "ZM", "ZW", "MZ", "MW", "BW", "NA", "MG",
            "MU", "SC", "ML", "BF", "NE", "TD", "MR", "GM", "GN", "SL", "LR", "TG", "BJ", "GA", "GQ", "CF",
            "LS", "SZ", "CV", "ST", "KM", "US", "CA", "MX", "BR", "AR", "CO", "CL", "PE", "VE", "EC", "BO",
            "PY", "UY", "GY", "SR", "CR", "PA", "GT", "HN", "SV", "NI", "BZ", "CU", "JM", "HT", "DO", "BS",
            "BB", "TT", "GB", "IE", "FR", "DE", "IT", "ES", "PT", "NL", "BE", "LU", "CH", "AT", "SE", "NO",
            "DK", "FI", "IS", "PL", "CZ", "SK", "HU", "RO", "BG", "GR", "HR", "SI", "RS", "BA", "ME", "MK",
            "AL", "UA", "BY", "MD", "LT", "LV", "EE", "RU", "TR", "CY", "MT", "SA", "AE", "QA", "KW", "BH",
            "OM", "YE", "JO", "LB", "SY", "IQ", "IR", "IL", "PS", "GE", "AM", "AZ", "KZ", "UZ", "TM", "KG",
            "TJ", "AF", "PK", "IN", "BD", "LK", "NP", "BT", "MV", "CN", "JP", "KR", "KP", "MN", "TW", "HK",
            "MO", "TH", "VN", "LA", "KH", "MM", "MY", "SG", "ID", "PH", "BN", "TL", "AU", "NZ", "FJ", "PG",
            "SB", "VU", "WS", "TO", "KI", "FM", "MH", "PW", "NR", "TV", "AD", "MC", "SM", "VA", "LI", "AG",
            "DM", "GD", "KN", "LC", "VC", "PR", "GL", "FO", "AQ", "EU", "UN"
        )
        codes.map { cc ->
            val first = Character.codePointAt(cc, 0) - 0x41 + 0x1F1E6
            val second = Character.codePointAt(cc, 1) - 0x41 + 0x1F1E6
            String(Character.toChars(first)) + String(Character.toChars(second))
        }
    }

    val EM: List<Pair<String, List<IntArray>>> by lazy {
        listOf(
            "😀" to listOf(
                intArrayOf(0x1F600, 0x1F603, 0x1F604, 0x1F601, 0x1F606, 0x1F605, 0x1F923, 0x1F602),
                intArrayOf(0x1F642, 0x1F643, 0x1FAE0, 0x1F609, 0x1F60A, 0x1F607, 0x1F970, 0x1F60D),
                intArrayOf(0x1F929, 0x1F618, 0x1F617, 0x263A, 0x1F61A, 0x1F619, 0x1F972, 0x1F60B),
                intArrayOf(0x1F61B, 0x1F61C, 0x1F92A, 0x1F61D, 0x1F911, 0x1F917, 0x1F92D, 0x1FAE2),
                intArrayOf(0x1FAE3, 0x1F92B, 0x1F914, 0x1FAE1, 0x1F910, 0x1F928, 0x1F610, 0x1F611),
                intArrayOf(0x1F636, 0x1FAE5, 0x1F60F, 0x1F612, 0x1F644, 0x1F62C, 0x1F925, 0x1F60C),
                intArrayOf(0x1F614, 0x1F62A, 0x1F924, 0x1F634, 0x1F637, 0x1F912, 0x1F915, 0x1F922),
                intArrayOf(0x1F92E, 0x1F927, 0x1F975, 0x1F976, 0x1F974, 0x1F635, 0x1F92F, 0x1F920),
                intArrayOf(0x1F973, 0x1F978, 0x1F60E, 0x1F913, 0x1F9D0, 0x1F615, 0x1FAE4, 0x1F61F),
                intArrayOf(0x1F641, 0x1F62E, 0x1F62F, 0x1F632, 0x1F633, 0x1F979, 0x1F626, 0x1F627),
                intArrayOf(0x1F628, 0x1F630, 0x1F625, 0x1F622, 0x1F62D, 0x1F631, 0x1F616, 0x1F623),
                intArrayOf(0x1F61E, 0x1F613, 0x1F629, 0x1F62B, 0x1F971, 0x1F624, 0x1F621, 0x1F620),
                intArrayOf(0x1F92C, 0x1F608, 0x1F47F, 0x1F480, 0x2620, 0x1F4A9, 0x1F921, 0x1F47B),
                intArrayOf(0x1F47D, 0x1F47E, 0x1F916, 0x2764, 0x1F9E1, 0x1F49B, 0x1F49A, 0x1FA75),
                intArrayOf(0x1F499, 0x1F49C, 0x1F5A4, 0x1F90D, 0x1F90E, 0x1F494, 0x1F525, 0x2728)
            ),
            "👋" to listOf(
                intArrayOf(0x1F44B, 0x1F91A, 0x1F590, 0x270B, 0x1F596, 0x1FAF1, 0x1FAF2, 0x1FAF3),
                intArrayOf(0x1FAF4, 0x1F44C, 0x1F90C, 0x1F90F, 0x270C, 0x1F91E, 0x1FAF0, 0x1F91F),
                intArrayOf(0x1F918, 0x1F919, 0x1F448, 0x1F449, 0x1F446, 0x1F595, 0x1F447, 0x261D),
                intArrayOf(0x1FAF5, 0x1F44D, 0x1F44E, 0x270A, 0x1F44A, 0x1F91B, 0x1F91C, 0x1F44F),
                intArrayOf(0x1F64C, 0x1FAF6, 0x1F450, 0x1F932, 0x1F91D, 0x1F64F, 0x270D, 0x1F485),
                intArrayOf(0x1F933, 0x1F4AA, 0x1F9BE, 0x1F9BF, 0x1F9B5, 0x1F9B6, 0x1F442, 0x1F443),
                intArrayOf(0x1F9E0, 0x1FAC0, 0x1FAC1, 0x1F9B7, 0x1F9B4, 0x1F440, 0x1F441, 0x1F445),
                intArrayOf(0x1F444, 0x1F476, 0x1F9D2, 0x1F466, 0x1F467, 0x1F9D1, 0x1F468, 0x1F469)
            ),
            "🌿" to listOf(
                intArrayOf(0x1F436, 0x1F431, 0x1F42D, 0x1F439, 0x1F430, 0x1F98A, 0x1F43B, 0x1F43C),
                intArrayOf(0x1F428, 0x1F42F, 0x1F981, 0x1F42E, 0x1F437, 0x1F438, 0x1F435, 0x1F648),
                intArrayOf(0x1F649, 0x1F64A, 0x1F412, 0x1F414, 0x1F427, 0x1F426, 0x1F424, 0x1F423),
                intArrayOf(0x1F986, 0x1F985, 0x1F989, 0x1F987, 0x1F43A, 0x1F417, 0x1F434, 0x1F984),
                intArrayOf(0x1F41D, 0x1FAB1, 0x1F41B, 0x1F98B, 0x1F40C, 0x1F41E, 0x1F41C, 0x1F422),
                intArrayOf(0x1F40D, 0x1F98E, 0x1F996, 0x1F995, 0x1F419, 0x1F991, 0x1F990, 0x1F99E),
                intArrayOf(0x1F980, 0x1F421, 0x1F420, 0x1F41F, 0x1F42C, 0x1F433, 0x1F988, 0x1F40A),
                intArrayOf(0x1F406, 0x1F993, 0x1F98D, 0x1F9A7, 0x1F418, 0x1F99B, 0x1F98F, 0x1F42A),
                intArrayOf(0x1F992, 0x1F998, 0x1F9AC, 0x1F403, 0x1F402, 0x1F404, 0x1F40E, 0x1F416),
                intArrayOf(0x1F40F, 0x1F411, 0x1F999, 0x1F410, 0x1F98C, 0x1F415, 0x1F335, 0x1F384),
                intArrayOf(0x1F332, 0x1F333, 0x1F334, 0x1F331, 0x1F33F, 0x2618, 0x1F340, 0x1F341),
                intArrayOf(0x1F342, 0x1F343, 0x1F490, 0x1F337, 0x1F339, 0x1F940, 0x1F33A, 0x1F338),
                intArrayOf(0x1F33C, 0x1F33B, 0x1F31E, 0x1F31D, 0x1F31B, 0x2B50, 0x1F31F, 0x2601),
                intArrayOf(0x26C5, 0x26C8, 0x1F324, 0x1F327, 0x2744, 0x26A1, 0x1F308, 0x1F30D)
            ),
            "☕" to listOf(
                intArrayOf(0x2615, 0x1F375, 0x1FAD6, 0x1F95B, 0x1F9C3, 0x1F964, 0x1F9CB, 0x1F37A),
                intArrayOf(0x1F37B, 0x1F942, 0x1F377, 0x1F943, 0x1F378, 0x1F379, 0x1F9CA, 0x1F347),
                intArrayOf(0x1F348, 0x1F349, 0x1F34A, 0x1F34B, 0x1F34C, 0x1F34D, 0x1F96D, 0x1F34E),
                intArrayOf(0x1F34F, 0x1F350, 0x1F351, 0x1F352, 0x1F353, 0x1FAD0, 0x1F95D, 0x1F345),
                intArrayOf(0x1FAD2, 0x1F965, 0x1F951, 0x1F346, 0x1F954, 0x1F955, 0x1F33D, 0x1F336),
                intArrayOf(0x1FAD1, 0x1F952, 0x1F96C, 0x1F966, 0x1F9C4, 0x1F9C5, 0x1F95C, 0x1FAD8),
                intArrayOf(0x1F35E, 0x1F950, 0x1F956, 0x1FAD3, 0x1F968, 0x1F96F, 0x1F95E, 0x1F9C7),
                intArrayOf(0x1F9C0, 0x1F356, 0x1F357, 0x1F969, 0x1F953, 0x1F354, 0x1F35F, 0x1F355),
                intArrayOf(0x1F32D, 0x1F96A, 0x1F32E, 0x1F32F, 0x1F95A, 0x1F373, 0x1F372, 0x1F963),
                intArrayOf(0x1F957, 0x1F37F, 0x1F9C2, 0x1F35A, 0x1F35D, 0x1F35C, 0x1F363, 0x1F364),
                intArrayOf(0x1F366, 0x1F367, 0x1F368, 0x1F369, 0x1F36A, 0x1F382, 0x1F370, 0x1F9C1),
                intArrayOf(0x1F967, 0x1F36B, 0x1F36C, 0x1F36D, 0x1F36F)
            ),
            "✈️" to listOf(
                intArrayOf(0x2708, 0x1F6EB, 0x1F6EC, 0x1F680, 0x1F6F8, 0x1F681, 0x1F697, 0x1F695),
                intArrayOf(0x1F699, 0x1F68C, 0x1F68E, 0x1F3CE, 0x1F693, 0x1F691, 0x1F692, 0x1F690),
                intArrayOf(0x1F6FB, 0x1F69A, 0x1F69B, 0x1F69C, 0x1F3CD, 0x1F6F5, 0x1F6B2, 0x1F6F4),
                intArrayOf(0x1F682, 0x1F686, 0x1F688, 0x1F68A, 0x1F689, 0x26FD, 0x1F6A6, 0x1F6A7),
                intArrayOf(0x2693, 0x26F5, 0x1F6A4, 0x1F6F3, 0x26F4, 0x1F6A2, 0x1F3E0, 0x1F3E1),
                intArrayOf(0x1F3E2, 0x1F3E3, 0x1F3E5, 0x1F3E6, 0x1F3E8, 0x1F3E9, 0x1F3EA, 0x1F3EB),
                intArrayOf(0x1F3EC, 0x1F3ED, 0x1F3EF, 0x1F3F0, 0x1F492, 0x1F5FC, 0x1F5FD, 0x26EA),
                intArrayOf(0x1F54C, 0x1F6D5, 0x1F54D, 0x26E9, 0x26F2, 0x26FA, 0x1F301, 0x1F303),
                intArrayOf(0x1F3D9, 0x1F304, 0x1F305, 0x1F306, 0x1F307, 0x1F309, 0x1F3D4, 0x26F0),
                intArrayOf(0x1F30B, 0x1F5FB, 0x1F3D5, 0x1F3D6, 0x1F3DC, 0x1F3DD, 0x1F3DF, 0x1F3DB)
            ),
            "⚽" to listOf(
                intArrayOf(0x26BD, 0x1F3C0, 0x1F3C8, 0x26BE, 0x1F94E, 0x1F3BE, 0x1F3D0, 0x1F3C9),
                intArrayOf(0x1F94F, 0x1F3B1, 0x1F3D3, 0x1F3F8, 0x1F3D2, 0x1F3D1, 0x1F94F, 0x26F3),
                intArrayOf(0x1F3F9, 0x1F3A3, 0x1F93F, 0x1F94A, 0x1F94B, 0x1F3BD, 0x1F6F9, 0x1F6FC),
                intArrayOf(0x26F8, 0x1F3BF, 0x1F3C6, 0x1F947, 0x1F948, 0x1F949, 0x1F3C5, 0x1F396),
                intArrayOf(0x1F397, 0x1F3AB, 0x1F39F, 0x1F3AA, 0x1F3AD, 0x1F3A8, 0x1F3AC, 0x1F3A4),
                intArrayOf(0x1F3A7, 0x1F3BC, 0x1F3B9, 0x1F941, 0x1F3B7, 0x1F3BA, 0x1F3B8, 0x1FA95),
                intArrayOf(0x1F3BB, 0x1F3B2, 0x265F, 0x1F3AF, 0x1F3B3, 0x1F3AE, 0x1F579, 0x1F4F1),
                intArrayOf(0x1F4BB, 0x1F5A5, 0x1F5A8, 0x1F4F7, 0x1F4F8, 0x1F4F9, 0x1F3A5, 0x1F4FA),
                intArrayOf(0x1F4FB, 0x23F0, 0x231A, 0x1F4A1, 0x1F526, 0x1F50B, 0x1F50C, 0x1F4B0),
                intArrayOf(0x1F4B5, 0x1F4B3, 0x1F48E, 0x2696, 0x1F527, 0x1F528, 0x2699, 0x1F512),
                intArrayOf(0x1F513, 0x1F511, 0x1F5DD, 0x1F4E6, 0x2709, 0x1F4DD, 0x1F4C5, 0x1F4CA),
                intArrayOf(0x1F4DA, 0x1F4D6, 0x1F516, 0x1F393, 0x1F381, 0x1F388)
            ),
            "🔣" to listOf(
                intArrayOf(0x2705, 0x2611, 0x2714, 0x274C, 0x274E, 0x2795, 0x2796, 0x2797),
                intArrayOf(0x2716, 0x267E, 0x203C, 0x2049, 0x2753, 0x2754, 0x2755, 0x2757),
                intArrayOf(0x3030, 0x1F4B1, 0x1F4B2, 0x2695, 0x267B, 0x269C, 0x1F531, 0x1F4DB),
                intArrayOf(0x1F530, 0x2B55, 0x2733, 0x2734, 0x2747, 0x26A0, 0x1F6B8, 0x26D4),
                intArrayOf(0x1F6AB, 0x1F6B3, 0x1F6AD, 0x1F6AF, 0x1F6B0, 0x1F6B1, 0x1F4F5, 0x1F51E),
                intArrayOf(0x2622, 0x2623, 0x2B06, 0x2197, 0x27A1, 0x2198, 0x2B07, 0x2199),
                intArrayOf(0x2B05, 0x2196, 0x2195, 0x2194, 0x1F504, 0x1F503, 0x1F519, 0x1F51A),
                intArrayOf(0x1F51B, 0x1F51C, 0x1F51D, 0x271D, 0x2626, 0x262A, 0x262E, 0x262F),
                intArrayOf(0x25B6, 0x23F8, 0x23F9, 0x23FA, 0x23ED, 0x23EE, 0x1F500, 0x1F501),
                intArrayOf(0x1F502, 0x1F50A, 0x1F507, 0x1F514, 0x1F515, 0x1F3B5, 0x1F3B6, 0x1F4AC),
                intArrayOf(0x1F4AD, 0x1F5E8, 0x1F5EF, 0x2660, 0x2663, 0x2665, 0x2666, 0x1F534),
                intArrayOf(0x1F7E0, 0x1F7E1, 0x1F7E2, 0x1F535, 0x1F7E3, 0x26AB, 0x26AA)
            )
        )
    }
    val symAlts = mapOf(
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
 
    fun sp(s: String): List<String> =
        s.map { it.toString() }

    fun valid(cp: Int): Boolean {
        if (cp !in 0x1200..0x137F) return false
        val ch = cp.toChar()
        return Character.isDefined(ch) && Character.getType(cp) != Character.UNASSIGNED.toInt()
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
    private var eTab = 1
    private val learned = HashMap<String, Int>()
    private val h = Handler(Looper.getMainLooper())
    private var popup: PopupWindow? = null
    private var popItems = listOf<TextView>()
    private var hi = -1
    private var held = false
    private var showPredBar = false
    private val clipHistory = ArrayList<String>()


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
        Regex("[\u1200-\u137F]+$|[A-Za-z’']+$").find(before(30))?.value ?: ""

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
        val tn = p.getString("theme", null) ?: if (night) "Aqua Night" else "Sky Cloud"
        th = D.TH.firstOrNull { it[0] == tn } ?: D.TH[1]
        tf = Typeface.create(p.getString("font", "sans-serif"), Typeface.NORMAL)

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

    private fun del() {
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

    private fun afterEdit() {
        auto = lang == "en" && b("caps") && ((currentInputConnection?.getCursorCapsMode(currentInputEditorInfo?.inputType ?: 0) ?: 0) != 0)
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
        val pool = learned.entries.sortedByDescending { it.value }.map { it.key }.filter { isE(it[0]) == e } + (if (e) D.AM else D.EN)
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
                    textSize = 18f
                    typeface = tf
                    setTextColor(if (active) onAcc() else col(3))
                    background = rr(if (active) col(4) else col(2), 11)
                    setPadding(dp(12), dp(4), dp(12), dp(4))
                    layoutParams = LinearLayout.LayoutParams(WRAP, WRAP).apply { setMargins(dp(3), dp(2), dp(3), dp(2)) }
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

            for (o in 0..7) {
                if (D.valid(lastBase + o)) {
                    addChip((lastBase + o).toChar().toString(), o == ord) { replaceLast(lastBase, o) }
                }
            }
            scroll.addView(inner)
            strip.addView(scroll, LinearLayout.LayoutParams(0, MATCH, 1f))
        } else {
            // Full-width 3 equal-weight prediction slots across the entire bar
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
        }

        // Far-right 3-dots ('⋮') button to pop out related predictions
        val moreBtn = TextView(this).apply {
            text = "⋮"
            textSize = 18f
            setTypeface(tf, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(col(4))
            background = rr(mix(col(2), col(4), 0.16f), 17)
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { setMargins(dp(3), 0, dp(2), 0) }
            setOnClickListener { anchor ->
                fb(anchor)
                showMorePredictionsPopup(anchor)
            }
        }
        strip.addView(moreBtn)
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
        val eighthOrder = listOf(base + 7).filter { D.valid(it) && Character.isLetter(it) }.map { it.toChar().toString() }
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
            K(pc, 1f, 1, symAlts[pc] ?: emptyList(), tall = false, tap = { commit(pc) }),
            K("AB/ሀሁ", 1.2f, 1, tall = false, tap = { lang = if (am) "en" else "am"; layer = "abc"; shift = 0; lastBase = -1; render(); refreshStrip() }),
            K(if (am) "አማርኛ" else "English", 3.8f, 0, tall = false, tap = { space() }),
            K(dt, 1f, 1, symAlts[dt] ?: emptyList(), tall = false, tap = { commit(dt) }),
            K("↵", 1.35f, 2, tall = false, tap = { enter() })
        )
    }

    private fun render() {
        rendUp = up()
        if (::togBox.isInitialized) togBox.visibility = if (lang == "am") View.VISIBLE else View.GONE
        body.removeAllViews()
        val sk = { s: String -> K(s, 1f, 0, symAlts[s] ?: emptyList(), tap = { commit(s) }) }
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
            isShift -> 13.5f
            k.style == 1 -> 14f
            k.label == "English" || k.label == "አማርኛ" -> 14f
            else -> 21f
        }
        if (isUtility) {
            t.setTypeface(tf, Typeface.BOLD)
        }
        t.setTextColor(if (k.style == 2) onAcc() else col(3))

        val keyBg = rr(
            when {
                k.label == "↵" -> mix(col(2), col(4), 0.24f)
                k.label == "⌫" -> mix(col(2), col(4), 0.14f)
                k.style == 2 -> col(4)
                k.style == 1 -> mix(col(2), col(1), 0.35f)
                else -> col(2)
            },
            11
        ).apply {
            when (k.label) {
                "↵" -> setStroke(dp(1), col(4))
                "⌫" -> setStroke(dp(1), mix(col(4), col(2), 0.45f))
                else -> if (k.style == 1) setStroke(dp(1), mix(col(3), col(2), 0.85f))
            }
        }

        val lp = LinearLayout.LayoutParams(0, dp(khDp()), k.w)
        lp.setMargins(dp(2), dp(3), dp(2), dp(3))

        // Exact 8 homophone hints in top-right corner
        val topHintText: String? = when {
            lang == "am" && layer == "abc" && k.style == 0 && k.label.isNotEmpty() -> {
                val sadis = mode() == "sadis"
                when (rb(k.label[0])) {
                    0x1200 -> if (sadis) "ሕ·ኅ" else "ሐ·ኀ" // ሀ with ሐ and ኀ
                    0x12A8 -> if (sadis) "ኽ" else "ኸ"     // ከ with ኸ
                    0x1260 -> if (sadis) "ቭ" else "ቨ"     // በ with ቨ
                    0x1230 -> if (sadis) "ሥ" else "ሠ"     // ሰ with ሠ
                    0x1320 -> if (sadis) "ጭ" else "ጨ"     // ጠ with ጨ
                    0x12A0 -> if (sadis) "ዕ" else "ዐ"     // አ with ዐ
                    0x12D8 -> if (sadis) "ዥ" else "ዠ"     // ዘ with ዠ
                    0x1330 -> if (sadis) "ፅ" else "ፀ"     // ጸ with ፀ
                    else -> null
                }
            }
            (layer == "num" || layer == "sym") && k.style == 0 && k.alts.size > 1 -> k.alts[1]
            else -> null
        }

        val rootView: View = when {
            // Futuristic custom-drawn Backspace and Enter keys
            k.label == "⌫" || k.label == "↵" -> {
                val isEnter = k.label == "↵"
                val strokeCol = if (isEnter) col(4) else mix(col(3), col(4), 0.35f)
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

            // Stacked AB / ሀሁ key matching upper font (tf)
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

            // Top-right corner homophone / symbol hint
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

        val lp = LinearLayout.LayoutParams(0, dp(khDp()), k.w)
        lp.setMargins(dp(2), dp(3), dp(2), dp(3))

        // Exact 8 homophone hints in top-right corner (no extra labialized glyphs)
        val topHintText: String? = when {
            lang == "am" && layer == "abc" && k.style == 0 && k.label.isNotEmpty() -> {
                val sadis = mode() == "sadis"
                when (rb(k.label[0])) {
                    0x1200 -> if (sadis) "ሕ·ኅ" else "ሐ·ኀ" // ሀ with ሐ and ኀ
                    0x12A8 -> if (sadis) "ኽ" else "ኸ"     // ከ with ኸ
                    0x1260 -> if (sadis) "ቭ" else "ቨ"     // በ with ቨ
                    0x1230 -> if (sadis) "ሥ" else "ሠ"     // ሰ with ሠ
                    0x1320 -> if (sadis) "ጭ" else "ጨ"     // ጠ with ጨ
                    0x12A0 -> if (sadis) "ዕ" else "ዐ"     // አ with ዐ
                    0x12D8 -> "ዥ"                          // ዘ with ዥ
                    0x1330 -> if (sadis) "ፅ" else "ፀ"     // ጸ with ፀ
                    else -> null
                }
            }
            (layer == "num" || layer == "sym") && k.style == 0 && k.alts.size > 1 -> k.alts[1]
            else -> null
        }

        val rootView: View = when {
            // Futuristic custom-drawn Backspace and Enter keys
            k.label == "⌫" || k.label == "↵" -> {
                val isEnter = k.label == "↵"
                val strokeCol = if (isEnter) col(4) else mix(col(3), col(4), 0.35f)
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

            // Stacked AB / ሀሁ key matching upper font (tf)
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

            // Top-right corner homophone / symbol hint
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

        val lp = LinearLayout.LayoutParams(0, dp(khDp()), k.w)
        lp.setMargins(dp(2), dp(3), dp(2), dp(3))

        val topHintText: String? = when {
            lang == "am" && layer == "abc" && k.style == 0 && k.label.isNotEmpty() -> {
                val rootChar = rb(k.label[0]).toChar()
                D.LAB[rootChar]
            }
            (layer == "num" || layer == "sym") && k.style == 0 && k.alts.size > 1 -> {
                k.alts[1]
            }
            else -> null
        }

        val rootView: View = if (k.label == "AB/ሀሁ") {
            val stack = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = keyBg
                setPadding(dp(4), dp(3), dp(4), dp(3))
            }
            val topLab = TextView(this).apply {
                text = "AB"
                textSize = 10.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(if (lang == "en") col(3) else mix(col(3), col(2), 0.35f))
                gravity = Gravity.CENTER
                includeFontPadding = false
            }
            val line = View(this).apply {
                setBackgroundColor(mix(col(3), col(2), 0.55f))
                layoutParams = LinearLayout.LayoutParams(dp(18), dp(1)).apply {
                    setMargins(0, dp(2), 0, dp(2))
                }
            }
            val botLab = TextView(this).apply {
                text = "ሀሁ"
                textSize = 10.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(if (lang == "am") col(3) else mix(col(3), col(2), 0.35f))
                gravity = Gravity.CENTER
                includeFontPadding = false
            }
            stack.addView(topLab)
            stack.addView(line)
            stack.addView(botLab)
            stack
        } else if (topHintText != null) {
            val box = FrameLayout(this)
            box.background = keyBg

            val hint = TextView(this).apply {
                text = topHintText
                textSize = 9f
                typeface = tf
                setTextColor(mix(col(3), col(2), 0.45f))
                gravity = Gravity.END
                includeFontPadding = false
                setPadding(0, 0, dp(4), 0)
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                ).apply { topMargin = dp(2) }
            }

            t.layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            ).apply { topMargin = dp(4) }

            box.addView(hint)
            box.addView(t)
            box
        } else {
            t.background = keyBg
            t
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

     private fun showPop(v: View, k: K) {
        val items = ArrayList<TextView>()
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        val bg = rr(col(2), 10)
        bg.setStroke(dp(1), col(4))
        box.background = bg
        box.setPadding(dp(3), dp(3), dp(3), dp(3))
        k.alts.chunked(6).forEach { chunk ->
            val r = LinearLayout(this)
            chunk.forEach { s ->
                val t = TextView(this)
                t.text = s
                t.textSize = 16f
                t.gravity = Gravity.CENTER
                t.typeface = tf
                t.setTextColor(col(3))
                t.layoutParams = LinearLayout.LayoutParams(dp(32), dp(36)).apply {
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
        val x = (loc[0] + v.width / 2 - box.measuredWidth / 2).coerceIn(0, maxOf(0, sw - box.measuredWidth))
        val y = maxOf(0, loc[1] - box.measuredHeight - dp(6))
        val pw = PopupWindow(box, WRAP, WRAP)
        pw.isTouchable = false
        pw.showAtLocation(v, Gravity.NO_GRAVITY, x, y)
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
            t.background = if (inside) rr(col(4), 10) else null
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

    // every assigned Ge'ez syllable, one family per row (8 orders)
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
        val box = vbox()
        val cur = p.getString("font", "sans-serif")
        D.FONTS.forEach { (name, tag, fam) ->
            val v = LinearLayout(this)
            v.orientation = LinearLayout.VERTICAL
            val a = TextView(this)
            a.text = "$name  •  $tag"
            a.textSize = 15f
            a.setTextColor(col(3))
            a.typeface = Typeface.DEFAULT_BOLD
            val s = TextView(this)
            s.text = "ሰላም ኢትዮጵያ • ሀ ሁ ሂ ሃ ሄ ህ ሆ"
            s.textSize = 18f
            s.setTextColor(col(3))
            s.typeface = Typeface.create(fam, Typeface.NORMAL)
            v.addView(a)
            v.addView(s)
            box.addView(card(cur == fam, v) { p.edit().putString("font", fam).apply(); setInputView(build()); fontsPanel() })
        }
        panel("TYPOGRAPHY ENGINE", box)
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

    private fun emojiPanel() {
        body.removeAllViews()
        val top = LinearLayout(this)
        top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(dp(4), dp(4), dp(4), dp(4))
        val back = TextView(this)
        back.text = "ABC"
        back.textSize = 15f
        back.typeface = Typeface.DEFAULT_BOLD
        back.gravity = Gravity.CENTER
        back.setTextColor(onAcc())
        back.background = rr(col(4), 14)
        back.setOnClickListener { fb(it); render() }
        top.addView(back, LinearLayout.LayoutParams(dp(64), dp(44)))
        val tabs = LinearLayout(this)
        val icons = listOf("🕒") + D.EM.map { it.first } + listOf("🚩")
        icons.forEachIndexed { i, ic ->
            val t = TextView(this)
            t.text = ic
            t.textSize = 22f
            t.gravity = Gravity.CENTER
            t.background = rr(if (i == eTab) mix(col(2), col(4), 0.4f) else col(2), 12)
            t.setOnClickListener { fb(it); eTab = i; emojiPanel() }
            val lp = LinearLayout.LayoutParams(dp(52), dp(44))
            lp.setMargins(dp(3), 0, dp(3), 0)
            tabs.addView(t, lp)
        }
        val hs = HorizontalScrollView(this)
        hs.isHorizontalScrollBarEnabled = false
        hs.addView(tabs)
        top.addView(hs, LinearLayout.LayoutParams(0, WRAP, 1f))
        body.addView(top)
        val list: List<String> = when (eTab) {
            0 -> (p.getString("rc", "") ?: "").split(",").filter { it.isNotEmpty() }
            icons.size - 1 -> D.FLAGS
            else -> D.EM[eTab - 1].second.flatMap { r -> r.map { String(Character.toChars(it)) } }
        }
        val grid = LinearLayout(this)
        grid.orientation = LinearLayout.VERTICAL
        if (list.isEmpty()) {
            val e = TextView(this)
            e.text = "No recent emoji yet"
            e.setTextColor(col(3))
            e.setPadding(dp(12), dp(12), dp(12), dp(12))
            grid.addView(e)
        }
        list.chunked(8).forEach { chunk ->
            val r = LinearLayout(this)
            for (j in 0 until 8) {
                val t = TextView(this)
                t.gravity = Gravity.CENTER
                t.textSize = 26f
                val s = chunk.getOrNull(j)
                if (s != null) {
                    t.text = s
                    t.setOnClickListener {
                        fb(it)
                        commit(s)
                        val rc = listOf(s) + (p.getString("rc", "") ?: "").split(",").filter { x -> x.isNotEmpty() && x != s }
                        p.edit().putString("rc", rc.take(30).joinToString(",")).apply()
                    }
                }
                r.addView(t, LinearLayout.LayoutParams(0, dp(48), 1f))
            }
            grid.addView(r)
        }
        val sc = ScrollView(this)
        sc.addView(grid)
        body.addView(sc, LinearLayout.LayoutParams(MATCH, dp(khDp() * 4 - 36)))
    }
}
