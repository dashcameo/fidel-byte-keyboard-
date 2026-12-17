package com.fidelbyte.keyboard

/**
 * Central data repository for FidelByte Keyboard:
 * - Color Themes
 * - Ethiopic & System Fonts
 * - Ge'ez Base Rows, Homophones, Labialized (-wa) Forms & Punctuation
 * - Unicode Emoji & Country Flag Ranges
 * - Built-in Amharic & English Prediction Dictionaries
 */
object D {

    // 1. Themes: [Name, BackgroundHex, KeyHex, TextHex, AccentHex]
    val TH = arrayOf(
        arrayOf("OLED Pitch", "#000000", "#1a1a1a", "#ffffff", "#38bdf8"),
        arrayOf("Aqua Night", "#0b1720", "#16293a", "#e6f3fb", "#5eead4"),
        arrayOf("Axum Bronze", "#1c1410", "#2e2219", "#f4e6d8", "#fb923c"),
        arrayOf("Indigo Ink", "#0f1230", "#1d2250", "#e8eaff", "#818cf8"),
        arrayOf("Rift Sunset", "#240f10", "#3a1b1c", "#ffe9e6", "#f87171"),
        arrayOf("Sky Cloud", "#e3f0fa", "#ffffff", "#0f2a3d", "#0284c7"),
        arrayOf("Lavender Mist", "#ece8fa", "#ffffff", "#2a1f4d", "#7c3aed"),
        arrayOf("Cyber Lime", "#0e1a12", "#1a2b1f", "#e8ffe9", "#4ade80"),
        arrayOf("Parchment", "#ddd5c3", "#f6f1e6", "#3a2a14", "#b45309"),
        arrayOf("Mint Fresh", "#dff5ec", "#ffffff", "#0b3b2e", "#10b981"),
        arrayOf("Ocean Deep", "#07202e", "#0f3347", "#dff4ff", "#22d3ee"),
        arrayOf("Forest", "#0f1f17", "#1b3328", "#e3f5e8", "#34d399"),
        arrayOf("Rose Quartz", "#fbe4ec", "#ffffff", "#4a1230", "#ec4899"),
        arrayOf("Slate", "#1e232b", "#2d343f", "#e5e9f0", "#94a3b8"),
        arrayOf("Graphite", "#181818", "#2a2a2a", "#eeeeee", "#a3e635"),
        arrayOf("Teal Dusk", "#0c2224", "#153a3d", "#d9fbfa", "#2dd4bf"),
        arrayOf("Arctic", "#f0f7ff", "#ffffff", "#10304a", "#38bdf8"),
        arrayOf("Sand", "#efe6d6", "#fffaf0", "#43331b", "#d97706"),
        arrayOf("Crimson Night", "#1c0a10", "#33141f", "#ffe4ea", "#fb7185"),
        arrayOf("Violet Haze", "#1a1030", "#2b1c4d", "#efe5ff", "#a78bfa"),
        arrayOf("Jade", "#0a1f1a", "#12362d", "#d5f7ec", "#6ee7b7"),
        arrayOf("Cobalt", "#0a1a3a", "#12306b", "#e0ebff", "#60a5fa")
    )

    // 2. Typography Options: Triple(Display Name, Style Tag, System Font Family / Asset Reference)
    val FONTS = listOf(
        Triple("Sans (default)", "Modern Sans", "sans-serif"),
        Triple("Sans Medium", "Bold Sans", "sans-serif-medium"),
        Triple("Sans Light", "Thin Sans", "sans-serif-light"),
        Triple("Serif", "Classic Serif", "serif"),
        Triple("Casual", "Handwritten", "casual"),
        Triple("Monospace", "Fixed width", "monospace")
    )

    // 3. Amharic Base Keyboard Rows (1st-order Ge'ez consonants)
    val ROWS = listOf(
        "ሀለመረሰሸቀበተቸ",
        "ነኘአከወዘየደጀ",
        "ገጠጸፀፈፐ"
    )

    // 4. Homophone Groups (same-sound families grouped by Unicode 1st-order code points)
    val G = listOf(
        listOf(0x1200, 0x1210, 0x1280), // ሀ, ሐ, ኀ
        listOf(0x1230, 0x1220),         // ሰ, ሠ
        listOf(0x12A0, 0x12D0),         // አ, ዐ
        listOf(0x1338, 0x1340)          // ፀ, ጸ
    )

    // 5. Extra Related Consonants shown in long-press pop-outs
    val X = mapOf(
        'ጠ' to listOf(0x1328, 0x1330), // ጨ, ጰ
        'ቀ' to listOf(0x1250),         // ቐ
        'ከ' to listOf(0x12B8),         // ኸ
        'በ' to listOf(0x1268),         // ቨ
        'ዘ' to listOf(0x12E0),         // ዠ
        'ደ' to listOf(0x12F8)          // ዸ
    )

    // 6. Labialized (-wa) Families: ኈ ኊ ኋ ኌ ኍ, ቈ ቊ ቋ ቌ ቍ, etc.
    val LAB = mapOf(
        'ሀ' to "ኈኊኋኌኍ",
        'ቀ' to "ቈቊቋቌቍ",
        'ከ' to "ኰኲኳኴኵ",
        'ገ' to "ጐጒጓጔጕ"
    )

    // Checks whether a Unicode code point is assigned (filters out empty 8th-order slots)
    fun valid(cp: Int): Boolean = Character.getType(cp) != Character.UNASSIGNED.toInt()

    // 7. Ge'ez Numerals & Superscript Digits
    const val GZ = "፩፪፫፬፭፮፯፰፱፲"
    const val SUP = "⁰¹²³⁴⁵⁶⁷⁸⁹"

    // 8. Symbol & Punctuation Long-Press Alternatives
    val SA = mapOf(
        "-" to "–—•_",
        "." to "…·",
        "," to "፣",
        "!" to "¡",
        "?" to "¿፧",
        "\"" to "“”«»„",
        "'" to "‘’`",
        "\$" to "€£¥¢₿",
        "%" to "‰",
        "(" to "[{<",
        ")" to "]}>",
        "/" to "\\|",
        "=" to "≠≈",
        "+" to "±×÷",
        "*" to "†‡★",
        ":" to "፦፡",
        ";" to "፤",
        "&" to "§",
        "@" to "©®™",
        "#" to "№",
        "።" to "፠፨፧።",
        "፣" to "፤፥፦"
    )

    // 9. English Vowel & Consonant Accents
    val EA = mapOf(
        'a' to "àáâäãå",
        'e' to "èéêë",
        'i' to "ìíîï",
        'o' to "òóôöõ",
        'u' to "ùúûü",
        'c' to "ç",
        'n' to "ñ",
        's' to "ß",
        'y' to "ý"
    )

    // Splits a string into individual Unicode glyphs (handles surrogate pairs like emojis safely)
    fun sp(s: String): List<String> {
        val result = ArrayList<String>()
        var index = 0
        while (index < s.length) {
            val charCount = Character.charCount(s.codePointAt(index))
            result.add(s.substring(index, index + charCount))
            index += charCount
        }
        return result
    }

    // 10. Emoji Category Ranges (Category Icon -> Unicode Code Point Ranges)
    val EM: List<Pair<String, List<IntRange>>> = listOf(
        "😀" to listOf(0x1F600..0x1F64F, 0x1F910..0x1F92F, 0x1F970..0x1F975),
        "👋" to listOf(
            0x1F44A..0x1F450, 0x1F64C..0x1F64C, 0x1F64F..0x1F64F,
            0x1F4AA..0x1F4AA, 0x1F590..0x1F590, 0x1F595..0x1F596,
            0x261D..0x261D, 0x270A..0x270D
        ),
        "🐶" to listOf(0x1F400..0x1F43E, 0x1F980..0x1F991),
        "🌿" to listOf(0x1F330..0x1F344),
        "☕" to listOf(0x1F345..0x1F37F),
        "✈️" to listOf(0x1F680..0x1F6A4, 0x1F3E0..0x1F3F0),
        "⚽" to listOf(0x1F3A0..0x1F3CA, 0x26BD..0x26BE),
        "💡" to listOf(0x1F4A1..0x1F4FC),
        "❤️" to listOf(0x1F493..0x1F49F, 0x2764..0x2764, 0x2B50..0x2B50, 0x2728..0x2728, 0x1F525..0x1F525)
    )

    // 11. Country Flags generated from ISO 2-letter codes
    val FLAGS: List<String> = (
        "ET ER KE DJ SO SD SS UG TZ EG SA AE TR US GB CA DE FR IT ES CN IN JP KR BR AU NG ZA"
    ).split(" ").map { code ->
        val firstIndicator = Character.toChars(0x1F1E6 + (code[0] - 'A'))
        val secondIndicator = Character.toChars(0x1F1E6 + (code[1] - 'A'))
        String(firstIndicator) + String(secondIndicator)
    }

    // 12. Core Amharic Word Dictionary for Next-Word & Prefix Prediction
    val AM = (
        "ሰላም ኢትዮጵያ አመሰግናለሁ እንዴት ነህ ነሽ ደህና ነው አዎ አይ እሺ ይቅርታ እባክህ እባክሽ ጤና ይስጥልኝ ቤት ሰው ውሃ ምግብ ዳቦ ቡና ሻይ ጊዜ ዛሬ ነገ ትናንት አሁን እዚህ እዚያ ምን ማን መቼ የት ለምን ስንት " +
        "እኔ አንተ አንቺ እሱ እሷ እኛ እናንተ እነሱ ልጅ እናት አባት ወንድም እህት ጓደኛ ሥራ ትምህርት ቤት መምህር ተማሪ ከተማ አዲስ አበባ ሀገር ሕዝብ መንግሥት ሕይወት ፍቅር ደስታ ሀዘን ጥሩ መጥፎ ትልቅ ትንሽ ብዙ ጥቂት በጣም " +
        "ወደ ከ በ ለ እና ግን ወይም ስለ ጋር ነበር ነበረ አለ የለም መሄድ መምጣት መብላት መጠጣት መተኛት መስራት ማንበብ መጻፍ መናገር እወድሃለሁ እወድሻለሁ መልካም ቀን ሌሊት ጠዋት ማታ ሳምንት ወር ዓመት " +
        "ሰኞ ማክሰኞ ረቡዕ ሐሙስ አርብ ቅዳሜ እሁድ አንድ ሁለት ሦስት አራት አምስት ስድስት ሰባት ስምንት ዘጠኝ አሥር መኪና መንገድ ገንዘብ ስልክ መጽሐፍ ቋንቋ አማርኛ እግዚአብሔር እንኳን ደስ አለዎት በዓል ይመስገን ጌታ"
    ).split(" ")

    // 13. Core English Word Dictionary
    val EN = (
        "the be to of and a in that have I it for not on with he as you do at this but his by from they we say her she or an will my one all would there their what so up out if about who get which go me when make can like time no just him know take people into year your good some could them see other than then now look only come its over think also back after use two how our work first well way even new want because any these give day most us is are was were been has had did said am very really thank thanks please hello hi hey yes okay sorry welcome morning night today tomorrow yesterday friend family home school water food love happy great right left where why while through before between important another little large still never always sometimes together again against might should every without under during number system program question government company problem service something nothing everything someone anyone message phone keyboard language Ethiopia Amharic"
    ).split(" ")
}
