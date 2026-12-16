package com.fidelbyte.keyboard

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

class FidelByteIMEService : InputMethodService() {

    private enum class TopMode {
        TOOLBAR,
        PREDICTIONS,
        FIDEL_STRIP
    }

    private enum class DrawerMode {
        NONE,
        MORE_PREDS,
        EMOJI,
        TYPOGRAPHY,
        THEMES,
        SETTINGS
    }

    private data class ThemePalette(
        val appBg: String,
        val kbBg: String,
        val keyBg: String,
        val fnBg: String,
        val border: String,
        val keyText: String,
        val accent: String,
        val accentText: String = "#0D0F14"
    )

    private data class EmojiItem(
        val glyph: String,
        val category: String,
        val keywords: String
    )

    private data class FontItem(
        val id: String,
        val displayName: String,
        val fileName: String
    )

    private lateinit var prefs: SharedPreferences
    private var audioManager: AudioManager? = null

    private var isAmharic = true
    private var isShift = false
    private var isSymbols = false
    private var isSadisMode = true
    private var activeFamilyKey = "ሀ"
    private var activeVowelOrder = 5

    private var topMode = TopMode.TOOLBAR
    private var drawerMode = DrawerMode.NONE

    // Persistent FidelByte Control Core settings
    private var keySoundEnabled = true
    private var vibrationEnabled = true
    private var keyPreviewEnabled = true
    private var keyBordersEnabled = true
    private var autoCapsEnabled = true
    private var doubleSpacePeriodEnabled = true
    private var smartUrlGoEnabled = true
    private var guardSendKeyEnabled = false

    private var selectedFont = "Noto Sans Ethiopic"
    private var selectedTheme = "OLED Pitch"
    private var currentTypeface: Typeface = Typeface.DEFAULT_BOLD

    private var selectedEmojiCategory = "All"
    private var emojiSearchQuery = ""
    private var fontSearchQuery = ""
    private var pendingSendConfirm = false
    private val learnedWords = mutableSetOf<String>()

    private lateinit var rootLayout: LinearLayout
    private lateinit var topStripContainer: LinearLayout
    private lateinit var drawerContainer: LinearLayout
    private lateinit var keyboardRowsContainer: LinearLayout
    private var activePopup: PopupWindow? = null

    private val repeatHandler = Handler(Looper.getMainLooper())
    private var isDeleting = false
    private var lastSpaceTapTime = 0L

    private val themes: Map<String, ThemePalette> = mapOf(
        "OLED Pitch" to ThemePalette("#090A0E", "#0D0F14", "#1E222D", "#232834", "#2F3749", "#FFFFFF", "#FACC15"),
        "Axum Bronze" to ThemePalette("#120D0A", "#1A130F", "#2A1F18", "#34261E", "#4A362B", "#FFFBEB", "#F59E0B"),
        "Indigo Ink" to ThemePalette("#0B0E1A", "#11162B", "#1D2542", "#253054", "#354475", "#F8FAFC", "#818CF8"),
        "Rift Sunset" to ThemePalette("#160B0D", "#211114", "#331A1F", "#422229", "#5C2E38", "#FFF1F2", "#FB7185"),
        "Sky Cloud" to ThemePalette("#E2E8F0", "#CBD5E1", "#F8FAFC", "#E2E8F0", "#94A3B8", "#0F172A", "#0284C7", "#FFFFFF"),
        "Lavender Mist" to ThemePalette("#EDE9FE", "#DDD6FE", "#F5F3FF", "#EDE9FE", "#A78BFA", "#1E1B4B", "#7C3AED", "#FFFFFF"),
        "Cyber Lime" to ThemePalette("#07120C", "#0C1D14", "#152E21", "#1B3B2B", "#29573F", "#F0FDF4", "#4ADE80"),
        "Parchment" to ThemePalette("#EFE6D5", "#E4D7C1", "#FAF5EB", "#EFE6D5", "#C2B299", "#1C1917", "#B45309", "#FFFFFF")
    )

    private val fidelFamilies: Map<String, List<String>> = mapOf(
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

    private val homophoneGroups: Map<String, List<String>> = mapOf(
        "ሀ" to listOf("ሀ", "ሐ", "ኀ"),
        "ሰ" to listOf("ሰ", "ሠ"),
        "በ" to listOf("በ", "ቨ"),
        "አ" to listOf("አ", "ዐ"),
        "ከ" to listOf("ከ", "ኸ"),
        "ዘ" to listOf("ዘ", "ዠ"),
        "ጠ" to listOf("ጠ", "ጨ"),
        "ጸ" to listOf("ጸ", "ፀ")
    )

    private val cornerBadges: Map<String, String> = mapOf(
        "ሀ" to "ሐ•ኀ",
        "ሰ" to "ሥ",
        "በ" to "ቭ",
        "አ" to "ዕ",
        "ከ" to "ኽ",
        "ዘ" to "ዥ",
        "ጠ" to "ጭ",
        "ጸ" to "ፅ"
    )

    private val amharicGrid = listOf(
        listOf("ሀ", "ለ", "መ", "ረ", "ሰ", "ሸ", "ቀ", "በ", "ተ", "ቸ"),
        listOf("ነ", "ኘ", "አ", "ከ", "ወ", "ዘ", "የ", "ደ", "ጀ"),
        listOf("ገ", "ጠ", "ጰ", "ጸ", "ፈ", "ፐ")
    )

    private val englishRows = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
        listOf("z", "x", "c", "v", "b", "n", "m")
    )

    private val symbolRows = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
        listOf("፩", "፪", "፫", "፬", "፭", "፮", "፯", "፰", "፱", "፲"),
        listOf("@", "#", "ብር", "፡", "።", "፣", "፤", "!", "?")
    )

    private val englishDictionary = listOf(
        "i", "the", "and", "to", "of", "a", "in", "is", "it", "you",
        "that", "he", "was", "for", "on", "are", "as", "with", "his", "they",
        "at", "be", "this", "have", "from", "or", "one", "had", "by", "word",
        "but", "not", "what", "all", "were", "we", "when", "your", "can", "said",
        "there", "use", "an", "each", "which", "she", "do", "how", "their", "if",
        "will", "up", "other", "about", "out", "many", "then", "them", "these", "so",
        "some", "her", "would", "make", "like", "him", "into", "time", "has", "look",
        "two", "more", "write", "go", "see", "number", "no", "way", "could", "people",
        "my", "than", "first", "water", "been", "call", "who", "oil", "its", "now",
        "find", "long", "down", "day", "did", "get", "come", "made", "may", "part",
        "hello", "elephant", "ethiopia", "hawassa", "bale", "robe", "fidelbyte", "keyboard",
        "message", "please", "thank", "thanks", "morning", "evening", "friend", "family"
    )

    private val amharicDictionary = listOf(
        "ሰላም", "ሀዋሳ", "ህዝብ", "ሀገር", "እንዴት", "አመሰግናለሁ", "እሺ", "አዎ", "አይ",
        "መልካም", "ኢትዮጵያ", "አዲስ", "አበባ", "ሮቤ", "ባሌ"
    )

    private val emojiCatalog = listOf(
        EmojiItem("💀", "Smileys", "skull skeleton dead dark"),
        EmojiItem("🥺", "Smileys", "pleading cute sad eyes"),
        EmojiItem("👻", "Smileys", "ghost halloween boo"),
        EmojiItem("😀", "Smileys", "grinning smile happy face"),
        EmojiItem("😃", "Smileys", "smiley big smile joy"),
        EmojiItem("😄", "Smileys", "smile eyes happy laugh"),
        EmojiItem("😁", "Smileys", "beaming grin teeth smile"),
        EmojiItem("😆", "Smileys", "squinting laugh lol"),
        EmojiItem("😅", "Smileys", "sweat smile nervous laugh"),
        EmojiItem("😂", "Smileys", "joy tears laugh crying laughing"),
        EmojiItem("🤣", "Smileys", "rofl rolling laughing floor"),
        EmojiItem("😊", "Smileys", "blush happy warm smile"),
        EmojiItem("😇", "Smileys", "angel halo innocent"),
        EmojiItem("🥰", "Smileys", "love hearts affection"),
        EmojiItem("😍", "Smileys", "heart eyes love crush"),
        EmojiItem("🤩", "Smileys", "star struck excited amazed"),
        EmojiItem("😘", "Smileys", "kiss heart blowing kiss"),
        EmojiItem("😋", "Smileys", "yum delicious food savoring"),
        EmojiItem("😛", "Smileys", "tongue playful tease"),
        EmojiItem("😜", "Smileys", "wink tongue joke playful"),
        EmojiItem("🤪", "Smileys", "zany crazy wild silly"),
        EmojiItem("🤑", "Smileys", "money dollar rich"),
        EmojiItem("🤗", "Smileys", "hug hugging warm"),
        EmojiItem("🤭", "Smileys", "giggle hand over mouth"),
        EmojiItem("🤫", "Smileys", "shh quiet secret"),
        EmojiItem("🤔", "Smileys", "thinking hmm wonder"),
        EmojiItem("👋", "Gestures", "wave hand hello bye"),
        EmojiItem("👍", "Gestures", "thumbs up ok good yes"),
        EmojiItem("👏", "Gestures", "clap applause bravo"),
        EmojiItem("🙏", "Gestures", "pray please thanks hands"),
        EmojiItem("🤝", "Gestures", "handshake deal partnership"),
        EmojiItem("🌿", "Nature", "herb leaf plant green nature"),
        EmojiItem("🌻", "Nature", "sunflower yellow flower adey"),
        EmojiItem("🌳", "Nature", "tree forest nature"),
        EmojiItem("☀️", "Nature", "sun sunny bright"),
        EmojiItem("☕", "Food", "coffee buna cup drink warm"),
        EmojiItem("🍞", "Food", "bread injera food bakery"),
        EmojiItem("🍎", "Food", "apple fruit healthy"),
        EmojiItem("✈️", "Travel", "airplane flight travel trip"),
        EmojiItem("🚗", "Travel", "car drive road transport"),
        EmojiItem("⚽", "Activities", "soccer football ball sport"),
        EmojiItem("🎵", "Activities", "music note song audio"),
        EmojiItem("🔥", "Activities", "fire flame hot lit"),
        EmojiItem("✨", "Activities", "sparkles shine stars magic"),
        EmojiItem("💛", "Activities", "yellow heart gold love"),
        EmojiItem("🇪🇹", "Flags", "ethiopia flag nation africa"),
        EmojiItem("🇺🇸", "Flags", "usa united states flag"),
        EmojiItem("🇬🇧", "Flags", "uk britain flag")
    )

    private val emojiCategories = listOf(
        "All" to "All",
        "Smileys" to "😀",
        "Gestures" to "👋",
        "Nature" to "🌿",
        "Food" to "☕",
        "Travel" to "✈️",
        "Activities" to "⚽",
        "Flags" to "🇪🇹"
    )

    private val typographyOptions = listOf(
        Triple("Noto Sans Ethiopic", "Modern Sans", "ሰላም ኢትዮጵያ • ሀ ሁ ሂ ሃ ሄ ህ ሆ"),
        Triple("Menbere Ethiopic", "New Display", "መንበረ ፊደል • አዲስ ዘመናዊ ቅርጽ"),
        Triple("Noto Looped Ethiopic", "New Calligraphic", "የተጠቃለለ ፊደል • ውብ አጻጻፍ")
    )

    private val themeOrder = listOf(
        "OLED Pitch", "Axum Bronze",
        "Indigo Ink", "Rift Sunset",
        "Sky Cloud", "Lavender Mist",
        "Cyber Lime", "Parchment"
    )

    private fun currentPalette(): ThemePalette = themes[selectedTheme] ?: themes.getValue("OLED Pitch")

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences("fidelbyte_prefs", Context.MODE_PRIVATE)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        loadPreferences()
        resolveTypeface()
    }

    override fun onCreateInputView(): View {
        val pal = currentPalette()
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(pal.kbBg))
            setPadding(dp(6), dp(7), dp(6), dp(50))
        }

        topStripContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(42)
            )
        }
        rootLayout.addView(topStripContainer)

        drawerContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
                bottomMargin = dp(4)
            }
        }
        rootLayout.addView(drawerContainer)

        keyboardRowsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        rootLayout.addView(keyboardRowsContainer)

        renderAll()
        return rootLayout
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        dismissPopup()
        drawerMode = DrawerMode.NONE
        pendingSendConfirm = false
        updateAutoCapsIfNeeded()
        renderAll()
    }

    private fun loadPreferences() {
        keySoundEnabled = prefs.getBoolean("key_sound", true)
        vibrationEnabled = prefs.getBoolean("vibration", true)
        keyPreviewEnabled = prefs.getBoolean("key_preview", true)
        keyBordersEnabled = prefs.getBoolean("key_borders", true)
        autoCapsEnabled = prefs.getBoolean("auto_caps", true)
        doubleSpacePeriodEnabled = prefs.getBoolean("double_space_period", true)
        smartUrlGoEnabled = prefs.getBoolean("smart_url_go", true)
        guardSendKeyEnabled = prefs.getBoolean("guard_send_key", false)
        selectedFont = prefs.getString("selected_font", "Noto Sans Ethiopic") ?: "Noto Sans Ethiopic"
        selectedTheme = prefs.getString("selected_theme", "OLED Pitch") ?: "OLED Pitch"
        learnedWords.clear()
        prefs.getStringSet("learned_words", emptySet())?.let { learnedWords.addAll(it) }
    }

    private fun saveBooleanPref(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    // ───────────────────────────────────────────────
    // Dynamic Font Loading
    // ───────────────────────────────────────────────

    private fun getAllEthiopicFonts(): List<FontItem> {
        val assetFiles = try {
            assets.list("fonts")?.toList() ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }

        val items = assetFiles
            .filter { it.endsWith(".ttf", true) || it.endsWith(".otf", true) }
            .sorted()
            .map { file ->
                val cleanName = file
                    .substringBeforeLast(".")
                    .replace("-Regular", "", ignoreCase = true)
                    .replace("[wdth,wght]", "")
                    .replace("[wght]", "")
                    .replace("_", " ")
                    .replace("-", " ")
                    .replace(Regex("([a-z])([A-Z])"), "$1 $2")
                    .trim()
                FontItem(id = file, displayName = cleanName, fileName = file)
            }

        return items.ifEmpty {
            listOf(FontItem("default", "Default System Ethiopic", ""))
        }
    }

    private fun loadTypefaceForFile(fileName: String): Typeface {
        if (fileName.isEmpty()) return Typeface.DEFAULT_BOLD
        return try {
            Typeface.createFromAsset(assets, "fonts/$fileName")
        } catch (_: Exception) {
            Typeface.DEFAULT_BOLD
        }
    }

    private fun resolveTypeface() {
        val fileName = when (selectedFont) {
            "Noto Sans Ethiopic" -> "NotoSansEthiopic.ttf"
            "Menbere Ethiopic" -> "Menbere.ttf"
            "Noto Looped Ethiopic" -> "NotoLoopedEthiopic.ttf"
            else -> selectedFont   // treat as filename when dynamic
        }
        currentTypeface = loadTypefaceForFile(fileName)
    }

    // ───────────────────────────────────────────────

    private fun renderAll() {
        dismissPopup()
        val pal = currentPalette()
        rootLayout.setBackgroundColor(Color.parseColor(pal.kbBg))
        topStripContainer.removeAllViews()
        drawerContainer.removeAllViews()
        keyboardRowsContainer.removeAllViews()

        renderTopStrip(pal)
        renderDrawerIfOpen(pal)

        if (drawerMode == DrawerMode.NONE || drawerMode == DrawerMode.MORE_PREDS) {
            if (isAmharic && !isSymbols) {
                renderAmharicKeys(pal)
            } else {
                renderLatinOrSymbolKeys(pal)
            }
            renderBottomRow(pal)
        }
    }

    // --- TOP STRIP ---
    private fun renderTopStrip(pal: ThemePalette) {
        when (topMode) {
            TopMode.TOOLBAR -> {
                topStripContainer.addView(createToolbarIconBtn("☺", pal, drawerMode == DrawerMode.EMOJI) {
                    drawerMode = if (drawerMode == DrawerMode.EMOJI) DrawerMode.NONE else DrawerMode.EMOJI
                    renderAll()
                })
                topStripContainer.addView(createToolbarIconBtn("ፊ", pal, drawerMode == DrawerMode.TYPOGRAPHY) {
                    drawerMode = if (drawerMode == DrawerMode.TYPOGRAPHY) DrawerMode.NONE else DrawerMode.TYPOGRAPHY
                    renderAll()
                })
                topStripContainer.addView(createModePill("ሀለመ", !isSadisMode, pal) {
                    isSadisMode = false
                    activeVowelOrder = 0
                    renderAll()
                })
                topStripContainer.addView(createModePill("ሳድስ", isSadisMode, pal) {
                    isSadisMode = true
                    activeVowelOrder = 5
                    renderAll()
                })
                topStripContainer.addView(createCircleActionBtn(">", pal.fnBg, pal.accent, pal) {
                    topMode = TopMode.PREDICTIONS
                    renderAll()
                })
                topStripContainer.addView(createToolbarIconBtn("🎨", pal, drawerMode == DrawerMode.THEMES) {
                    drawerMode = if (drawerMode == DrawerMode.THEMES) DrawerMode.NONE else DrawerMode.THEMES
                    renderAll()
                })
                topStripContainer.addView(createToolbarIconBtn("⊞", pal, false) {
                    drawerMode = DrawerMode.NONE
                    topMode = TopMode.FIDEL_STRIP
                    renderAll()
                })
                topStripContainer.addView(createToolbarIconBtn("⚙", pal, drawerMode == DrawerMode.SETTINGS) {
                    drawerMode = if (drawerMode == DrawerMode.SETTINGS) DrawerMode.NONE else DrawerMode.SETTINGS
                    renderAll()
                })
            }

            TopMode.PREDICTIONS -> {
                val backBtn = TextView(this).apply {
                    text = "<"
                    textSize = 18f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.parseColor(pal.keyText))
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(dp(40), LinearLayout.LayoutParams.MATCH_PARENT)
                    setOnClickListener {
                        feedback(it)
                        topMode = TopMode.TOOLBAR
                        if (drawerMode == DrawerMode.MORE_PREDS) drawerMode = DrawerMode.NONE
                        renderAll()
                    }
                }
                topStripContainer.addView(backBtn)

                val preds = computePredictions(9)
                for (i in 0 until 3) {
                    val word = preds.getOrElse(i) { "" }
                    val slot = TextView(this).apply {
                        text = word
                        textSize = 15f
                        typeface = if (isAmharic && !isSymbols) currentTypeface else Typeface.DEFAULT
                        setTextColor(Color.parseColor(pal.keyText))
                        gravity = Gravity.CENTER
                        maxLines = 1
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                        setOnClickListener {
                            feedback(it)
                            if (word.isNotEmpty()) {
                                replaceCurrentPrefixWith("$word ")
                                drawerMode = DrawerMode.NONE
                                updateAutoCapsIfNeeded()
                                renderAll()
                            }
                        }
                    }
                    topStripContainer.addView(slot)

                    if (i < 2) {
                        val divider = View(this).apply {
                            setBackgroundColor(Color.parseColor(pal.border))
                            layoutParams = LinearLayout.LayoutParams(dp(1), dp(22)).apply {
                                gravity = Gravity.CENTER_VERTICAL
                            }
                        }
                        topStripContainer.addView(divider)
                    }
                }

                val moreBtn = TextView(this).apply {
                    text = "•••"
                    textSize = 14f
                    setTextColor(Color.parseColor(pal.accent))
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(dp(44), LinearLayout.LayoutParams.MATCH_PARENT)
                    setOnClickListener {
                        feedback(it)
                        drawerMode = if (drawerMode == DrawerMode.MORE_PREDS) DrawerMode.NONE else DrawerMode.MORE_PREDS
                        renderAll()
                    }
                }
                topStripContainer.addView(moreBtn)
            }

            TopMode.FIDEL_STRIP -> {
                val scroll = HorizontalScrollView(this).apply {
                    isHorizontalScrollBarEnabled = false
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                }
                val stripRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }

                val baseKey = homophoneGroups.entries.firstOrNull { it.value.contains(activeFamilyKey) }?.key
                if (baseKey != null) {
                    homophoneGroups[baseKey]?.forEach { variantFam ->
                        val isCurrentFam = variantFam == activeFamilyKey
                        val famChip = TextView(this).apply {
                            text = variantFam
                            textSize = 15.5f
                            typeface = currentTypeface
                            gravity = Gravity.CENTER
                            setTextColor(Color.parseColor(if (isCurrentFam) pal.accentText else pal.keyText))
                            setPadding(dp(11), dp(4), dp(11), dp(4))
                            background = GradientDrawable().apply {
                                setColor(Color.parseColor(if (isCurrentFam) pal.accent else pal.keyBg))
                                cornerRadius = dp(9).toFloat()
                                if (keyBordersEnabled) {
                                    setStroke(dp(1), Color.parseColor(if (isCurrentFam) pal.accent else pal.border))
                                }
                            }
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                dp(33)
                            ).apply {
                                marginEnd = dp(4)
                            }
                            setOnClickListener {
                                feedback(it)
                                activeFamilyKey = variantFam
                                val newChar = fidelFamilies[variantFam]?.getOrNull(activeVowelOrder) ?: variantFam
                                replaceLastCharWith(newChar)
                                renderAll()
                            }
                        }
                        stripRow.addView(famChip)
                    }

                    val houseLabel = TextView(this).apply {
                        text = "$activeFamilyKey ቤት"
                        textSize = 11.5f
                        typeface = currentTypeface
                        setTextColor(Color.parseColor(pal.accent))
                        setPadding(dp(5), 0, dp(7), 0)
                    }
                    stripRow.addView(houseLabel)
                }

                val forms = fidelFamilies[activeFamilyKey] ?: fidelFamilies["ሀ"] ?: emptyList()
                forms.forEachIndexed { idx, glyph ->
                    val isSelected = idx == activeVowelOrder
                    val chip = TextView(this).apply {
                        text = glyph
                        textSize = 16.5f
                        typeface = currentTypeface
                        gravity = Gravity.CENTER
                        setTextColor(Color.parseColor(if (isSelected) pal.accentText else pal.keyText))
                        setPadding(dp(11), dp(4), dp(11), dp(4))
                        background = GradientDrawable().apply {
                            setColor(Color.parseColor(if (isSelected) pal.accent else pal.keyBg))
                            cornerRadius = dp(9).toFloat()
                            if (keyBordersEnabled) {
                                setStroke(dp(1), Color.parseColor(if (isSelected) pal.accent else pal.border))
                            }
                        }
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            dp(34)
                        ).apply {
                            marginEnd = dp(4)
                        }
                        setOnClickListener {
                            feedback(it)
                            activeVowelOrder = idx
                            replaceLastCharWith(glyph)
                            renderAll()
                        }
                    }
                    stripRow.addView(chip)
                }

                scroll.addView(stripRow)
                topStripContainer.addView(scroll)

                val closeBtn = TextView(this).apply {
                    text = "×"
                    textSize = 16f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setTextColor(Color.parseColor(pal.keyText))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor(pal.fnBg))
                        if (keyBordersEnabled) setStroke(dp(1), Color.parseColor(pal.border))
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply {
                        marginStart = dp(5)
                    }
                    setOnClickListener {
                        feedback(it)
                        topMode = TopMode.TOOLBAR
                        renderAll()
                    }
                }
                topStripContainer.addView(closeBtn)
            }
        }
    }

    // --- DRAWERS ---
    private fun renderDrawerIfOpen(pal: ThemePalette) {
        if (drawerMode == DrawerMode.NONE) {
            drawerContainer.visibility = View.GONE
            return
        }
        drawerContainer.visibility = View.VISIBLE

        when (drawerMode) {
            DrawerMode.MORE_PREDS -> {
                val words = computePredictions(9)
                words.chunked(3).forEach { group ->
                    val r = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            dp(38)
                        ).apply {
                            bottomMargin = dp(4)
                        }
                    }
                    group.forEachIndexed { idx, w ->
                        val cell = TextView(this).apply {
                            text = w
                            textSize = 14f
                            typeface = if (isAmharic && !isSymbols) currentTypeface else Typeface.DEFAULT
                            gravity = Gravity.CENTER
                            setTextColor(Color.parseColor(pal.keyText))
                            background = GradientDrawable().apply {
                                setColor(Color.parseColor(pal.keyBg))
                                cornerRadius = dp(8).toFloat()
                                if (keyBordersEnabled) setStroke(dp(1), Color.parseColor(pal.border))
                            }
                            layoutParams = LinearLayout.LayoutParams(
                                0,
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                1f
                            ).apply {
                                if (idx < group.lastIndex) marginEnd = dp(4)
                            }
                            setOnClickListener {
                                feedback(it)
                                if (w.isNotEmpty()) {
                                    replaceCurrentPrefixWith("$w ")
                                    drawerMode = DrawerMode.NONE
                                    updateAutoCapsIfNeeded()
                                    renderAll()
                                }
                            }
                        }
                        r.addView(cell)
                    }
                    drawerContainer.addView(r)
                }
            }

            DrawerMode.EMOJI -> {
                val searchRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(42)
                    ).apply {
                        bottomMargin = dp(6)
                    }
                }
                val searchBox = EditText(this).apply {
                    hint = "Search emojis or flags (e.g. skull, ethiopia)"
                    setText(emojiSearchQuery)
                    setHintTextColor(Color.parseColor("#94A3B8"))
                    setTextColor(Color.parseColor(pal.keyText))
                    textSize = 13f
                    setPadding(dp(12), dp(6), dp(12), dp(6))
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor(pal.keyBg))
                        cornerRadius = dp(10).toFloat()
                        setStroke(dp(1), Color.parseColor(pal.border))
                    }
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                    addTextChangedListener(object : TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                            emojiSearchQuery = s?.toString()?.trim()?.lowercase() ?: ""
                        }
                        override fun afterTextChanged(s: Editable?) = Unit
                    })
                }
                val keysBtn = Button(this).apply {
                    text = "⌨ Keys"
                    isAllCaps = false
                    textSize = 13f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.parseColor(pal.accentText))
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor(pal.accent))
                        cornerRadius = dp(10).toFloat()
                    }
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.MATCH_PARENT
                    ).apply {
                        marginStart = dp(8)
                    }
                    setOnClickListener {
                        feedback(it)
                        drawerMode = DrawerMode.NONE
                        renderAll()
                    }
                }
                searchRow.addView(searchBox)
                searchRow.addView(keysBtn)
                drawerContainer.addView(searchRow)

                val catScroll = HorizontalScrollView(this).apply {
                    isHorizontalScrollBarEnabled = false
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(36)
                    ).apply {
                        bottomMargin = dp(6)
                    }
                }
                val catRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                emojiCategories.forEach { (catKey, catLabel) ->
                    val active = selectedEmojiCategory == catKey
                    val chip = TextView(this).apply {
                        text = catLabel
                        textSize = 13f
                        typeface = Typeface.DEFAULT_BOLD
                        gravity = Gravity.CENTER
                        setTextColor(Color.parseColor(if (active) pal.accentText else pal.keyText))
                        setPadding(dp(11), dp(4), dp(11), dp(4))
                        background = GradientDrawable().apply {
                            setColor(Color.parseColor(if (active) pal.accent else pal.keyBg))
                            cornerRadius = dp(9).toFloat()
                            setStroke(dp(1), Color.parseColor(if (active) pal.accent else pal.border))
                        }
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            dp(32)
                        ).apply {
                            marginEnd = dp(5)
                        }
                        setOnClickListener {
                            feedback(it)
                            selectedEmojiCategory = catKey
                            renderAll()
                        }
                    }
                    catRow.addView(chip)
                }
                catScroll.addView(catRow)
                drawerContainer.addView(catScroll)

                val filtered = emojiCatalog.filter { item ->
                    val catOk = selectedEmojiCategory == "All" || item.category == selectedEmojiCategory
                    val qOk = emojiSearchQuery.isEmpty() ||
                            item.keywords.contains(emojiSearchQuery) ||
                            item.category.lowercase().contains(emojiSearchQuery) ||
                            item.glyph.contains(emojiSearchQuery)
                    catOk && qOk
                }

                val emojiScroll = ScrollView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(190)
                    )
                }
                val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                filtered.chunked(8).forEach { rowEmojis ->
                    val r = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            dp(42)
                        )
                    }
                    rowEmojis.forEach { entry ->
                        val tv = TextView(this).apply {
                            text = entry.glyph
                            textSize = 20f
                            gravity = Gravity.CENTER
                            layoutParams = LinearLayout.LayoutParams(
                                0,
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                1f
                            )
                            setOnClickListener {
                                feedback(it)
                                commitText(entry.glyph)
                            }
                        }
                        r.addView(tv)
                    }
                    grid.addView(r)
                }
                emojiScroll.addView(grid)
                drawerContainer.addView(emojiScroll)
            }

            DrawerMode.TYPOGRAPHY -> {
                drawerContainer.addView(createDrawerHeader("TYPOGRAPHY ENGINE", pal))
                typographyOptions.forEach { (name, tag, sample) ->
                    val active = selectedFont == name
                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(14), dp(11), dp(14), dp(11))
                        background = GradientDrawable().apply {
                            setColor(Color.parseColor(if (active) "#242010" else pal.keyBg))
                            cornerRadius = dp(12).toFloat()
                            setStroke(
                                dp(if (active) 2 else 1),
                                Color.parseColor(if (active) pal.accent else pal.border)
                            )
                        }
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply {
                            bottomMargin = dp(7)
                        }
                        setOnClickListener {
                            feedback(it)
                            selectedFont = name
                            prefs.edit().putString("selected_font", name).apply()
                            resolveTypeface()
                            renderAll()
                        }
                    }

                    val topLine = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }
                    val titleTv = TextView(this).apply {
                        text = name
                        textSize = 15f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(Color.parseColor(pal.keyText))
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    val badgeTv = TextView(this).apply {
                        text = tag
                        textSize = 11.5f
                        setTextColor(Color.parseColor(pal.accent))
                        setPadding(dp(8), dp(3), dp(8), dp(3))
                        background = GradientDrawable().apply {
                            setColor(Color.parseColor(pal.fnBg))
                            cornerRadius = dp(8).toFloat()
                        }
                    }
                    topLine.addView(titleTv)
                    topLine.addView(badgeTv)

                    val sampleTv = TextView(this).apply {
                        text = sample
                        textSize = 13.5f
                        typeface = currentTypeface
                        setTextColor(Color.parseColor("#CBD5E1"))
                        setPadding(0, dp(5), 0, 0)
                    }

                    card.addView(topLine)
                    card.addView(sampleTv)
                    drawerContainer.addView(card)
                }
            }

            DrawerMode.THEMES -> {
                drawerContainer.addView(createDrawerHeader("CHROMATIC THEMES", pal))
                themeOrder.chunked(2).forEach { pair ->
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply {
                            bottomMargin = dp(7)
                        }
                    }
                    pair.forEachIndexed { idx, themeName ->
                        val active = selectedTheme == themeName
                        val tPal = themes[themeName] ?: pal
                        val tile = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            setPadding(dp(12), dp(12), dp(12), dp(12))
                            background = GradientDrawable().apply {
                                setColor(Color.parseColor(tPal.keyBg))
                                cornerRadius = dp(12).toFloat()
                                setStroke(
                                    dp(if (active) 2 else 1),
                                    Color.parseColor(if (active) pal.accent else tPal.border)
                                )
                            }
                            layoutParams = LinearLayout.LayoutParams(
                                0,
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                1f
                            ).apply {
                                if (idx == 0) marginEnd = dp(7)
                            }
                            setOnClickListener {
                                feedback(it)
                                selectedTheme = themeName
                                prefs.edit().putString("selected_theme", themeName).apply()
                                renderAll()
                            }
                        }
                        val label = TextView(this).apply {
                            text = themeName
                            textSize = 13.5f
                            typeface = Typeface.DEFAULT_BOLD
                            setTextColor(Color.parseColor(tPal.keyText))
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        }
                        val swatch = View(this).apply {
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(Color.parseColor(tPal.accent))
                            }
                            layoutParams = LinearLayout.LayoutParams(dp(12), dp(12))
                        }
                        tile.addView(label)
                        tile.addView(swatch)
                        row.addView(tile)
                    }
                    drawerContainer.addView(row)
                }
            }

            DrawerMode.SETTINGS -> {
                drawerContainer.addView(createDrawerHeader("FIDELBYTE CONTROL CORE", pal))
                val scroll = ScrollView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(285)
                    )
                }
                val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

                list.addView(createSectionLabel("HAPTICS & FEEDBACK", pal))
                list.addView(createSettingSwitch("Key Sound", "Acoustic click", keySoundEnabled, pal) {
                    keySoundEnabled = it
                    saveBooleanPref("key_sound", it)
                })
                list.addView(createSettingSwitch("Vibration", "Tactile pulse", vibrationEnabled, pal) {
                    vibrationEnabled = it
                    saveBooleanPref("vibration", it)
                })
                list.addView(createSettingSwitch("Key Preview", "Pop-up bubble", keyPreviewEnabled, pal) {
                    keyPreviewEnabled = it
                    saveBooleanPref("key_preview", it)
                })
                list.addView(createSettingSwitch("Key Borders", "Crisp outlines", keyBordersEnabled, pal) {
                    keyBordersEnabled = it
                    saveBooleanPref("key_borders", it)
                    renderAll()
                })

                list.addView(createSectionLabel("SMART INPUT & ACTION KEY", pal))
                list.addView(createSettingSwitch("Auto-Caps", "Start of sentence", autoCapsEnabled, pal) {
                    autoCapsEnabled = it
                    saveBooleanPref("auto_caps", it)
                    updateAutoCapsIfNeeded()
                })
                list.addView(createSettingSwitch("Double-Space .", "Inserts ። or .", doubleSpacePeriodEnabled, pal) {
                    doubleSpacePeriodEnabled = it
                    saveBooleanPref("double_space_period", it)
                })
                list.addView(createSettingSwitch("Smart URL-Only Go Key", "Keeps ↵ safe in chats; switches to Go for URLs", smartUrlGoEnabled, pal) {
                    smartUrlGoEnabled = it
                    saveBooleanPref("smart_url_go", it)
                })
                list.addView(createSettingSwitch("Guard Send Key", "2-Tap Confirm", guardSendKeyEnabled, pal) {
                    guardSendKeyEnabled = it
                    saveBooleanPref("guard_send_key", it)
                    pendingSendConfirm = false
                })

                val actionRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(42)
                    ).apply {
                        topMargin = dp(8)
                    }
                }
                val clearDictBtn = createSimpleButton(
                    label = "Clear Learned Dictionary",
                    bgColor = pal.keyBg,
                    borderColor = pal.border,
                    textColor = pal.keyText,
                    weight = 1f,
                    heightDp = 40,
                    textSizeSp = 12f
                )
                clearDictBtn.setOnClickListener {
                    feedback(it)
                    learnedWords.clear()
                    prefs.edit().remove("learned_words").apply()
                }
                val resetBtn = createSimpleButton(
                    label = "Factory Defaults",
                    bgColor = pal.keyBg,
                    borderColor = pal.border,
                    textColor = pal.accent,
                    weight = 1f,
                    heightDp = 40,
                    textSizeSp = 12f
                )
                resetBtn.setOnClickListener {
                    feedback(it)
                    prefs.edit().clear().apply()
                    loadPreferences()
                    resolveTypeface()
                    renderAll()
                }
                actionRow.addView(clearDictBtn)
                actionRow.addView(resetBtn)
                list.addView(actionRow)

                scroll.addView(list)
                drawerContainer.addView(scroll)
            }

            DrawerMode.NONE -> Unit
        }
    }

    private fun createDrawerHeader(titleText: String, pal: ThemePalette): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(10))

            val dot = View(this@FidelByteIMEService).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(pal.accent))
                }
                layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply {
                    marginEnd = dp(8)
                }
            }

            val tv = TextView(this@FidelByteIMEService).apply {
                text = titleText
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(pal.keyText))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val doneBtn = Button(this@FidelByteIMEService).apply {
                text = "Done"
                isAllCaps = false
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(pal.accentText))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(pal.accent))
                    cornerRadius = dp(16).toFloat()
                }
                layoutParams = LinearLayout.LayoutParams(dp(74), dp(34))
                setOnClickListener {
                    feedback(it)
                    drawerMode = DrawerMode.NONE
                    renderAll()
                }
            }

            addView(dot)
            addView(tv)
            addView(doneBtn)
        }
    }

    private fun createSectionLabel(text: String, pal: ThemePalette): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(pal.accent))
            setPadding(dp(4), dp(8), dp(4), dp(6))
        }
    }

    private fun createSettingSwitch(
        title: String,
        subtitle: String,
        checked: Boolean,
        pal: ThemePalette,
        onToggle: (Boolean) -> Unit
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.parseColor(pal.keyBg))
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), Color.parseColor(pal.border))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(6)
            }

            val textCol = LinearLayout(this@FidelByteIMEService).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val tTv = TextView(this@FidelByteIMEService).apply {
                text = title
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(pal.keyText))
            }
            val sTv = TextView(this@FidelByteIMEService).apply {
                text = subtitle
                textSize = 11.5f
                setTextColor(Color.parseColor("#94A3B8"))
            }
            textCol.addView(tTv)
            textCol.addView(sTv)

            val sw = Switch(this@FidelByteIMEService).apply {
                isChecked = checked
                setOnCheckedChangeListener { _, isChecked -> onToggle(isChecked) }
            }

            addView(textCol)
            addView(sw)
        }
    }

    // --- KEYBOARD ROWS ---
    private fun renderAmharicKeys(pal: ThemePalette) {
        val row1 = createRowLayout()
        amharicGrid[0].forEach { famKey -> row1.addView(createFidelKey(famKey, 1f, pal)) }
        keyboardRowsContainer.addView(row1)

        val row2 = createRowLayout().apply { setPadding(dp(12), 0, dp(12), 0) }
        amharicGrid[1].forEach { famKey -> row2.addView(createFidelKey(famKey, 1f, pal)) }
        keyboardRowsContainer.addView(row2)

        val row3 = createRowLayout().apply { setPadding(dp(18), 0, dp(4), 0) }
        amharicGrid[2].forEach { famKey -> row3.addView(createFidelKey(famKey, 1f, pal)) }
        row3.addView(createBackspaceButton(weight = 1.45f, pal = pal))
        keyboardRowsContainer.addView(row3)
    }

    private fun renderLatinOrSymbolKeys(pal: ThemePalette) {
        val rows = if (isSymbols) symbolRows else englishRows
        rows.forEachIndexed { rowIdx, keys ->
            val rowLayout = createRowLayout()
            if (rowIdx == 1 && !isSymbols) {
                rowLayout.setPadding(dp(14), 0, dp(14), 0)
            }
            if (rowIdx == 2) {
                val activeShift = isShift && !isSymbols
                val shiftBtn = createSimpleButton(
                    label = if (isSymbols) "1/2" else "⬆",
                    bgColor = if (activeShift) pal.accent else pal.fnBg,
                    borderColor = if (activeShift) pal.accent else pal.border,
                    textColor = if (activeShift) pal.accentText else pal.accent,
                    weight = 1.35f,
                    heightDp = 47,
                    textSizeSp = 15f
                )
                shiftBtn.setOnClickListener {
                    feedback(it)
                    if (isSymbols) isSymbols = false else isShift = !isShift
                    renderAll()
                }
                rowLayout.addView(shiftBtn)
            }

            keys.forEach { rawKey ->
                val label = if (!isSymbols && isShift) rawKey.uppercase() else rawKey
                val keyBtn = createSimpleButton(
                    label = label,
                    bgColor = pal.keyBg,
                    borderColor = pal.border,
                    textColor = pal.keyText,
                    weight = 1f,
                    heightDp = 47,
                    textSizeSp = 18.5f
                )
                keyBtn.setOnClickListener {
                    feedback(it)
                    pendingSendConfirm = false
                    commitText(label)
                    if (!isAmharic && !isSymbols && rawKey.length == 1) {
                        val prefix = getCurrentWordPrefix()
                        if (prefix.length >= 2) {
                            learnedWords.add(prefix)
                            prefs.edit().putStringSet("learned_words", learnedWords).apply()
                        }
                    }
                    if (isShift && !isSymbols) {
                        isShift = false
                    }
                    if (!isSymbols && topMode == TopMode.TOOLBAR) {
                        topMode = TopMode.PREDICTIONS
                    }
                    renderAll()
                }
                rowLayout.addView(keyBtn)
            }

            if (rowIdx == 2) {
                rowLayout.addView(createBackspaceButton(weight = 1.35f, pal = pal))
            }
            keyboardRowsContainer.addView(rowLayout)
        }
    }

    private fun renderBottomRow(pal: ThemePalette) {
        val bottomRow = createRowLayout()

        val symBtn = createSimpleButton(
            label = if (isSymbols) "ሀለ" else "?123",
            bgColor = pal.fnBg,
            borderColor = pal.border,
            textColor = pal.keyText,
            weight = 1.25f,
            heightDp = 47,
            textSizeSp = 13f
        )
        symBtn.setOnClickListener {
            feedback(it)
            isSymbols = !isSymbols
            renderAll()
        }
        bottomRow.addView(symBtn)

        val commaChar = if (isAmharic && !isSymbols) "፣" else ","
        val commaBtn = createSimpleButton(
            label = commaChar,
            bgColor = pal.fnBg,
            borderColor = pal.border,
            textColor = pal.keyText,
            weight = 1.0f,
            heightDp = 47,
            textSizeSp = 17.5f
        )
        commaBtn.setOnClickListener {
            feedback(it)
            commitText(commaChar)
        }
        bottomRow.addView(commaBtn)

        val langBtn = createSimpleButton(
            label = if (isAmharic) "AB\nሀለ" else "ሀለ\nAB",
            bgColor = pal.fnBg,
            borderColor = pal.border,
            textColor = pal.keyText,
            weight = 1.25f,
            heightDp = 47,
            textSizeSp = 11f
        )
        langBtn.setOnClickListener {
            feedback(it)
            isAmharic = !isAmharic
            isSymbols = false
            updateAutoCapsIfNeeded()
            renderAll()
        }
        bottomRow.addView(langBtn)

        val spaceBtn = createSimpleButton(
            label = if (isAmharic) "አማርኛ" else "English",
            bgColor = pal.keyBg,
            borderColor = pal.border,
            textColor = pal.keyText,
            weight = 3.8f,
            heightDp = 47,
            textSizeSp = 14f
        )
        spaceBtn.setOnClickListener {
            feedback(it)
            val now = System.currentTimeMillis()
            if (doubleSpacePeriodEnabled && now - lastSpaceTapTime < 350L) {
                val period = if (isAmharic && !isSymbols) "። " else ". "
                replaceLastCharWith(period)
                lastSpaceTapTime = 0L
                updateAutoCapsIfNeeded()
            } else {
                commitText(" ")
                lastSpaceTapTime = now
            }
        }
        bottomRow.addView(spaceBtn)

        val periodChar = if (isAmharic && !isSymbols) "።" else "."
        val periodBtn = createSimpleButton(
            label = periodChar,
            bgColor = pal.fnBg,
            borderColor = pal.border,
            textColor = pal.keyText,
            weight = 1.05f,
            heightDp = 47,
            textSizeSp = 17.5f
        )
        periodBtn.setOnClickListener {
            feedback(it)
            commitText(periodChar)
            updateAutoCapsIfNeeded()
        }
        bottomRow.addView(periodBtn)

        val urlLike = smartUrlGoEnabled && isCurrentInputUrlLike()
        val enterLabel = if (pendingSendConfirm) "✓" else if (urlLike) "Go" else "↵"
        val enterBtn = createSimpleButton(
            label = enterLabel,
            bgColor = if (pendingSendConfirm || urlLike) pal.accent else pal.fnBg,
            borderColor = if (pendingSendConfirm || urlLike) pal.accent else pal.border,
            textColor = if (pendingSendConfirm || urlLike) pal.accentText else pal.keyText,
            weight = 1.45f,
            heightDp = 47,
            textSizeSp = if (urlLike) 13f else 19f
        )
        enterBtn.setOnClickListener {
            feedback(it)
            val imeOptions = currentInputEditorInfo?.imeOptions ?: 0
            val action = imeOptions and EditorInfo.IME_MASK_ACTION
            val isSendAction = action == EditorInfo.IME_ACTION_SEND
            if (guardSendKeyEnabled && isSendAction && !pendingSendConfirm) {
                pendingSendConfirm = true
                renderAll()
                return@setOnClickListener
            }
            pendingSendConfirm = false
            sendDefaultEditorAction(true)
            renderAll()
        }
        bottomRow.addView(enterBtn)

        keyboardRowsContainer.addView(bottomRow)
    }

    // --- HELPERS ---
    private fun isCurrentInputUrlLike(): Boolean {
        val before = currentInputConnection?.getTextBeforeCursor(48, 0)?.toString()?.trim() ?: return false
        return before.startsWith("http://", true) ||
                before.startsWith("https://", true) ||
                before.startsWith("www.", true)
    }

    private fun updateAutoCapsIfNeeded() {
        if (!autoCapsEnabled || isAmharic || isSymbols) return
        val before = currentInputConnection?.getTextBeforeCursor(4, 0)?.toString() ?: ""
        if (before.isEmpty() || before.matches(Regex(".*[.!?።]\\s*$"))) {
            isShift = true
        }
    }

    private fun createToolbarIconBtn(
        label: String,
        pal: ThemePalette,
        active: Boolean,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            textSize = 15f
            typeface = currentTypeface
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(if (active) pal.accent else pal.keyText))
            background = GradientDrawable().apply {
                setColor(Color.parseColor(pal.keyBg))
                cornerRadius = dp(9).toFloat()
                if (keyBordersEnabled) {
                    setStroke(dp(1), Color.parseColor(if (active) pal.accent else pal.border))
                }
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(34), 1f).apply {
                marginEnd = dp(3)
            }
            setOnClickListener {
                feedback(it)
                onClick()
            }
        }
    }

    private fun createModePill(
        label: String,
        selected: Boolean,
        pal: ThemePalette,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            textSize = 11.5f
            typeface = currentTypeface
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(if (selected) pal.accentText else pal.keyText))
            setPadding(dp(7), dp(4), dp(7), dp(4))
            background = GradientDrawable().apply {
                setColor(Color.parseColor(if (selected) pal.accent else pal.keyBg))
                cornerRadius = dp(9).toFloat()
                if (keyBordersEnabled) {
                    setStroke(dp(1), Color.parseColor(if (selected) pal.accent else pal.border))
                }
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(32)
            ).apply {
                marginEnd = dp(3)
            }
            setOnClickListener {
                feedback(it)
                onClick()
            }
        }
    }

    private fun createCircleActionBtn(
        label: String,
        bgHex: String,
        fgHex: String,
        pal: ThemePalette,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(fgHex))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(bgHex))
                if (keyBordersEnabled) setStroke(dp(1), Color.parseColor(pal.border))
            }
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply {
                marginEnd = dp(3)
            }
            setOnClickListener {
                feedback(it)
                onClick()
            }
        }
    }

    private fun createFidelKey(primaryFamilyKey: String, weight: Float, pal: ThemePalette): FrameLayout {
        val forms = fidelFamilies[primaryFamilyKey] ?: fidelFamilies["ሀ"]!!
        val mainChar = forms.getOrElse(activeVowelOrder) { primaryFamilyKey }
        val badgeText = cornerBadges[primaryFamilyKey]
        val isActiveFamily = primaryFamilyKey == activeFamilyKey

        val container = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor(if (isActiveFamily) pal.fnBg else pal.keyBg))
                cornerRadius = dp(8).toFloat()
                if (keyBordersEnabled) {
                    setStroke(dp(1), Color.parseColor(if (isActiveFamily) pal.accent else pal.border))
                }
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(47), weight).apply {
                leftMargin = dp(2)
                rightMargin = dp(2)
            }
        }

        val mainLabel = TextView(this).apply {
            text = mainChar
            textSize = 19.5f
            typeface = currentTypeface
            setTextColor(Color.parseColor(pal.keyText))
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        container.addView(mainLabel)

        if (badgeText != null) {
            val badge = TextView(this).apply {
                text = badgeText
                textSize = 9f
                typeface = currentTypeface
                setTextColor(Color.parseColor(pal.accent))
                setPadding(0, dp(2), dp(4), 0)
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                )
            }
            container.addView(badge)
        }

        container.setOnClickListener {
            feedback(it)
            pendingSendConfirm = false
            activeFamilyKey = primaryFamilyKey
            commitText(mainChar)
            if (topMode == TopMode.TOOLBAR) topMode = TopMode.PREDICTIONS
            renderAll()
        }

        val group = homophoneGroups[primaryFamilyKey]
        if (group != null) {
            container.setOnLongClickListener { anchor ->
                feedback(anchor)
                showHomophonePopup(anchor, group, pal)
                true
            }
        }
        return container
    }

    private fun showHomophonePopup(anchor: View, familyKeys: List<String>, pal: ThemePalette) {
        dismissPopup()
        val popupRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(7), dp(7), dp(7), dp(7))
            background = GradientDrawable().apply {
                setColor(Color.parseColor(pal.fnBg))
                cornerRadius = dp(11).toFloat()
                setStroke(dp(2), Color.parseColor(pal.accent))
            }
        }

        familyKeys.forEach { famKey ->
            val charForOrder = fidelFamilies[famKey]?.getOrNull(activeVowelOrder) ?: famKey
            val optionBtn = TextView(this).apply {
                text = charForOrder
                textSize = 20.5f
                typeface = currentTypeface
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor(pal.keyText))
                setPadding(dp(14), dp(8), dp(14), dp(8))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(pal.keyBg))
                    cornerRadius = dp(8).toFloat()
                    setStroke(dp(1), Color.parseColor(pal.border))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    leftMargin = dp(3)
                    rightMargin = dp(3)
                }
                setOnClickListener {
                    feedback(it)
                    activeFamilyKey = famKey
                    commitText(charForOrder)
                    dismissPopup()
                    renderAll()
                }
            }
            popupRow.addView(optionBtn)
        }

        val popup = PopupWindow(
            popupRow,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            false
        ).apply {
            isOutsideTouchable = true
            elevation = dp(10).toFloat()
        }

        popupRow.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val offsetX = (anchor.width - popupRow.measuredWidth) / 2
        val offsetY = -(anchor.height + popupRow.measuredHeight + dp(6))
        popup.showAsDropDown(anchor, offsetX, offsetY)
        activePopup = popup
    }

    private fun dismissPopup() {
        activePopup?.dismiss()
        activePopup = null
    }

    private fun createRowLayout(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
            }
        }
    }

    private fun createSimpleButton(
        label: String,
        bgColor: String,
        borderColor: String,
        textColor: String,
        weight: Float,
        heightDp: Int,
        textSizeSp: Float
    ): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            setTextColor(Color.parseColor(textColor))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
            typeface = currentTypeface
            setPadding(0, 0, 0, 0)
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgColor))
                cornerRadius = dp(8).toFloat()
                if (keyBordersEnabled) {
                    setStroke(dp(1), Color.parseColor(borderColor))
                }
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(heightDp), weight).apply {
                leftMargin = dp(2)
                rightMargin = dp(2)
            }
        }
    }

    private fun createBackspaceButton(weight: Float, pal: ThemePalette): Button {
        val btn = createSimpleButton(
            label = "⌫",
            bgColor = pal.fnBg,
            borderColor = pal.border,
            textColor = pal.keyText,
            weight = weight,
            heightDp = 47,
            textSizeSp = 17.5f
        )
        btn.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    feedback(v)
                    deleteOneChar()
                    isDeleting = true
                    repeatHandler.postDelayed(object : Runnable {
                        override fun run() {
                            if (isDeleting) {
                                deleteOneChar()
                                repeatHandler.postDelayed(this, 65)
                            }
                        }
                    }, 380)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isDeleting = false
                    v.performClick()
                    true
                }
                else -> false
            }
        }
        return btn
    }

    private fun getCurrentWordPrefix(): String {
        val before = currentInputConnection?.getTextBeforeCursor(32, 0)?.toString() ?: return ""
        return before.takeLastWhile { !it.isWhitespace() }.lowercase()
    }

    private fun computePredictions(limit: Int = 3): List<String> {
        val prefix = getCurrentWordPrefix()
        val pool = if (isAmharic && !isSymbols) {
            amharicDictionary
        } else {
            (learnedWords.toList() + englishDictionary).distinct()
        }
        if (prefix.isEmpty()) {
            return if (isAmharic && !isSymbols) {
                listOf("ሰላም", "ሀዋሳ", "ህዝብ", "ሀገር", "እንዴት", "መልካም", "ኢትዮጵያ", "አዲስ", "አበባ").take(limit)
            } else {
                listOf("i", "the", "and", "to", "of", "in", "is", "you", "for").take(limit)
            }
        }
        val matches = pool.filter { it.lowercase().startsWith(prefix) }
        val fallback = pool.filterNot { matches.contains(it) }
        return (matches + fallback).take(limit)
    }

    private fun replaceCurrentPrefixWith(replacement: String) {
        val ic = currentInputConnection ?: return
        val prefix = getCurrentWordPrefix()
        if (prefix.isNotEmpty()) {
            ic.deleteSurroundingText(prefix.length, 0)
        }
        ic.commitText(replacement, 1)
    }

    private fun commitText(text: String) {
        currentInputConnection?.commitText(text, 1)
    }

    private fun replaceLastCharWith(newChar: String) {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(1, 0)
        if (!before.isNullOrEmpty()) {
            ic.deleteSurroundingText(1, 0)
        }
        ic.commitText(newChar, 1)
    }

    private fun deleteOneChar() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (selected.isNullOrEmpty()) {
            ic.deleteSurroundingText(1, 0)
        } else {
            ic.commitText("", 1)
        }
    }

    private fun feedback(view: View) {
        if (vibrationEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        if (keySoundEnabled) {
            audioManager?.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD)
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}
