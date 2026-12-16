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
        EMOJI,
        TYPOGRAPHY,
        THEMES,
        SETTINGS
    }

    private lateinit var prefs: SharedPreferences
    private var audioManager: AudioManager? = null

    private var isAmharic = true
    private var isShift = false
    private var isSymbols = false
    private var isSadisMode = true // ሳድስ (6th order) vs ሀለመ (1st order)
    private var activeFamilyKey = "ሀ"
    private var activeVowelOrder = 5 // 6th order (ሳድስ) by default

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

    // Typography & theme state
    private var selectedFont = "Noto Sans Ethiopic"
    private var selectedTheme = "OLED Pitch"
    private var currentTypeface: Typeface = Typeface.DEFAULT_BOLD

    private var selectedEmojiCategory = "All"
    private var emojiSearchQuery = ""
    private val learnedWords = mutableSetOf<String>()

    private lateinit var rootLayout: LinearLayout
    private lateinit var topStripContainer: LinearLayout
    private lateinit var drawerContainer: LinearLayout
    private lateinit var keyboardRowsContainer: LinearLayout
    private var activePopup: PopupWindow? = null

    private val repeatHandler = Handler(Looper.getMainLooper())
    private var isDeleting = false
    private var lastSpaceTapTime = 0L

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
        "hello", "elephant", "ethiopia", "fidelbyte", "keyboard", "message", "please", "thank"
    )

    private val amharicDictionary = listOf(
        "ሰላም", "ሀዋሳ", "ህዝብ", "ሀገር", "እንዴት", "አመሰግናለሁ", "እሺ", "አዎ", "አይ", "መልካም"
    )

    private data class EmojiEntry(
        val glyph: String,
        val category: String,
        val keywords: String
    )

    private val emojiCatalog = listOf(
        EmojiEntry("💀", "Smileys", "skull skeleton dead dark"),
        EmojiEntry("🥺", "Smileys", "pleading cute sad eyes"),
        EmojiEntry("👻", "Smileys", "ghost halloween boo"),
        EmojiEntry("😀", "Smileys", "grinning smile happy face"),
        EmojiEntry("😃", "Smileys", "smiley big smile joy"),
        EmojiEntry("😄", "Smileys", "smile eyes happy laugh"),
        EmojiEntry("😁", "Smileys", "beaming grin teeth smile"),
        EmojiEntry("😆", "Smileys", "squinting laugh lol"),
        EmojiEntry("😅", "Smileys", "sweat smile nervous laugh"),
        EmojiEntry("😂", "Smileys", "joy tears laugh crying laughing"),
        EmojiEntry("🤣", "Smileys", "rofl rolling laughing floor"),
        EmojiEntry("😊", "Smileys", "blush happy warm smile"),
        EmojiEntry("😇", "Smileys", "angel halo innocent"),
        EmojiEntry("🥰", "Smileys", "love hearts affection"),
        EmojiEntry("😍", "Smileys", "heart eyes love crush"),
        EmojiEntry("🤩", "Smileys", "star struck excited amazed"),
        EmojiEntry("😘", "Smileys", "kiss heart blowing kiss"),
        EmojiEntry("😗", "Smileys", "kissing face"),
        EmojiEntry("☺️", "Smileys", "relaxed smiling face"),
        EmojiEntry("😚", "Smileys", "kissing closed eyes"),
        EmojiEntry("😋", "Smileys", "yum delicious food savoring"),
        EmojiEntry("😛", "Smileys", "tongue playful tease"),
        EmojiEntry("😜", "Smileys", "wink tongue joke playful"),
        EmojiEntry("🤪", "Smileys", "zany crazy wild silly"),
        EmojiEntry("😝", "Smileys", "squinting tongue playful"),
        EmojiEntry("🤑", "Smileys", "money dollar rich"),
        EmojiEntry("🤗", "Smileys", "hug hugging warm"),
        EmojiEntry("🤭", "Smileys", "giggle hand over mouth"),
        EmojiEntry("🤫", "Smileys", "shh quiet secret"),
        EmojiEntry("🤔", "Smileys", "thinking hmm wonder"),
        EmojiEntry("👋", "Gestures", "wave hand hello bye"),
        EmojiEntry("👍", "Gestures", "thumbs up ok good yes"),
        EmojiEntry("👏", "Gestures", "clap applause bravo"),
        EmojiEntry("🙏", "Gestures", "pray please thanks hands"),
        EmojiEntry("🤝", "Gestures", "handshake deal partnership"),
        EmojiEntry("🌿", "Nature", "herb leaf plant green nature"),
        EmojiEntry("🌻", "Nature", "sunflower yellow flower adey"),
        EmojiEntry("🌳", "Nature", "tree forest nature"),
        EmojiEntry("☀️", "Nature", "sun sunny bright"),
        EmojiEntry("☕", "Food", "coffee buna cup drink warm"),
        EmojiEntry("🍞", "Food", "bread injera food bakery"),
        EmojiEntry("🍎", "Food", "apple fruit healthy"),
        EmojiEntry("✈️", "Travel", "airplane flight travel trip"),
        EmojiEntry("🚗", "Travel", "car drive road transport"),
        EmojiEntry("⚽", "Activities", "soccer football ball sport"),
        EmojiEntry("🎵", "Activities", "music note song audio"),
        EmojiEntry("🔥", "Activities", "fire flame hot lit"),
        EmojiEntry("✨", "Activities", "sparkles shine stars magic"),
        EmojiEntry("💛", "Activities", "yellow heart gold love"),
        EmojiEntry("🇪🇹", "Flags", "ethiopia flag nation africa"),
        EmojiEntry("🇺🇸", "Flags", "usa united states flag"),
        EmojiEntry("🇬🇧", "Flags", "uk britain flag")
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

    private val themeOptions = listOf(
        "OLED Pitch", "Axum Bronze",
        "Indigo Ink", "Rift Sunset",
        "Sky Cloud", "Lavender Mist",
        "Cyber Lime", "Parchment"
    )

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences("fidelbyte_prefs", Context.MODE_PRIVATE)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        loadPreferences()
        resolveTypeface()
    }

    override fun onCreateInputView(): View {
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0D0F14"))
            setPadding(dp(6), dp(7), dp(6), dp(50))
        }

        topStripContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(44)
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

    private fun resolveTypeface() {
        val assetPath = when (selectedFont) {
            "Menbere Ethiopic" -> "fonts/Menbere.ttf"
            "Noto Looped Ethiopic" -> "fonts/NotoLoopedEthiopic.ttf"
            else -> "fonts/NotoSansEthiopic.ttf"
        }
        currentTypeface = try {
            Typeface.createFromAsset(assets, assetPath)
        } catch (_: Exception) {
            Typeface.DEFAULT_BOLD
        }
    }

    private fun renderAll() {
        dismissPopup()
        topStripContainer.removeAllViews()
        drawerContainer.removeAllViews()
        keyboardRowsContainer.removeAllViews()

        renderTopStrip()
        renderDrawerIfOpen()

        if (drawerMode == DrawerMode.NONE) {
            if (isAmharic && !isSymbols) {
                renderAmharicKeys()
            } else {
                renderLatinOrSymbolKeys()
            }
            renderBottomRow()
        }
    }

    // --- TOP STRIP: Toolbar, 3-Slot Predictions, or Fidel Strip ---
    private fun renderTopStrip() {
        when (topMode) {
            TopMode.TOOLBAR -> {
                val emojiBtn = createToolbarIconBtn("☺") {
                    drawerMode = if (drawerMode == DrawerMode.EMOJI) DrawerMode.NONE else DrawerMode.EMOJI
                    renderAll()
                }
                val fontBtn = createToolbarIconBtn("ፊ") {
                    drawerMode = if (drawerMode == DrawerMode.TYPOGRAPHY) DrawerMode.NONE else DrawerMode.TYPOGRAPHY
                    renderAll()
                }

                val halemeChip = createModePill("ሀለመ", !isSadisMode) {
                    isSadisMode = false
                    activeVowelOrder = 0
                    renderAll()
                }
                val sadisChip = createModePill("ሳድስ", isSadisMode) {
                    isSadisMode = true
                    activeVowelOrder = 5
                    renderAll()
                }

                val nextBtn = createCircleActionBtn(">", "#232834", "#FACC15") {
                    topMode = TopMode.PREDICTIONS
                    renderAll()
                }

                val themeBtn = createToolbarIconBtn("🎨") {
                    drawerMode = if (drawerMode == DrawerMode.THEMES) DrawerMode.NONE else DrawerMode.THEMES
                    renderAll()
                }
                val fidelStripBtn = createToolbarIconBtn("⊞") {
                    topMode = TopMode.FIDEL_STRIP
                    renderAll()
                }
                val settingsBtn = createToolbarIconBtn("⚙") {
                    drawerMode = if (drawerMode == DrawerMode.SETTINGS) DrawerMode.NONE else DrawerMode.SETTINGS
                    renderAll()
                }

                topStripContainer.addView(emojiBtn)
                topStripContainer.addView(fontBtn)
                topStripContainer.addView(halemeChip)
                topStripContainer.addView(sadisChip)
                topStripContainer.addView(nextBtn)
                topStripContainer.addView(themeBtn)
                topStripContainer.addView(fidelStripBtn)
                topStripContainer.addView(settingsBtn)
            }

            TopMode.PREDICTIONS -> {
                val backBtn = TextView(this).apply {
                    text = "<"
                    textSize = 18f
                    typeface = currentTypeface
                    setTextColor(Color.parseColor("#E2E8F0"))
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(dp(42), LinearLayout.LayoutParams.MATCH_PARENT)
                    setOnClickListener {
                        feedback(it)
                        topMode = TopMode.TOOLBAR
                        renderAll()
                    }
                }
                topStripContainer.addView(backBtn)

                val preds = computePredictions()
                for (i in 0 until 3) {
                    val word = preds.getOrElse(i) { "" }
                    val slot = TextView(this).apply {
                        text = word
                        textSize = 15f
                        typeface = Typeface.DEFAULT
                        setTextColor(Color.parseColor("#F1F5F9"))
                        gravity = Gravity.CENTER
                        maxLines = 1
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                        setOnClickListener {
                            feedback(it)
                            if (word.isNotEmpty()) {
                                replaceCurrentPrefixWith("$word ")
                                updateAutoCapsIfNeeded()
                                renderAll()
                            }
                        }
                    }
                    topStripContainer.addView(slot)

                    if (i < 2) {
                        val divider = View(this).apply {
                            setBackgroundColor(Color.parseColor("#334155"))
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
                    setTextColor(Color.parseColor("#CBD5E1"))
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(dp(44), LinearLayout.LayoutParams.MATCH_PARENT)
                    setOnClickListener {
                        feedback(it)
                        topMode = TopMode.FIDEL_STRIP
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
                            setTextColor(if (isCurrentFam) Color.parseColor("#0D0F14") else Color.parseColor("#F8FAFC"))
                            setPadding(dp(11), dp(4), dp(11), dp(4))
                            background = GradientDrawable().apply {
                                setColor(if (isCurrentFam) Color.parseColor("#FACC15") else Color.parseColor("#1D222D"))
                                cornerRadius = dp(9).toFloat()
                                if (keyBordersEnabled) {
                                    setStroke(dp(1), if (isCurrentFam) Color.parseColor("#FDE047") else Color.parseColor("#323B4E"))
                                }
                            }
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(33)).apply {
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
                        setTextColor(Color.parseColor("#FACC15"))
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
                        setTextColor(if (isSelected) Color.parseColor("#0D0F14") else Color.parseColor("#FFFFFF"))
                        setPadding(dp(11), dp(4), dp(11), dp(4))
                        background = GradientDrawable().apply {
                            setColor(if (isSelected) Color.parseColor("#FACC15") else Color.parseColor("#1E232F"))
                            cornerRadius = dp(9).toFloat()
                            if (keyBordersEnabled) {
                                setStroke(dp(1), if (isSelected) Color.parseColor("#FDE047") else Color.parseColor("#313A4D"))
                            }
                        }
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34)).apply {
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
                    setTextColor(Color.parseColor("#F8FAFC"))
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#232834"))
                        cornerRadius = dp(16).toFloat()
                        if (keyBordersEnabled) setStroke(dp(1), Color.parseColor("#363E52"))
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

    // --- DRAWERS: Full Emoji Search, Typography Engine, Settings, Themes ---
    private fun renderDrawerIfOpen() {
        if (drawerMode == DrawerMode.NONE) {
            drawerContainer.visibility = View.GONE
            return
        }
        drawerContainer.visibility = View.VISIBLE

        when (drawerMode) {
            DrawerMode.EMOJI -> {
                val searchRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)).apply {
                        bottomMargin = dp(6)
                    }
                }
                val searchBox = EditText(this).apply {
                    hint = "Search emojis or flags (e.g. skull, coffee, ethiopia)"
                    setText(emojiSearchQuery)
                    setHintTextColor(Color.parseColor("#94A3B8"))
                    setTextColor(Color.parseColor("#FFFFFF"))
                    textSize = 13f
                    setPadding(dp(12), dp(6), dp(12), dp(6))
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#1D212B"))
                        cornerRadius = dp(10).toFloat()
                        setStroke(dp(1), Color.parseColor("#333B4E"))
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
                    setTextColor(Color.parseColor("#0D0F14"))
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#FACC15"))
                        cornerRadius = dp(10).toFloat()
                    }
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT).apply {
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
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(36)).apply {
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
                        setTextColor(if (active) Color.parseColor("#0D0F14") else Color.parseColor("#E2E8F0"))
                        setPadding(dp(11), dp(4), dp(11), dp(4))
                        background = GradientDrawable().apply {
                            setColor(if (active) Color.parseColor("#FACC15") else Color.parseColor("#181C26"))
                            cornerRadius = dp(9).toFloat()
                            setStroke(dp(1), if (active) Color.parseColor("#FDE047") else Color.parseColor("#2E3648"))
                        }
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(32)).apply {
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
                    val matchesCategory = selectedEmojiCategory == "All" || item.category == selectedEmojiCategory
                    val matchesQuery = emojiSearchQuery.isEmpty() ||
                        item.keywords.contains(emojiSearchQuery) ||
                        item.category.lowercase().contains(emojiSearchQuery) ||
                        item.glyph.contains(emojiSearchQuery)
                    matchesCategory && matchesQuery
                }

                val emojiScroll = ScrollView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(195))
                }
                val grid = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                }
                filtered.chunked(8).forEach { rowEmojis ->
                    val r = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42))
                    }
                    rowEmojis.forEach { entry ->
                        val tv = TextView(this).apply {
                            text = entry.glyph
                            textSize = 20f
                            gravity = Gravity.CENTER
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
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
                drawerContainer.addView(createDrawerHeader("TYPOGRAPHY ENGINE"))
                typographyOptions.forEach { (name, tag, sample) ->
                    val active = selectedFont == name
                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(14), dp(12), dp(14), dp(12))
                        background = GradientDrawable().apply {
                            setColor(Color.parseColor(if (active) "#242010" else "#181C26"))
                            cornerRadius = dp(12).toFloat()
                            setStroke(dp(if (active) 2 else 1), Color.parseColor(if (active) "#FACC15" else "#2E3648"))
                        }
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = dp(8)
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
                        setTextColor(Color.parseColor("#FFFFFF"))
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    val badgeTv = TextView(this).apply {
                        text = tag
                        textSize = 11.5f
                        setTextColor(Color.parseColor("#FACC15"))
                        setPadding(dp(8), dp(3), dp(8), dp(3))
                        background = GradientDrawable().apply {
                            setColor(Color.parseColor("#2A2514"))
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
                        setPadding(0, dp(6), 0, 0)
                    }

                    card.addView(topLine)
                    card.addView(sampleTv)
                    drawerContainer.addView(card)
                }
            }

            DrawerMode.THEMES -> {
                drawerContainer.addView(createDrawerHeader("22 CHROMATIC THEMES"))
                themeOptions.chunked(2).forEach { pair ->
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = dp(8)
                        }
                    }
                    pair.forEachIndexed { idx, themeName ->
                        val active = selectedTheme == themeName
                        val tile = TextView(this).apply {
                            text = themeName
                            textSize = 14f
                            typeface = Typeface.DEFAULT_BOLD
                            setTextColor(Color.parseColor("#FFFFFF"))
                            setPadding(dp(14), dp(14), dp(14), dp(14))
                            background = GradientDrawable().apply {
                                setColor(Color.parseColor("#181C26"))
                                cornerRadius = dp(12).toFloat()
                                setStroke(dp(if (active) 2 else 1), Color.parseColor(if (active) "#FACC15" else "#2E3648"))
                            }
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                                if (idx == 0) marginEnd = dp(8)
                            }
                            setOnClickListener {
                                feedback(it)
                                selectedTheme = themeName
                                prefs.edit().putString("selected_theme", themeName).apply()
                                renderAll()
                            }
                        }
                        row.addView(tile)
                    }
                    drawerContainer.addView(row)
                }
            }

            DrawerMode.SETTINGS -> {
                drawerContainer.addView(createDrawerHeader("FIDELBYTE CONTROL CORE"))
                val scroll = ScrollView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(290))
                }
                val list = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                }

                list.addView(createSectionLabel("HAPTICS & FEEDBACK"))
                list.addView(createSettingSwitch("Key Sound", "Acoustic click", keySoundEnabled) {
                    keySoundEnabled = it
                    saveBooleanPref("key_sound", it)
                })
                list.addView(createSettingSwitch("Vibration", "Tactile pulse", vibrationEnabled) {
                    vibrationEnabled = it
                    saveBooleanPref("vibration", it)
                })
                list.addView(createSettingSwitch("Key Preview", "Pop-up bubble", keyPreviewEnabled) {
                    keyPreviewEnabled = it
                    saveBooleanPref("key_preview", it)
                })
                list.addView(createSettingSwitch("Key Borders", "Crisp outlines", keyBordersEnabled) {
                    keyBordersEnabled = it
                    saveBooleanPref("key_borders", it)
                    renderAll()
                })

                list.addView(createSectionLabel("SMART INPUT & ACTION KEY"))
                list.addView(createSettingSwitch("Auto-Caps", "Start of sentence", autoCapsEnabled) {
                    autoCapsEnabled = it
                    saveBooleanPref("auto_caps", it)
                    updateAutoCapsIfNeeded()
                })
                list.addView(createSettingSwitch("Double-Space .", "Inserts ። or .", doubleSpacePeriodEnabled) {
                    doubleSpacePeriodEnabled = it
                    saveBooleanPref("double_space_period", it)
                })
                list.addView(createSettingSwitch("Smart URL-Only Go Key", "Keeps ↵ safe in chats; switches to Go for URLs", smartUrlGoEnabled) {
                    smartUrlGoEnabled = it
                    saveBooleanPref("smart_url_go", it)
                })
                list.addView(createSettingSwitch("Guard Send Key", "2-Tap Confirm", guardSendKeyEnabled) {
                    guardSendKeyEnabled = it
                    saveBooleanPref("guard_send_key", it)
                })

                val actionRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)).apply {
                        topMargin = dp(8)
                    }
                }
                val clearDictBtn = createSimpleButton(
                    label = "Clear Learned Dictionary",
                    bgColor = "#181C26",
                    borderColor = "#333B4E",
                    textColor = "#E2E8F0",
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
                    bgColor = "#181C26",
                    borderColor = "#333B4E",
                    textColor = "#FACC15",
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

    private fun createDrawerHeader(titleText: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(10))

            val dot = View(this@FidelByteIMEService).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#FACC15"))
                }
                layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply {
                    marginEnd = dp(8)
                }
            }

            val tv = TextView(this@FidelByteIMEService).apply {
                text = titleText
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#F8FAFC"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val doneBtn = Button(this@FidelByteIMEService).apply {
                text = "Done"
                isAllCaps = false
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#0D0F14"))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#FACC15"))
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

    private fun createSectionLabel(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#FACC15"))
            setPadding(dp(4), dp(8), dp(4), dp(6))
        }
    }

    private fun createSettingSwitch(
        title: String,
        subtitle: String,
        checked: Boolean,
        onToggle: (Boolean) -> Unit
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#181C26"))
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), Color.parseColor("#2A3244"))
            }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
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
                setTextColor(Color.parseColor("#F8FAFC"))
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
                setOnCheckedChangeListener { _, isChecked ->
                    onToggle(isChecked)
                }
            }

            addView(textCol)
            addView(sw)
        }
    }

    // --- KEYBOARD ROWS ---
    private fun renderAmharicKeys() {
        val row1 = createRowLayout()
        amharicGrid[0].forEach { famKey -> row1.addView(createFidelKey(famKey, 1f)) }
        keyboardRowsContainer.addView(row1)

        val row2 = createRowLayout().apply { setPadding(dp(12), 0, dp(12), 0) }
        amharicGrid[1].forEach { famKey -> row2.addView(createFidelKey(famKey, 1f)) }
        keyboardRowsContainer.addView(row2)

        val row3 = createRowLayout().apply { setPadding(dp(18), 0, dp(4), 0) }
        amharicGrid[2].forEach { famKey -> row3.addView(createFidelKey(famKey, 1f)) }
        row3.addView(createBackspaceButton(weight = 1.45f))
        keyboardRowsContainer.addView(row3)
    }

    private fun renderLatinOrSymbolKeys() {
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
                    bgColor = if (activeShift) "#FACC15" else "#232834",
                    borderColor = if (activeShift) "#FDE047" else "#363E52",
                    textColor = if (activeShift) "#0D0F14" else "#FACC15",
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
                    bgColor = "#1E222D",
                    borderColor = "#2F3749",
                    textColor = "#FFFFFF",
                    weight = 1f,
                    heightDp = 47,
                    textSizeSp = 18.5f
                )
                keyBtn.setOnClickListener {
                    feedback(it)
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
                rowLayout.addView(createBackspaceButton(weight = 1.35f))
            }
            keyboardRowsContainer.addView(rowLayout)
        }
    }

    private fun renderBottomRow() {
        val bottomRow = createRowLayout()

        val symBtn = createSimpleButton(
            label = if (isSymbols) "ሀለ" else "?123",
            bgColor = "#232834",
            borderColor = "#363E52",
            textColor = "#F1F5F9",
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
            bgColor = "#232834",
            borderColor = "#363E52",
            textColor = "#FFFFFF",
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
            bgColor = "#232834",
            borderColor = "#363E52",
            textColor = "#F8FAFC",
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
            bgColor = "#1C202A",
            borderColor = "#2E3648",
            textColor = "#E2E8F0",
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
            bgColor = "#232834",
            borderColor = "#363E52",
            textColor = "#FFFFFF",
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

        val enterBtn = createSimpleButton(
            label = "↵",
            bgColor = "#232834",
            borderColor = "#363E52",
            textColor = "#F8FAFC",
            weight = 1.45f,
            heightDp = 47,
            textSizeSp = 19f
        )
        enterBtn.setOnClickListener {
            feedback(it)
            sendDefaultEditorAction(true)
        }
        bottomRow.addView(enterBtn)

        keyboardRowsContainer.addView(bottomRow)
    }

    // --- HELPERS ---
    private fun updateAutoCapsIfNeeded() {
        if (!autoCapsEnabled || isAmharic || isSymbols) return
        val before = currentInputConnection?.getTextBeforeCursor(4, 0)?.toString() ?: ""
        if (before.isEmpty() || before.matches(Regex(".*[.!?።]\\s*$"))) {
            isShift = true
        }
    }

    private fun createToolbarIconBtn(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 15f
            typeface = currentTypeface
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#E2E8F0"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#181C26"))
                cornerRadius = dp(9).toFloat()
                if (keyBordersEnabled) setStroke(dp(1), Color.parseColor("#2B3344"))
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

    private fun createModePill(label: String, selected: Boolean, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 11.5f
            typeface = currentTypeface
            gravity = Gravity.CENTER
            setTextColor(if (selected) Color.parseColor("#0D0F14") else Color.parseColor("#CBD5E1"))
            setPadding(dp(7), dp(4), dp(7), dp(4))
            background = GradientDrawable().apply {
                setColor(if (selected) Color.parseColor("#FACC15") else Color.parseColor("#181C26"))
                cornerRadius = dp(9).toFloat()
                if (keyBordersEnabled) {
                    setStroke(dp(1), if (selected) Color.parseColor("#FDE047") else Color.parseColor("#2B3344"))
                }
            }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(32)).apply {
                marginEnd = dp(3)
            }
            setOnClickListener {
                feedback(it)
                onClick()
            }
        }
    }

    private fun createCircleActionBtn(label: String, bgHex: String, fgHex: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(fgHex))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(bgHex))
                if (keyBordersEnabled) setStroke(dp(1), Color.parseColor("#384155"))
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

    private fun createFidelKey(primaryFamilyKey: String, weight: Float): FrameLayout {
        val forms = fidelFamilies[primaryFamilyKey] ?: fidelFamilies["ሀ"]!!
        val mainChar = forms.getOrElse(activeVowelOrder) { primaryFamilyKey }
        val badgeText = cornerBadges[primaryFamilyKey]
        val isActiveFamily = primaryFamilyKey == activeFamilyKey

        val container = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor(if (isActiveFamily) "#252A38" else "#1E222D"))
                cornerRadius = dp(8).toFloat()
                if (keyBordersEnabled) {
                    setStroke(dp(1), Color.parseColor(if (isActiveFamily) "#64748B" else "#2F3749"))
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
            setTextColor(Color.parseColor("#FFFFFF"))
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
                setTextColor(Color.parseColor("#FACC15"))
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
            activeFamilyKey = primaryFamilyKey
            commitText(mainChar)
        }

        val group = homophoneGroups[primaryFamilyKey]
        if (group != null) {
            container.setOnLongClickListener { anchor ->
                feedback(anchor)
                showHomophonePopup(anchor, group)
                true
            }
        }
        return container
    }

    private fun showHomophonePopup(anchor: View, familyKeys: List<String>) {
        dismissPopup()
        val popupRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(7), dp(7), dp(7), dp(7))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#232834"))
                cornerRadius = dp(11).toFloat()
                setStroke(dp(2), Color.parseColor("#FACC15"))
            }
        }

        familyKeys.forEach { famKey ->
            val charForOrder = fidelFamilies[famKey]?.getOrNull(activeVowelOrder) ?: famKey
            val optionBtn = TextView(this).apply {
                text = charForOrder
                textSize = 20.5f
                typeface = currentTypeface
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#FFFFFF"))
                setPadding(dp(14), dp(8), dp(14), dp(8))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#181C26"))
                    cornerRadius = dp(8).toFloat()
                    setStroke(dp(1), Color.parseColor("#384155"))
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

    private fun createBackspaceButton(weight: Float): Button {
        val btn = createSimpleButton(
            label = "⌫",
            bgColor = "#232834",
            borderColor = "#363E52",
            textColor = "#F8FAFC",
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

    private fun computePredictions(): List<String> {
        val prefix = getCurrentWordPrefix()
        val pool = if (isAmharic && !isSymbols) {
            amharicDictionary
        } else {
            (learnedWords.toList() + englishDictionary).distinct()
        }
        if (prefix.isEmpty()) {
            return if (isAmharic && !isSymbols) {
                listOf("ሰላም", "ሀዋሳ", "ህዝብ")
            } else {
                listOf("i", "the", "and")
            }
        }
        val matches = pool.filter { it.lowercase().startsWith(prefix) }
        val fallback = pool.filterNot { matches.contains(it) }
        return (matches + fallback).take(3)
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
