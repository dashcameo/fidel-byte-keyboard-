package com.fidelbyte.keyboard

data class KeyboardTheme(
    val id: String,
    val name: String,
    val bg: String,
    val keyBg: String,
    val specialKeyBg: String,
    val text: String,
    val subText: String,
    val accent: String,
    val accentText: String,
    val border: String
)

data class GeezFontOption(
    val id: String,
    val name: String,
    val tag: String,
    val sample: String,
    val assetPath: String?
)

data class EmojiCategory(
    val id: String,
    val icon: String,
    val title: String,
    val items: List<Pair<String, String>>
)

object FidelData {

    // 22 Chromatic Themes — Default is Light Blue (#38BDF8) on OLED Pitch
    val themes: List<KeyboardTheme> = listOf(
        KeyboardTheme("oled_blue", "OLED Sky Blue", "#0D0F14", "#1B1F27", "#242A35", "#F8FAFC", "#94A3B8", "#38BDF8", "#0B1120", "#2A3241"),
        KeyboardTheme("arctic_ice", "Arctic Ice", "#0F172A", "#1E293B", "#334155", "#F8FAFC", "#94A3B8", "#7DD3FC", "#0F172A", "#38BDF8"),
        KeyboardTheme("abyssal_cyan", "Abyssal Cyan", "#081217", "#11222B", "#18313E", "#ECFEFF", "#7DD3FC", "#22D3EE", "#081217", "#1E3A4A"),
        KeyboardTheme("sky_cloud", "Sky Cloud", "#E2E8F0", "#FFFFFF", "#CBD5E1", "#0F172A", "#475569", "#0284C7", "#FFFFFF", "#94A3B8"),
        KeyboardTheme("indigo_ink", "Indigo Ink", "#111326", "#1D2142", "#282E59", "#EEF2FF", "#A5B4FC", "#60A5FA", "#0F172A", "#3730A3"),
        KeyboardTheme("axum_bronze", "Axum Bronze", "#17120E", "#261E18", "#362B22", "#FEF3C7", "#D6C5B3", "#F59E0B", "#17120E", "#4A3B30"),
        KeyboardTheme("rift_sunset", "Rift Sunset", "#191012", "#2B1B1F", "#3D262C", "#FFE4E6", "#FDA4AF", "#FB7185", "#191012", "#52323A"),
        KeyboardTheme("lavender_mist", "Lavender Mist", "#EDE9FE", "#FFFFFF", "#DDD6FE", "#2E1065", "#6D28D9", "#7C3AED", "#FFFFFF", "#C4B5FD"),
        KeyboardTheme("cyber_lime", "Cyber Lime", "#0B140E", "#142419", "#1E3625", "#ECFDF5", "#86EFAC", "#4ADE80", "#0B140E", "#284732"),
        KeyboardTheme("parchment", "Parchment", "#F5EFE6", "#FFFDF9", "#E6DCCD", "#292524", "#78716C", "#B45309", "#FFFFFF", "#D6C7B2"),
        KeyboardTheme("cobalt_night", "Cobalt Night", "#0A101F", "#15203B", "#1E2E54", "#EFF6FF", "#93C5FD", "#3B82F6", "#FFFFFF", "#253866"),
        KeyboardTheme("mint_breeze", "Mint Breeze", "#ECFDF5", "#FFFFFF", "#D1FAE5", "#064E3B", "#059669", "#10B981", "#FFFFFF", "#A7F3D0"),
        KeyboardTheme("obsidian_gold", "Obsidian Gold", "#121316", "#22252C", "#2A2E37", "#F8FAFC", "#94A3B8", "#EAB308", "#121316", "#373C47"),
        KeyboardTheme("crimson_velvet", "Crimson Velvet", "#180C10", "#29141B", "#3B1D27", "#FFF1F2", "#FDA4AF", "#F43F5E", "#FFFFFF", "#4F2633"),
        KeyboardTheme("emerald_forest", "Emerald Forest", "#091510", "#12261E", "#1B382C", "#ECFDF5", "#6EE7B7", "#34D399", "#091510", "#244A3B"),
        KeyboardTheme("sunset_amber", "Sunset Amber", "#1A120B", "#2C1F14", "#3E2C1D", "#FFFBEB", "#FCD34D", "#FB923C", "#1A120B", "#523A26"),
        KeyboardTheme("slate_minimal", "Slate Minimal", "#18181B", "#27272A", "#3F3F46", "#FAFAFA", "#A1A1AA", "#38BDF8", "#09090B", "#52525B"),
        KeyboardTheme("royal_amethyst", "Royal Amethyst", "#140E1F", "#231936", "#32244D", "#F5F3FF", "#C4B5FD", "#A78BFA", "#140E1F", "#423066"),
        KeyboardTheme("coral_reef", "Coral Reef", "#161113", "#261D21", "#382A30", "#FFF1F2", "#FDBA74", "#FB7185", "#161113", "#4A3740"),
        KeyboardTheme("glacier_white", "Glacier White", "#F8FAFC", "#FFFFFF", "#E2E8F0", "#0F172A", "#64748B", "#0EA5E9", "#FFFFFF", "#CBD5E1"),
        KeyboardTheme("midnight_teal", "Midnight Teal", "#091416", "#122529", "#1B373D", "#F0FDFA", "#5EEAD4", "#2DD4BF", "#091416", "#23484F"),
        KeyboardTheme("carbon_steel", "Carbon Steel", "#111315", "#1E2124", "#2B3035", "#F1F5F9", "#94A3B8", "#38BDF8", "#0F172A", "#3B4249")
    )

    val geezFonts: List<GeezFontOption> = listOf(
        GeezFontOption("noto_sans", "Noto Sans Ethiopic", "Modern Sans", "ሰላም ኢትዮጵያ • ሀ ሁ ሂ ሃ ሄ ህ ሆ", null),
        GeezFontOption("system_bold", "FidelByte Bold", "High Contrast", "መንበረ ፊደል • አዲስ ዘመናዊ ቅርጽ", null),
        GeezFontOption("serif_classic", "Ethiopic Classic", "Traditional Book", "የተጠቀለለ ፊደል • ውብ አጻጻፍ", null),
        GeezFontOption("condensed", "Abyssinia Compact", "Sleek Narrow", "አዳማ • አዲስ አበባ • ኢትዮጵያ", null)
    )

    val fidelFamilies: Map<String, List<String>> = mapOf(
        "ሀ" to listOf("ሀ", "ሁ", "ሂ", "ሃ", "ሄ", "ህ", "ሆ", "ኋ"),
        "ሐ" to listOf("ሐ", "ሑ", "ሒ", "ሓ", "ሔ", "ሕ", "ሖ", "ሗ"),
        "ኀ" to listOf("ኀ", "ኁ", "ኂ", "ኃ", "ኄ", "ኅ", "ኆ", "ኋ"),
        "ለ" to listOf("ለ", "ሉ", "ሊ", "ላ", "ሌ", "ል", "ሎ", "ሏ"),
        "መ" to listOf("መ", "ሙ", "ሚ", "ማ", "ሜ", "ም", "ሞ", "ሟ"),
        "ረ" to listOf("ረ", "ሩ", "ሪ", "ራ", "ሬ", "ር", "ሮ", "ሯ"),
        "ሰ" to listOf("ሰ", "ሱ", "ሲ", "ሳ", "ሴ", "ስ", "ሶ", "ሷ"),
        "ሠ" to listOf("ሠ", "ሡ", "ሢ", "ሣ", "ሤ", "ሥ", "ሦ", "ሧ"),
        "ሸ" to listOf("ሸ", "ሹ", "ሺ", "ሻ", "ሼ", "ሽ", "ሾ", "ሿ"),
        "ቀ" to listOf("ቀ", "ቁ", "ቂ", "ቃ", "ቄ", "ቅ", "ቆ", "ቋ"),
        "በ" to listOf("በ", "ቡ", "ቢ", "ባ", "ቤ", "ብ", "ቦ", "ቧ"),
        "ቨ" to listOf("ቨ", "ቩ", "ቪ", "ቫ", "ቬ", "ቭ", "ቮ", "ቯ"),
        "ተ" to listOf("ተ", "ቱ", "ቲ", "ታ", "ቴ", "ት", "ቶ", "ቷ"),
        "ቸ" to listOf("ቸ", "ቹ", "ቺ", "ቻ", "ቼ", "ች", "ቾ", "ቿ"),
        "ነ" to listOf("ነ", "ኑ", "ኒ", "ና", "ኔ", "ን", "ኖ", "ኗ"),
        "ኘ" to listOf("ኘ", "ኙ", "ኚ", "ኛ", "ኜ", "ኝ", "ኞ", "ኟ"),
        "አ" to listOf("አ", "ኡ", "ኢ", "ኣ", "ኤ", "እ", "ኦ", "ኧ"),
        "ዐ" to listOf("ዐ", "ዑ", "ዒ", "ዓ", "ዔ", "ዕ", "ዖ", "ኧ"),
        "ከ" to listOf("ከ", "ኩ", "ኪ", "ካ", "ኬ", "ክ", "ኮ", "ኳ"),
        "ኸ" to listOf("ኸ", "ኹ", "ኺ", "ኻ", "ኼ", "ኽ", "ኾ", "ዃ"),
        "ወ" to listOf("ወ", "ዉ", "ዊ", "ዋ", "ዌ", "ው", "ዎ", "ዋ"),
        "ዘ" to listOf("ዘ", "ዙ", "ዚ", "ዛ", "ዜ", "ዝ", "ዞ", "ዟ"),
        "ዠ" to listOf("ዠ", "ዡ", "ዢ", "ዣ", "ዤ", "ዥ", "ዦ", "ዧ"),
        "የ" to listOf("የ", "ዩ", "ዪ", "ያ", "ዬ", "ይ", "ዮ", "ያ"),
        "ደ" to listOf("ደ", "ዱ", "ዲ", "ዳ", "ዴ", "ድ", "ዶ", "ዷ"),
        "ጀ" to listOf("ጀ", "ጁ", "ጂ", "ጃ", "ጄ", "ጅ", "ጆ", "ጇ"),
        "ገ" to listOf("ገ", "ጉ", "ጊ", "ጋ", "ጌ", "ግ", "ጎ", "ጓ"),
        "ጠ" to listOf("ጠ", "ጡ", "ጢ", "ጣ", "ጤ", "ጥ", "ጦ", "ጧ"),
        "ጨ" to listOf("ጨ", "ጩ", "ጪ", "ጫ", "ጬ", "ጭ", "ጮ", "ጯ"),
        "ጰ" to listOf("ጰ", "ጱ", "ጲ", "ጳ", "ጴ", "ጵ", "ጶ", "ጷ"),
        "ጸ" to listOf("ጸ", "ጹ", "ጺ", "ጻ", "ጼ", "ጽ", "ጾ", "ጿ"),
        "ፀ" to listOf("ፀ", "ፁ", "ፂ", "ፃ", "ፄ", "ፅ", "ፆ", "ጿ"),
        "ፈ" to listOf("ፈ", "ፉ", "ፊ", "ፋ", "ፌ", "ፍ", "ፎ", "ፏ"),
        "ፐ" to listOf("ፐ", "ፑ", "ፒ", "ፓ", "ፔ", "ፕ", "ፖ", "ፗ")
    )

    val homophoneGroups: Map<String, List<String>> = mapOf(
        "ሀ" to listOf("ሀ", "ሐ", "ኀ"),
        "ሰ" to listOf("ሰ", "ሠ"),
        "በ" to listOf("በ", "ቨ"),
        "አ" to listOf("አ", "ዐ"),
        "ከ" to listOf("ከ", "ኸ"),
        "ዘ" to listOf("ዘ", "ዠ"),
        "ጠ" to listOf("ጠ", "ጨ"),
        "ጸ" to listOf("ጸ", "ፀ")
    )

    val cornerBadges: Map<String, String> = mapOf(
        "ሀ" to "ሐ•ኀ",
        "ሰ" to "ሥ",
        "በ" to "ቭ",
        "አ" to "ዕ",
        "ከ" to "ኽ",
        "ዘ" to "ዥ",
        "ጠ" to "ጭ",
        "ጸ" to "ፅ"
    )

    val amharicGrid = listOf(
        listOf("ሀ", "ለ", "መ", "ረ", "ሰ", "ሸ", "ቀ", "በ", "ተ", "ቸ"),
        listOf("ነ", "ኘ", "አ", "ከ", "ወ", "ዘ", "የ", "ደ", "ጀ"),
        listOf("ገ", "ጠ", "ጰ", "ጸ", "ፈ", "ፐ")
    )

    val amharicWords = listOf(
        "ሠላም", "ሰላም", "ሕዝብ", "ሀገር", "ኢትዮጵያ", "አዲስ", "አበባ", "አዳማ", "እንዴት", "ነህ", "ነሽ", "ናችሁ",
        "ደህና", "እግዚአብሔር", "ይመስገን", "አመሰግናለሁ", "እባክህ", "እባክሽ", "ይቅርታ", "መልካም", "ቀን", "ሌሊት",
        "ጠዋት", "ምሽት", "ዛሬ", "ነገ", "ትናንት", "አሁን", "ሁልጊዜ", "በጣም", "ጥሩ", "ቆንጆ", "ፍቅር", "ቤተሰብ",
        "እናት", "አባት", "ወንድም", "እህት", "ልጅ", "ጓደኛ", "ሰው", "ስራ", "ትምህርት", "ቤት", "መጽሐፍ", "ቋንቋ",
        "አማርኛ", "ግዕዝ", "ፊደል", "ታሪክ", "ባህል", "ሙዚቃ", "ቡና", "እንጀራ", "ውሃ", "ምግብ", "ገንዘብ", "ብር",
        "ስልክ", "መልእክት", "ጊዜ", "ዓመት", "ወር", "ሳምንት", "ሰዓት", "ቦታ", "መንገድ", "ከተማ", "ዓለም", "ህይወት",
        "ተስፋ", "እውነት", "ሰማይ", "ምድር", "ፀሐይ", "ጨረቃ", "ኮከብ", "ዝናብ", "ንፋስ", "ተራራ", "ወንዝ", "ሐይቅ",
        "መጣ", "ሄደ", "አለ", "ነበር", "ይሆናል", "ፈለገ", "ወደደ", "አወቀ", "ሰማ", "አየ", "ተናገረ", "ጻፈ", "አነበበ"
    )

    val englishWords = listOf(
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

    // Generates regional indicator flag emojis dynamically from ISO 3166-1 alpha-2 codes
    val allCountryFlags: List<Pair<String, String>> by lazy {
        val codes = listOf(
            "ET" to "Ethiopia", "ER" to "Eritrea", "DJ" to "Djibouti", "SO" to "Somalia", "KE" to "Kenya",
            "SD" to "Sudan", "SS" to "South Sudan", "UG" to "Uganda", "TZ" to "Tanzania", "RW" to "Rwanda",
            "BI" to "Burundi", "EG" to "Egypt", "LY" to "Libya", "TN" to "Tunisia", "DZ" to "Algeria",
            "MA" to "Morocco", "NG" to "Nigeria", "GH" to "Ghana", "ZA" to "South Africa", "SN" to "Senegal",
            "CI" to "Cote dIvoire", "CM" to "Cameroon", "CD" to "Congo DRC", "CG" to "Congo", "AO" to "Angola",
            "ZM" to "Zambia", "ZW" to "Zimbabwe", "MZ" to "Mozambique", "MW" to "Malawi", "BW" to "Botswana",
            "NA" to "Namibia", "MG" to "Madagascar", "MU" to "Mauritius", "SC" to "Seychelles", "ML" to "Mali",
            "BF" to "Burkina Faso", "NE" to "Niger", "TD" to "Chad", "MR" to "Mauritania", "GM" to "Gambia",
            "GN" to "Guinea", "SL" to "Sierra Leone", "LR" to "Liberia", "TG" to "Togo", "BJ" to "Benin",
            "GA" to "Gabon", "GQ" to "Equatorial Guinea", "CF" to "Central African Republic", "LS" to "Lesotho",
            "SZ" to "Eswatini", "CV" to "Cape Verde", "ST" to "Sao Tome", "KM" to "Comoros",
            "US" to "United States", "CA" to "Canada", "MX" to "Mexico", "BR" to "Brazil", "AR" to "Argentina",
            "CO" to "Colombia", "CL" to "Chile", "PE" to "Peru", "VE" to "Venezuela", "EC" to "Ecuador",
            "BO" to "Bolivia", "PY" to "Paraguay", "UY" to "Uruguay", "GY" to "Guyana", "SR" to "Suriname",
            "CR" to "Costa Rica", "PA" to "Panama", "GT" to "Guatemala", "HN" to "Honduras", "SV" to "El Salvador",
            "NI" to "Nicaragua", "BZ" to "Belize", "CU" to "Cuba", "JM" to "Jamaica", "HT" to "Haiti",
            "DO" to "Dominican Republic", "BS" to "Bahamas", "BB" to "Barbados", "TT" to "Trinidad",
            "GB" to "United Kingdom", "IE" to "Ireland", "FR" to "France", "DE" to "Germany", "IT" to "Italy",
            "ES" to "Spain", "PT" to "Portugal", "NL" to "Netherlands", "BE" to "Belgium", "LU" to "Luxembourg",
            "CH" to "Switzerland", "AT" to "Austria", "SE" to "Sweden", "NO" to "Norway", "DK" to "Denmark",
            "FI" to "Finland", "IS" to "Iceland", "PL" to "Poland", "CZ" to "Czechia", "SK" to "Slovakia",
            "HU" to "Hungary", "RO" to "Romania", "BG" to "Bulgaria", "GR" to "Greece", "HR" to "Croatia",
            "SI" to "Slovenia", "RS" to "Serbia", "BA" to "Bosnia", "ME" to "Montenegro", "MK" to "North Macedonia",
            "AL" to "Albania", "UA" to "Ukraine", "BY" to "Belarus", "MD" to "Moldova", "LT" to "Lithuania",
            "LV" to "Latvia", "EE" to "Estonia", "RU" to "Russia", "TR" to "Turkey", "CY" to "Cyprus", "MT" to "Malta",
            "SA" to "Saudi Arabia", "AE" to "UAE", "QA" to "Qatar", "KW" to "Kuwait", "BH" to "Bahrain",
            "OM" to "Oman", "YE" to "Yemen", "JO" to "Jordan", "LB" to "Lebanon", "SY" to "Syria",
            "IQ" to "Iraq", "IR" to "Iran", "IL" to "Israel", "PS" to "Palestine", "GE" to "Georgia",
            "AM" to "Armenia", "AZ" to "Azerbaijan", "KZ" to "Kazakhstan", "UZ" to "Uzbekistan",
            "TM" to "Turkmenistan", "KG" to "Kyrgyzstan", "TJ" to "Tajikistan", "AF" to "Afghanistan",
            "PK" to "Pakistan", "IN" to "India", "BD" to "Bangladesh", "LK" to "Sri Lanka", "NP" to "Nepal",
            "BT" to "Bhutan", "MV" to "Maldives", "CN" to "China", "JP" to "Japan", "KR" to "South Korea",
            "KP" to "North Korea", "MN" to "Mongolia", "TW" to "Taiwan", "HK" to "Hong Kong", "MO" to "Macau",
            "TH" to "Thailand", "VN" to "Vietnam", "LA" to "Laos", "KH" to "Cambodia", "MM" to "Myanmar",
            "MY" to "Malaysia", "SG" to "Singapore", "ID" to "Indonesia", "PH" to "Philippines", "BN" to "Brunei",
            "TL" to "Timor Leste", "AU" to "Australia", "NZ" to "New Zealand", "FJ" to "Fiji", "PG" to "Papua New Guinea",
            "SB" to "Solomon Islands", "VU" to "Vanuatu", "WS" to "Samoa", "TO" to "Tonga", "KI" to "Kiribati",
            "FM" to "Micronesia", "MH" to "Marshall Islands", "PW" to "Palau", "NR" to "Nauru", "TV" to "Tuvalu",
            "AD" to "Andorra", "MC" to "Monaco", "SM" to "San Marino", "VA" to "Vatican", "LI" to "Liechtenstein",
            "AG" to "Antigua", "DM" to "Dominica", "GD" to "Grenada", "KN" to "Saint Kitts", "LC" to "Saint Lucia",
            "VC" to "Saint Vincent", "PR" to "Puerto Rico", "GL" to "Greenland", "FO" to "Faroe Islands",
            "AQ" to "Antarctica", "EU" to "European Union", "UN" to "United Nations"
        )
        codes.map { (cc, name) ->
            val first = Character.codePointAt(cc, 0) - 0x41 + 0x1F1E6
            val second = Character.codePointAt(cc, 1) - 0x41 + 0x1F1E6
            val flag = String(Character.toChars(first)) + String(Character.toChars(second))
            flag to "$name $cc flag"
        }
    }

    val emojiCategories: List<EmojiCategory> by lazy {
        listOf(
            EmojiCategory(
                "smileys", "😀", "Smileys & Emotion",
                listOf(
                    "😀" to "grin", "😃" to "smile", "😄" to "happy", "😁" to "beam", "😆" to "laugh",
                    "😅" to "sweat smile", "🤣" to "rofl", "😂" to "joy tears", "🙂" to "slight smile", "🙃" to "upside down",
                    "🫠" to "melting", "😉" to "wink", "😊" to "blush", "😇" to "halo angel", "🥰" to "hearts love",
                    "😍" to "heart eyes", "🤩" to "star struck", "😘" to "kiss", "😗" to "kissing", "☺️" to "relaxed",
                    "😚" to "kiss closed eyes", "😙" to "kiss smile", "🥲" to "tear smile", "😋" to "yum", "😛" to "tongue",
                    "😜" to "wink tongue", "🤪" to "zany", "😝" to "squint tongue", "🤑" to "money", "🤗" to "hug",
                    "🤭" to "hand over mouth", "🫢" to "gasp", "🫣" to "peek", "🤫" to "shush", "🤔" to "think",
                    "🫡" to "salute", "🤐" to "zipper", "🤨" to "raised eyebrow", "😐" to "neutral", "😑" to "expressionless",
                    "😶" to "no mouth", "🫥" to "dotted", "😏" to "smirk", "😒" to "unamused", "🙄" to "eye roll",
                    "😬" to "grimace", "😮‍💨" to "exhale", "🤥" to "liar", "😌" to "relieved", "😔" to "pensive",
                    "😪" to "sleepy", "🤤" to "drool", "😴" to "sleeping", "😷" to "mask", "🤒" to "fever",
                    "🤕" to "bandage", "🤢" to "nausea", "🤮" to "vomit", "🤧" to "sneeze", "🥵" to "hot",
                    "🥶" to "cold", "🥴" to "woozy", "😵" to "dizzy", "🤯" to "mind blown", "🤠" to "cowboy",
                    "🥳" to "party", "🥸" to "disguise", "😎" to "cool sunglasses", "🤓" to "nerd", "🧐" to "monocle",
                    "😕" to "confused", "🫤" to "diagonal", "😟" to "worried", "🙁" to "frown", "😮" to "open mouth",
                    "😯" to "hushed", "😲" to "astonished", "😳" to "flushed", "🥺" to "pleading", "🥹" to "holding tears",
                    "😦" to "frown open", "😧" to "anguished", "😨" to "fearful", "😰" to "anxious", "😥" to "sad relieved",
                    "😢" to "cry", "😭" to "sob loud cry", "😱" to "scream", "😖" to "confounded", "😣" to "persevere",
                    "😞" to "disappointed", "😓" to "downcast", "😩" to "weary", "😫" to "tired", "🥱" to "yawn",
                    "😤" to "triumph", "😡" to "angry rage", "😠" to "mad", "🤬" to "swearing", "😈" to "smiling devil",
                    "👿" to "angry devil", "💀" to "skull", "☠️" to "skull crossbones", "💩" to "poop", "🤡" to "clown",
                    "👻" to "ghost", "👽" to "alien", "👾" to "space invader", "🤖" to "robot", "❤️" to "red heart",
                    "🧡" to "orange heart", "💛" to "yellow heart", "💚" to "green heart", "🩵" to "light blue heart", "💙" to "blue heart",
                    "💜" to "purple heart", "🖤" to "black heart", "🤍" to "white heart", "🤎" to "brown heart", "💔" to "broken heart",
                    "❣️" to "heart exclamation", "💕" to "two hearts", "💞" to "revolving hearts", "💓" to "beating heart", "💗" to "growing heart",
                    "💖" to "sparkling heart", "💘" to "arrow heart", "💝" to "ribbon heart", "🔥" to "fire lit", "✨" to "sparkles",
                    "💯" to "100", "💢" to "anger", "💥" to "boom", "💫" to "dizzy star", "💦" to "sweat drops"
                )
            ),
            EmojiCategory(
                "gestures", "👋", "People & Gestures",
                listOf(
                    "👋" to "wave hello", "🤚" to "raised back hand", "🖐️" to "splayed hand", "✋" to "stop hand", "🖖" to "vulcan",
                    "🫱" to "rightward hand", "🫲" to "leftward hand", "🫳" to "palm down", "🫴" to "palm up", "👌" to "ok",
                    "🤌" to "pinched fingers", "🤏" to "pinching", "✌️" to "peace victory", "🤞" to "crossed fingers", "🫰" to "finger heart",
                    "🤟" to "love you", "🤘" to "rock on", "🤙" to "call me", "👈" to "point left", "👉" to "point right",
                    "👆" to "point up", "🖕" to "middle finger", "👇" to "point down", "☝️" to "index up", "🫵" to "point at you",
                    "👍" to "thumbs up yes", "👎" to "thumbs down no", "✊" to "raised fist", "👊" to "fist bump", "🤛" to "left fist",
                    "🤜" to "right fist", "👏" to "clap applause", "🙌" to "celebrate hands", "🫶" to "heart hands", "👐" to "open hands",
                    "🤲" to "palms up", "🤝" to "handshake deal", "🙏" to "pray please thank you", "✍️" to "writing", "💅" to "nails",
                    "🤳" to "selfie", "💪" to "muscle strong", "🦾" to "mechanical arm", "🦵" to "leg", "🦶" to "foot",
                    "👂" to "ear", "👃" to "nose", "🧠" to "brain", "🫀" to "anatomical heart", "🫁" to "lungs",
                    "🦷" to "tooth", "🦴" to "bone", "👀" to "eyes", "👁️" to "eye", "👅" to "tongue", "👄" to "lips",
                    "👶" to "baby", "🧒" to "child", "👦" to "boy", "👧" to "girl", "🧑" to "person",
                    "👨" to "man", "👩" to "woman", "🧓" to "older person", "👴" to "old man", "👵" to "old woman",
                    "👮" to "police", "🕵️" to "detective", "💂" to "guard", "👷" to "worker", "🤴" to "prince",
                    "👸" to "princess", "👳" to "turban", "🧕" to "headscarf", "🤵" to "tuxedo", "👰" to "bride",
                    "🤰" to "pregnant", "🤱" to "nursing", "👼" to "baby angel", "🎅" to "santa", "🦸" to "superhero",
                    "🧙" to "mage", "🧚" to "fairy", "🧛" to "vampire", "🧜" to "merperson", "🧝" to "elf",
                    "💃" to "woman dancing", "🕺" to "man dancing", "🏃" to "running", "🚶" to "walking", "🧘" to "meditation"
                )
            ),
            EmojiCategory(
                "nature", "🌿", "Animals & Nature",
                listOf(
                    "🐶" to "dog", "🐱" to "cat", "🐭" to "mouse", "🐹" to "hamster", "🐰" to "rabbit",
                    "🦊" to "fox", "🐻" to "bear", "🐼" to "panda", "🐻‍❄️" to "polar bear", "🐨" to "koala",
                    "🐯" to "tiger", "🦁" to "lion ethiopia", "🐮" to "cow", "🐷" to "pig", "🐸" to "frog",
                    "🐵" to "monkey", "🙈" to "see no evil", "🙉" to "hear no evil", "🙊" to "speak no evil", "🐒" to "monkey",
                    "🐔" to "chicken", "🐧" to "penguin", "🐦" to "bird", "🐤" to "chick", "🦆" to "duck",
                    "🦅" to "eagle", "🦉" to "owl", "🦇" to "bat", "🐺" to "wolf", "🐗" to "boar",
                    "🐴" to "horse", "🦄" to "unicorn", "🐝" to "bee honey", "🪱" to "worm", "🐛" to "bug",
                    "🦋" to "butterfly", "🐌" to "snail", "🐞" to "ladybug", "🐜" to "ant", "🐢" to "turtle",
                    "🐍" to "snake", "🦎" to "lizard", "🦖" to "t-rex", "🦕" to "dinosaur", "🐙" to "octopus",
                    "🦑" to "squid", "🦐" to "shrimp", "🦞" to "lobster", "🦀" to "crab", "🐡" to "blowfish",
                    "🐠" to "tropical fish", "🐟" to "fish", "🐬" to "dolphin", "🐳" to "whale", "🦈" to "shark",
                    "🐊" to "crocodile", "🐅" to "tiger", "🐆" to "leopard", "🦓" to "zebra", "🦍" to "gorilla",
                    "🦧" to "orangutan", "🦣" to "mammoth", "🐘" to "elephant", "🦛" to "hippo", "🦏" to "rhino",
                    "🐪" to "camel", "🦒" to "giraffe", "🦘" to "kangaroo", "🦬" to "bison", "🐃" to "buffalo",
                    "🐂" to "ox", "🐄" to "cow", "🐎" to "racehorse", "🐖" to "pig", "🐏" to "ram",
                    "🐑" to "sheep", "🦙" to "llama", "🐐" to "goat", "🦌" to "deer", "🐕" to "dog",
                    "🌵" to "cactus", "🎄" to "christmas tree", "🌲" to "evergreen", "🌳" to "tree", "🌴" to "palm tree",
                    "🌱" to "seedling", "🌿" to "herb leaf", "☘️" to "shamrock", "🍀" to "four leaf clover", "🍁" to "maple leaf",
                    "🍂" to "fallen leaf", "🍃" to "wind leaf", "💐" to "bouquet", "🌷" to "tulip", "🌹" to "rose",
                    "🥀" to "wilted flower", "🌺" to "hibiscus", "🌸" to "cherry blossom", "🌼" to "blossom", "🌻" to "sunflower",
                    "🌞" to "sun face", "🌝" to "full moon face", "🌛" to "quarter moon", "⭐" to "star", "🌟" to "glowing star",
                    "☁️" to "cloud", "⛅" to "partly sunny", "⛈️" to "thunderstorm", "🌤️" to "sun behind cloud", "🌧️" to "rain",
                    "❄️" to "snowflake", "⚡" to "lightning", "🌈" to "rainbow", "🌊" to "ocean wave", "🌍" to "earth africa globe"
                )
            ),
            EmojiCategory(
                "food", "☕", "Food & Drink",
                listOf(
                    "☕" to "coffee buna hot", "🍵" to "tea", "🫖" to "teapot", "🥛" to "milk", "🧃" to "juice box",
                    "🥤" to "cup straw", "🧋" to "bubble tea", "🍺" to "beer", "🍻" to "cheers beers", "🥂" to "champagne glasses",
                    "🍷" to "wine", "🥃" to "tumbler", "🍸" to "cocktail", "🍹" to "tropical drink", "🧊" to "ice",
                    "🍇" to "grapes", "🍈" to "melon", "🍉" to "watermelon", "🍊" to "orange tangerine", "🍋" to "lemon",
                    "🍌" to "banana", "🍍" to "pineapple", "🥭" to "mango", "🍎" to "red apple", "🍏" to "green apple",
                    "🍐" to "pear", "🍑" to "peach", "🍒" to "cherries", "🍓" to "strawberry", "🫐" to "blueberries",
                    "🥝" to "kiwi", "🍅" to "tomato", "🫒" to "olive", "🥥" to "coconut", "🥑" to "avocado",
                    "🍆" to "eggplant", "🥔" to "potato", "🥕" to "carrot", "🌽" to "corn", "🌶️" to "hot pepper berbere",
                    "🫑" to "bell pepper", "🥒" to "cucumber", "🥬" to "leafy green", "🥦" to "broccoli", "🧄" to "garlic",
                    "🧅" to "onion", "🥜" to "peanuts", "🫘" to "beans", "🍞" to "bread", "🥐" to "croissant",
                    "🥖" to "baguette", "🫓" to "flatbread injera", "🥨" to "pretzel", "🥯" to "bagel", "🥞" to "pancakes",
                    "🧇" to "waffle", "🧀" to "cheese", "🍖" to "meat bone", "🍗" to "poultry leg doro", "🥩" to "steak",
                    "🥓" to "bacon", "🍔" to "hamburger", "🍟" to "french fries", "🍕" to "pizza", "🌭" to "hot dog",
                    "🥪" to "sandwich", "🌮" to "taco", "🌯" to "burrito", "🥚" to "egg", "🍳" to "cooking",
                    "🍲" to "pot of food wot", "🥣" to "bowl spoon", "🥗" to "green salad", "🍿" to "popcorn", "🧂" to "salt",
                    "🍚" to "cooked rice", "🍝" to "spaghetti", "🍜" to "steaming bowl", "🍣" to "sushi", "🍤" to "fried shrimp",
                    "🍦" to "ice cream", "🍧" to "shaved ice", "🍨" to "ice cream bowl", "🍩" to "doughnut", "🍪" to "cookie",
                    "🎂" to "birthday cake", "🍰" to "shortcake", "🧁" to "cupcake", "🥧" to "pie", "🍫" to "chocolate",
                    "🍬" to "candy", "🍭" to "lollipop", "🍯" to "honey pot tej"
                )
            ),
            EmojiCategory(
                "travel", "✈️", "Travel & Places",
                listOf(
                    "✈️" to "airplane flight", "🛫" to "departure", "🛬" to "arrival", "🚀" to "rocket", "🛸" to "ufo",
                    "🚁" to "helicopter", "🚗" to "car", "🚕" to "taxi", "🚙" to "suv", "🚌" to "bus",
                    "🚎" to "trolleybus", "🏎️" to "race car", "🚓" to "police car", "🚑" to "ambulance", "🚒" to "fire engine",
                    "🚐" to "minibus", "🛻" to "pickup truck", "🚚" to "delivery truck", "🚛" to "semi truck", "🚜" to "tractor",
                    "🏍️" to "motorcycle", "🛵" to "scooter", "🚲" to "bicycle", "🛴" to "kick scooter", "🚂" to "locomotive",
                    "🚆" to "train", "🚇" to "metro", "🚊" to "tram", "🚉" to "station", "⛽" to "fuel pump",
                    "🚦" to "traffic light", "🚧" to "construction", "⚓" to "anchor", "⛵" to "sailboat", "🚤" to "speedboat",
                    "🛳️" to "passenger ship", "⛴️" to "ferry", "🚢" to "ship", "🏠" to "house home", "🏡" to "house garden",
                    "🏢" to "office building", "🏣" to "post office", "🏥" to "hospital", "🏦" to "bank", "🏨" to "hotel",
                    "🏩" to "love hotel", "🏪" to "convenience store", "🏫" to "school", "🏬" to "department store", "🏭" to "factory",
                    "🏯" to "japanese castle", "🏰" to "castle", "💒" to "wedding", "🗼" to "tokyo tower", "🗽" to "statue liberty",
                    "⛪" to "church", "🕌" to "mosque", "🛕" to "hindu temple", "🕍" to "synagogue", "⛩️" to "shinto shrine",
                    "⛲" to "fountain", "⛺" to "tent camping", "🌁" to "foggy", "🌃" to "night stars", "🏙️" to "cityscape",
                    "🌄" to "sunrise mountains", "🌅" to "sunrise", "🌆" to "city dusk", "🌇" to "sunset", "🌉" to "bridge night",
                    "🏔️" to "snow mountain", "⛰️" to "mountain", "🌋" to "volcano", "🗻" to "mount fuji", "🏕️" to "camping",
                    "🏖️" to "beach umbrella", "🏜️" to "desert", "🏝️" to "desert island", "🏟️" to "stadium", "🏛️" to "classical building"
                )
            ),
            EmojiCategory(
                "activities", "⚽", "Activities & Objects",
                listOf(
                    "⚽" to "soccer football", "🏀" to "basketball", "🏈" to "american football", "⚾" to "baseball", "🥎" to "softball",
                    "🎾" to "tennis", "🏐" to "volleyball", "🏉" to "rugby", "🥏" to "frisbee", "🎱" to "pool 8 ball",
                    "🏓" to "ping pong", "🏸" to "badminton", "🏒" to "ice hockey", "🏑" to "field hockey", "🏏" to "cricket",
                    "⛳" to "golf", "🏹" to "archery", "🎣" to "fishing", "🤿" to "diving", "🥊" to "boxing glove",
                    "🥋" to "martial arts", "🎽" to "running shirt", "🛹" to "skateboard", "🛼" to "roller skate", "⛸️" to "ice skate",
                    "🎿" to "skis", "🏆" to "trophy winner", "🥇" to "gold medal 1st", "🥈" to "silver medal 2nd", "🥉" to "bronze medal 3rd",
                    "🏅" to "sports medal", "🎖️" to "military medal", "🎗️" to "reminder ribbon", "🎫" to "ticket", "🎟️" to "admission tickets",
                    "🎪" to "circus tent", "🎭" to "performing arts", "🎨" to "artist palette", "🎬" to "clapper board", "🎤" to "microphone",
                    "🎧" to "headphones", "🎼" to "musical score", "🎹" to "musical keyboard", "🥁" to "drum kebero", "🎷" to "saxophone",
                    "🎺" to "trumpet", "🎸" to "guitar", "🪕" to "banjo krar", "🎻" to "violin masinko", "🎲" to "game die",
                    "♟️" to "chess pawn", "🎯" to "bullseye target", "🎳" to "bowling", "🎮" to "video game controller", "🕹️" to "joystick",
                    "📱" to "mobile phone", "💻" to "laptop computer", "🖥️" to "desktop computer", "⌨️" to "keyboard", "🖨️" to "printer",
                    "📷" to "camera", "📸" to "camera flash", "📹" to "video camera", "🎥" to "movie camera", "📺" to "television",
                    "📻" to "radio", "⏰" to "alarm clock", "⌚" to "watch", "💡" to "light bulb idea", "🔦" to "flashlight",
                    "🔋" to "battery", "🔌" to "electric plug", "💰" to "money bag", "💵" to "dollar banknote", "💳" to "credit card",
                    "💎" to "gem stone diamond", "⚖️" to "balance scale", "🔧" to "wrench", "🔨" to "hammer", "⚙️" to "gear settings",
                    "🔒" to "locked", "🔓" to "unlocked", "🔑" to "key", "🗝️" to "old key", "📦" to "package box",
                    "✉️" to "envelope email", "📝" to "memo note", "📅" to "calendar", "📊" to "bar chart", "📚" to "books",
                    "📖" to "open book", "🔖" to "bookmark", "🎓" to "graduation cap", "🎁" to "wrapped gift", "🎈" to "balloon"
                )
            ),
            EmojiCategory(
                "symbols", "🔣", "Symbols",
                listOf(
                    "✅" to "check mark done", "☑️" to "check box", "✔️" to "check", "❌" to "cross mark cancel", "❎" to "cross button",
                    "➕" to "plus", "➖" to "minus", "➗" to "divide", "✖️" to "multiply", "♾️" to "infinity",
                    "‼️" to "double exclamation", "⁉️" to "exclamation question", "❓" to "question", "❔" to "white question", "❕" to "white exclamation",
                    "❗" to "exclamation", "〰️" to "wavy dash", "💱" to "currency exchange", "💲" to "dollar sign", "⚕️" to "medical",
                    "♻️" to "recycle", "⚜️" to "fleur de lis", "🔱" to "trident", "📛" to "name badge", "🔰" to "beginner",
                    "⭕" to "hollow red circle", "✳️" to "eight spoked asterisk", "✴️" to "eight pointed star", "❇️" to "sparkle", "⚠️" to "warning",
                    "🚸" to "children crossing", "⛔" to "no entry", "🚫" to "prohibited", "🚳" to "no bicycles", "🚭" to "no smoking",
                    "🚯" to "no littering", "🚱" to "non potable water", "🚷" to "no pedestrians", "📵" to "no mobile phones", "🔞" to "no one under 18",
                    "☢️" to "radioactive", "☣️" to "biohazard", "⬆️" to "up arrow", "↗️" to "up right arrow", "➡️" to "right arrow",
                    "↘️" to "down right arrow", "⬇️" to "down arrow", "↙️" to "down left arrow", "⬅️" to "left arrow", "↖️" to "up left arrow",
                    "↕️" to "up down arrow", "↔️" to "left right arrow", "🔄" to "counterclockwise arrows", "🔃" to "clockwise arrows", "🔙" to "back arrow",
                    "🔚" to "end arrow", "🔛" to "on arrow", "🔜" to "soon arrow", "🔝" to "top arrow", "✝️" to "latin cross",
                    "☦️" to "orthodox cross ethiopia", "☪️" to "star crescent", "☮️" to "peace symbol", "☯️" to "yin yang", "▶️" to "play",
                    "⏸️" to "pause", "⏹️" to "stop", "⏺️" to "record", "⏭️" to "next track", "⏮️" to "previous track",
                    "🔀" to "shuffle", "🔁" to "repeat", "🔂" to "repeat single", "🔊" to "speaker high volume", "🔇" to "muted speaker",
                    "🔔" to "bell notification", "🔕" to "bell slash", "🎵" to "musical note", "🎶" to "musical notes", "💬" to "speech balloon",
                    "💭" to "thought balloon", "🗨️" to "left speech bubble", "🗯️" to "right anger bubble", "♠️" to "spade", "♣️" to "club",
                    "♥️" to "heart suit", "♦️" to "diamond suit", "🔴" to "red circle", "🟠" to "orange circle", "🟡" to "yellow circle",
                    "🟢" to "green circle", "🔵" to "blue circle", "🟣" to "purple circle", "⚫" to "black circle", "⚪" to "white circle"
                )
            ),
            EmojiCategory(
                "flags", "🇪🇹", "All Country Flags",
                allCountryFlags
            )
        )
    }
}
