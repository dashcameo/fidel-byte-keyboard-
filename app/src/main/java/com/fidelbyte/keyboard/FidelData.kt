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

    // 22 Chromatic Themes — Default is Cool Light Blue (#38BDF8) on OLED Pitch
    val themes: List<KeyboardTheme> = listOf(
        KeyboardTheme("oled_blue", "OLED Pitch", "#0D0F14", "#1B1F27", "#242A35", "#F8FAFC", "#94A3B8", "#38BDF8", "#0B1120", "#2A3241"),
        KeyboardTheme("axum_bronze", "Axum Bronze", "#17120E", "#261E18", "#362B22", "#FEF3C7", "#D6C5B3", "#F59E0B", "#17120E", "#4A3B30"),
        KeyboardTheme("indigo_ink", "Indigo Ink", "#111326", "#1D2142", "#282E59", "#EEF2FF", "#A5B4FC", "#60A5FA", "#0F172A", "#3730A3"),
        KeyboardTheme("rift_sunset", "Rift Sunset", "#191012", "#2B1B1F", "#3D262C", "#FFE4E6", "#FDA4AF", "#FB7185", "#191012", "#52323A"),
        KeyboardTheme("sky_cloud", "Sky Cloud", "#E2E8F0", "#FFFFFF", "#CBD5E1", "#0F172A", "#475569", "#0284C7", "#FFFFFF", "#94A3B8"),
        KeyboardTheme("lavender_mist", "Lavender Mist", "#EDE9FE", "#FFFFFF", "#DDD6FE", "#2E1065", "#6D28D9", "#7C3AED", "#FFFFFF", "#C4B5FD"),
        KeyboardTheme("cyber_lime", "Cyber Lime", "#0B140E", "#142419", "#1E3625", "#ECFDF5", "#86EFAC", "#4ADE80", "#0B140E", "#284732"),
        KeyboardTheme("parchment", "Parchment", "#F5EFE6", "#FFFDF9", "#E6DCCD", "#292524", "#78716C", "#B45309", "#FFFFFF", "#D6C7B2"),
        KeyboardTheme("arctic_ice", "Arctic Ice", "#0F172A", "#1E293B", "#334155", "#F8FAFC", "#94A3B8", "#7DD3FC", "#0F172A", "#38BDF8"),
        KeyboardTheme("abyssal_cyan", "Abyssal Cyan", "#081217", "#11222B", "#18313E", "#ECFEFF", "#7DD3FC", "#22D3EE", "#081217", "#1E3A4A"),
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
        GeezFontOption("noto_sans", "Noto Sans Ethiopic", "Modern Sans", "ሰላም ኢትዮጵያ • ሀ ሁ ሂ ሃ ሄ ህ ሆ", "fonts/NotoSansEthiopic.ttf"),
        GeezFontOption("menbere", "Menbere Ethiopic", "New Display", "መንበረ ፊደል • አዲስ ዘመናዊ ቅርጽ", "fonts/Menbere.ttf"),
        GeezFontOption("noto_looped", "Noto Looped Ethiopic", "New Calligraphic", "የተጠቃለለ ፊደል • ውብ አጻጻፍ", "fonts/NotoLoopedEthiopic.ttf"),
        GeezFontOption("compact", "Abyssinia Compact", "Sleek Narrow", "አዳማ • አዲስ አበባ • ኢትዮጵያ", null)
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

    val symbolRowsPage1 = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
        listOf("@", "#", "$", "%", "&", "-", "+", "(", ")", "/"),
        listOf("*", "\"", "'", ":", ";", "!", "?")
    )

    val symbolRowsPage2 = listOf(
        listOf("፩", "፪", "፫", "፬", "፭", "፮", "፯", "፰", "፱", "፲"),
        listOf("፳", "፴", "፵", "፶", "፷", "፸", "፹", "፺", "፻", "፼"),
        listOf("።", "፣", "፤", "፥", "፦", "፧", "፨")
    )

    val symbolAlts: Map<String, List<String>> = mapOf(
        "1" to listOf("፩", "¹", "½", "⅓"),
        "2" to listOf("፪", "²", "⅔"),
        "3" to listOf("፫", "³", "¾"),
        "4" to listOf("፬", "⁴"),
        "5" to listOf("፭", "⁵"),
        "6" to listOf("፮", "⁶"),
        "7" to listOf("፯", "⁷"),
        "8" to listOf("፰", "⁸"),
        "9" to listOf("፱", "⁹"),
        "0" to listOf("፲", "⁰", "°"),
        "$" to listOf("€", "£", "¥", "₿", "ብር"),
        "-" to listOf("–", "—", "_", "•", "·"),
        "." to listOf("።", "…", "!", "?"),
        "," to listOf("፣", ";", ":", "፤"),
        "?" to listOf("¿", "፧"),
        "!" to listOf("¡", "‼")
    )

    val amharicWords = listOf(
        "ሰላም", "ሀዋሳ", "ህዝብ", "ሀገር", "ኢትዮጵያ", "አዲስ", "አበባ", "አዳማ", "እንዴት", "ነህ", "ነሽ", "ናችሁ",
        "ደህና", "እግዚአብሔር", "ይመስገን", "አመሰግናለሁ", "እባክህ", "እባክሽ", "ይቅርታ", "መልካም", "ቀን", "ሌሊት",
        "ጠዋት", "ምሽት", "ዛሬ", "ነገ", "ትናንት", "አሁን", "ሁልጊዜ", "በጣም", "ጥሩ", "ቆንጆ", "ፍቅር", "ቤተሰብ",
        "እናት", "አባት", "ወንድም", "እህት", "ልጅ", "ጓደኛ", "ሰው", "ስራ", "ትምህርት", "ቤት", "መጽሐፍ", "ቋንቋ",
        "አማርኛ", "ግዕዝ", "ፊደል", "ታሪክ", "ባህል", "ሙዚቃ", "ቡና", "እንጀራ", "ውሃ", "ምግብ", "ገንዘብ", "ብር",
        "ስልክ", "መልእክት", "ጊዜ", "ዓመት", "ወር", "ሳምንት", "ሰዓት", "ቦታ", "መንገድ", "ከተማ", "ዓለም", "ህይወት",
        "ተስፋ", "እውነት", "ሰማይ", "ምድር", "ፀሐይ", "ጨረቃ", "ኮከብ", "ዝናብ", "ንፋስ", "ተራራ", "ወንዝ", "ሐይቅ",
        "መጣ", "ሄደ", "አለ", "ነበር", "ይሆናል", "ፈለገ", "ወደደ", "አወቀ", "ሰማ", "አየ", "ተናገረ", "ጻፈ", "አነበበ",
        "ሀረር", "ህብረት", "ህይወት", "ሀሳብ", "ሀብት", "ሀይል", "እሺ", "አዎ", "አይ", "ባሌ", "ሮቤ"
    )

    val englishWords = listOf(
        "i", "the", "and", "you", "that", "was", "for", "are", "with", "his", "they", "this", "have",
        "from", "one", "had", "word", "but", "not", "what", "all", "were", "when", "your", "can",
        "said", "there", "use", "each", "which", "she", "how", "their", "will", "other", "about",
        "out", "many", "then", "them", "these", "some", "her", "would", "make", "like", "him",
        "into", "time", "has", "look", "two", "more", "write", "see", "number", "way", "could",
        "people", "than", "first", "water", "been", "call", "who", "now", "find", "long", "down",
        "day", "did", "get", "come", "made", "may", "part", "hello", "thanks", "thank", "please",
        "good", "morning", "night", "today", "tomorrow", "love", "family", "friend", "work", "home",
        "phone", "message", "keyboard", "elephant", "Ethiopia", "Addis", "Adama", "FidelByte"
    )

    val allCountryFlags: List<Pair<String, String>> by lazy {
        val codes = listOf(
            "ET" to "Ethiopia", "ER" to "Eritrea", "DJ" to "Djibouti", "SO" to "Somalia", "KE" to "Kenya",
            "SD" to "Sudan", "SS" to "South Sudan", "UG" to "Uganda", "TZ" to "Tanzania", "RW" to "Rwanda",
            "BI" to "Burundi", "EG" to "Egypt", "LY" to "Libya", "TN" to "Tunisia", "DZ" to "Algeria",
            "MA" to "Morocco", "NG" to "Nigeria", "GH" to "Ghana", "ZA" to "South Africa", "SN" to "Senegal",
            "US" to "United States", "CA" to "Canada", "MX" to "Mexico", "BR" to "Brazil", "AR" to "Argentina",
            "GB" to "United Kingdom", "IE" to "Ireland", "FR" to "France", "DE" to "Germany", "IT" to "Italy",
            "ES" to "Spain", "PT" to "Portugal", "NL" to "Netherlands", "BE" to "Belgium", "CH" to "Switzerland",
            "AT" to "Austria", "SE" to "Sweden", "NO" to "Norway", "DK" to "Denmark", "FI" to "Finland",
            "TR" to "Turkey", "SA" to "Saudi Arabia", "AE" to "UAE", "QA" to "Qatar", "KW" to "Kuwait",
            "IN" to "India", "CN" to "China", "JP" to "Japan", "KR" to "South Korea", "AU" to "Australia",
            "NZ" to "New Zealand", "RU" to "Russia", "UA" to "Ukraine", "PL" to "Poland", "GR" to "Greece",
            "IL" to "Israel", "PK" to "Pakistan", "ID" to "Indonesia", "PH" to "Philippines", "EU" to "Europe",
            "UN" to "United Nations"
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
                    "💀" to "skull", "🥺" to "pleading", "🫠" to "melting", "😀" to "grin", "😃" to "smile",
                    "😄" to "happy", "😁" to "beam", "😆" to "laugh", "😅" to "sweat smile", "🤣" to "rofl",
                    "😂" to "joy tears", "🙂" to "slight smile", "😉" to "wink", "😊" to "blush", "😇" to "halo angel",
                    "🥰" to "hearts love", "😍" to "heart eyes", "🤩" to "star struck", "😘" to "kiss", "😋" to "yum",
                    "😜" to "wink tongue", "🤪" to "zany", "🤗" to "hug", "🤔" to "think", "😎" to "cool",
                    "😭" to "sob cry", "😡" to "angry", "👻" to "ghost", "❤️" to "red heart", "🩵" to "light blue heart",
                    "🔥" to "fire lit", "✨" to "sparkles", "💯" to "100"
                )
            ),
            EmojiCategory(
                "gestures", "👋", "People & Gestures",
                listOf(
                    "👋" to "wave hello", "👍" to "thumbs up yes", "👎" to "thumbs down no", "👌" to "ok",
                    "✌️" to "peace", "🤞" to "crossed fingers", "👏" to "clap applause", "🙌" to "celebrate",
                    "🤝" to "handshake deal", "🙏" to "pray please thank you", "💪" to "muscle strong", "👀" to "eyes"
                )
            ),
            EmojiCategory(
                "nature", "🌿", "Animals & Nature",
                listOf(
                    "🌿" to "herb leaf", "🌻" to "sunflower adey", "🌹" to "rose", "🌳" to "tree", "🦁" to "lion ethiopia",
                    "🐘" to "elephant", "🐶" to "dog", "🐱" to "cat", "☀️" to "sun", "🌙" to "moon", "⭐" to "star",
                    "🌧️" to "rain", "🌍" to "earth africa"
                )
            ),
            EmojiCategory(
                "food", "☕", "Food & Drink",
                listOf(
                    "☕" to "coffee buna", "🍵" to "tea", "🫓" to "injera flatbread", "🍞" to "bread",
                    "🍲" to "wot stew", "🌶️" to "berbere pepper", "🍎" to "apple", "🍌" to "banana", "🍯" to "honey tej"
                )
            ),
            EmojiCategory(
                "travel", "✈️", "Travel & Places",
                listOf(
                    "✈️" to "airplane flight", "🚗" to "car", "🚌" to "bus", "🏠" to "home house",
                    "🏢" to "office", "⛪" to "church", "🕌" to "mosque", "⛰️" to "mountain"
                )
            ),
            EmojiCategory(
                "activities", "⚽", "Activities & Objects",
                listOf(
                    "⚽" to "soccer football", "🏀" to "basketball", "🏆" to "trophy", "🎵" to "music",
                    "🎧" to "headphones", "📱" to "phone", "💻" to "laptop", "⚙️" to "settings", "💡" to "idea"
                )
            ),
            EmojiCategory(
                "symbols", "🔣", "Symbols",
                listOf(
                    "✅" to "check done", "❌" to "cross cancel", "⚠️" to "warning", "➕" to "plus", "➖" to "minus",
                    "✝️" to "cross", "☦️" to "orthodox cross", "☪️" to "crescent", "➡️" to "right arrow", "⬅️" to "left arrow"
                )
            ),
            EmojiCategory("flags", "🇪🇹", "Flags", allCountryFlags)
        )
    }
}
