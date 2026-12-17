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

    private enum class TopMode { TOOLBAR, PREDICTIONS, FIDEL_STRIP }
    private enum class DrawerMode { NONE, MORE_PREDS, EMOJI, TYPOGRAPHY, THEMES, SETTINGS }

    private lateinit var prefs: SharedPreferences
    private var audioManager: AudioManager? = null

    private var isAmharic = true
    private var isShift = false
    private var isSymbols = false
    private var symbolPage = 1
    private var isSadisMode = true
    private var activeFamilyKey = "ሀ"
    private var activeVowelOrder = 5

    private var topMode = TopMode.TOOLBAR
    private var drawerMode = DrawerMode.NONE

    private var keySoundEnabled = true
    private var vibrationEnabled = true
    private var keyPreviewEnabled = true
    private var keyBordersEnabled = true
    private var autoCapsEnabled = true
    private var doubleSpacePeriodEnabled = true
    private var smartUrlGoEnabled = true
    private var guardSendKeyEnabled = false

    private var selectedThemeId = "oled_blue"
    private var selectedFontId = "noto_sans"
    private var currentTypeface: Typeface = Typeface.DEFAULT_BOLD

    private var selectedEmojiCategory = "smileys"
    private var emojiSearchQuery = ""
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

    private fun pal(): KeyboardTheme =
        FidelData.themes.firstOrNull { it.id == selectedThemeId } ?: FidelData.themes.first()

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences("fidelbyte_prefs", Context.MODE_PRIVATE)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        loadPreferences()
        resolveTypeface()
    }

            rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(p.bg))
            fitsSystemWindows = true
            setPadding(dp(6), dp(7), dp(6), dp(76))
            }
           

        topStripContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(46)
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
                topMargin = dp(5)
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
        selectedThemeId = prefs.getString("selected_theme_id", "oled_blue") ?: "oled_blue"
        selectedFontId = prefs.getString("selected_font_id", "noto_sans") ?: "noto_sans"
        learnedWords.clear()
        prefs.getStringSet("learned_words", emptySet())?.let { learnedWords.addAll(it) }
    }

    private fun resolveTypeface() {
        val option = FidelData.geezFonts.firstOrNull { it.id == selectedFontId }
        val path = option?.assetPath
        currentTypeface = if (path != null) {
            try {
                Typeface.createFromAsset(assets, path)
            } catch (_: Exception) {
                Typeface.DEFAULT_BOLD
            }
        } else {
            Typeface.DEFAULT_BOLD
        }
    }

    private fun renderAll() {
        dismissPopup()
        val p = pal()
        rootLayout.setBackgroundColor(Color.parseColor(p.bg))
        topStripContainer.removeAllViews()
        drawerContainer.removeAllViews()
        keyboardRowsContainer.removeAllViews()

        renderTopStrip(p)
        renderDrawerIfOpen(p)

        if (drawerMode == DrawerMode.NONE || drawerMode == DrawerMode.MORE_PREDS) {
            if (isAmharic && !isSymbols) {
                renderAmharicKeys(p)
            } else {
                renderLatinOrSymbolKeys(p)
            }
            renderBottomRow(p)
        }
    }

            TopMode.TOOLBAR -> {
                // 1. Left: Emoji & Font circular icon buttons
                topStripContainer.addView(createCleanCircleIcon(IconType.EMOJI, p, drawerMode == DrawerMode.EMOJI) {
                    drawerMode = if (drawerMode == DrawerMode.EMOJI) DrawerMode.NONE else DrawerMode.EMOJI
                    renderAll()
                })
                topStripContainer.addView(createToolbarBtn("ፎ", p, drawerMode == DrawerMode.TYPOGRAPHY) {
                    drawerMode = if (drawerMode == DrawerMode.TYPOGRAPHY) DrawerMode.NONE else DrawerMode.TYPOGRAPHY
                    renderAll()
                })

                // 2. Center-Left: Unified Pill-Track Segmented Switch (ሀለመ | ሳድስ)
                if (isAmharic && !isSymbols) {
                    val pillTrack = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(3), dp(3), dp(3), dp(3))
                        background = GradientDrawable().apply {
                            setColor(Color.parseColor(p.keyBg))
                            cornerRadius = dp(20).toFloat()
                            setStroke(dp(1), Color.parseColor(p.border))
                        }
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            dp(36)
                        ).apply {
                            marginStart = dp(4)
                        }
                    }

                    fun buildSwitchHalf(label: String, active: Boolean, onClick: () -> Unit): TextView {
                        return TextView(this).apply {
                            text = label
                            textSize = 13f
                            typeface = currentTypeface
                            gravity = Gravity.CENTER
                            setPadding(dp(12), dp(3), dp(12), dp(3))
                            setTextColor(Color.parseColor(if (active) "#0D0F14" else p.keyText))
                            background = if (active) {
                                GradientDrawable().apply {
                                    setColor(Color.parseColor(p.accent))
                                    cornerRadius = dp(16).toFloat()
                                }
                            } else null
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                LinearLayout.LayoutParams.MATCH_PARENT
                            )
                            setOnClickListener {
                                feedback(it)
                                onClick()
                            }
                        }
                    }

                    pillTrack.addView(buildSwitchHalf("ሀለመ", !isSadisMode) {
                        isSadisMode = false
                        activeVowelOrder = 0
                        renderAll()
                    })
                    pillTrack.addView(buildSwitchHalf("ሳድስ", isSadisMode) {
                        isSadisMode = true
                        activeVowelOrder = 5
                        renderAll()
                    })
                    topStripContainer.addView(pillTrack)
                }

                // 3. Flexible spacer to push right-side icons cleanly to the right edge
                topStripContainer.addView(View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                })

                // 4. Right-side: Tinted Chevron (>), Palette, Grid, Gear
                val tintedGoldBg = Color.argb(
                    45,
                    Color.red(Color.parseColor(p.accent)),
                    Color.green(Color.parseColor(p.accent)),
                    Color.blue(Color.parseColor(p.accent))
                )
                topStripContainer.addView(createCleanCircleIcon(IconType.CHEVRON_RIGHT, p, false, tintedGoldBg, Color.parseColor(p.accent)) {
                    topMode = TopMode.PREDICTIONS
                    renderAll()
                })
                topStripContainer.addView(createCleanCircleIcon(IconType.PALETTE, p, drawerMode == DrawerMode.THEMES) {
                    drawerMode = if (drawerMode == DrawerMode.THEMES) DrawerMode.NONE else DrawerMode.THEMES
                    renderAll()
                })
                topStripContainer.addView(createCleanCircleIcon(IconType.GRID, p, false) {
                    drawerMode = DrawerMode.NONE
                    topMode = TopMode.FIDEL_STRIP
                    renderAll()
                })
                topStripContainer.addView(createCleanCircleIcon(IconType.SETTINGS, p, drawerMode == DrawerMode.SETTINGS) {
                    drawerMode = if (drawerMode == DrawerMode.SETTINGS) DrawerMode.NONE else DrawerMode.SETTINGS
                    renderAll()
                })
            }
    private enum class IconType { EMOJI, CHEVRON_RIGHT, PALETTE, GRID, SETTINGS }

    private fun createCleanCircleIcon(
        type: IconType,
        p: KeyboardTheme,
        isActive: Boolean,
        customBgColor: Int? = null,
        customTintColor: Int? = null,
        onClick: () -> Unit
    ): View {
        val bgColor = customBgColor ?: Color.parseColor(if (isActive) p.accent else p.specialKeyBg)
        val tintColor = customTintColor ?: Color.parseColor(if (isActive) "#0D0F14" else p.keyText)

        return object : View(this) {
            private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = dp(2).toFloat()
                strokeCap = android.graphics.Paint.Cap.ROUND
                strokeJoin = android.graphics.Paint.Join.ROUND
            }
            private val fillPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = android.graphics.Paint.Style.FILL
            }

            override fun onDraw(canvas: android.graphics.Canvas) {
                super.onDraw(canvas)
                val cx = width / 2f
                val cy = height / 2f
                val r = dp(9).toFloat()

                when (type) {
                    IconType.EMOJI -> {
                        canvas.drawCircle(cx, cy, r, paint)
                        canvas.drawCircle(cx - dp(3), cy - dp(2), dp(1).toFloat(), fillPaint)
                        canvas.drawCircle(cx + dp(3), cy - dp(2), dp(1).toFloat(), fillPaint)
                        val mouth = android.graphics.RectF(cx - dp(4), cy - dp(3), cx + dp(4), cy + dp(4))
                        canvas.drawArc(mouth, 20f, 140f, false, paint)
                    }
                    IconType.CHEVRON_RIGHT -> {
                        val path = android.graphics.Path().apply {
                            moveTo(cx - dp(2), cy - dp(5))
                            lineTo(cx + dp(3), cy)
                            lineTo(cx - dp(2), cy + dp(5))
                        }
                        canvas.drawPath(path, paint)
                    }
                    IconType.PALETTE -> {
                        canvas.drawCircle(cx, cy, r, paint)
                        canvas.drawCircle(cx - dp(3), cy - dp(2), dp(1).toFloat(), fillPaint)
                        canvas.drawCircle(cx + dp(2), cy - dp(3), dp(1).toFloat(), fillPaint)
                        canvas.drawCircle(cx + dp(3), cy + dp(1), dp(1).toFloat(), fillPaint)
                    }
                    IconType.GRID -> {
                        val box = dp(3).toFloat()
                        val gap = dp(2).toFloat()
                        canvas.drawRoundRect(cx - gap - box, cy - gap - box, cx - gap, cy - gap, 3f, 3f, paint)
                        canvas.drawRoundRect(cx + gap, cy - gap - box, cx + gap + box, cy - gap, 3f, 3f, paint)
                        canvas.drawRoundRect(cx - gap - box, cy + gap, cx - gap, cy + gap + box, 3f, 3f, paint)
                        canvas.drawRoundRect(cx + gap, cy + gap, cx + gap + box, cy + gap + box, 3f, 3f, paint)
                    }
                    IconType.SETTINGS -> {
                        canvas.drawCircle(cx, cy, dp(4).toFloat(), paint)
                        for (i in 0 until 8) {
                            val angle = Math.toRadians(i * 45.0)
                            val x1 = (cx + Math.cos(angle) * dp(6)).toFloat()
                            val y1 = (cy + Math.sin(angle) * dp(6)).toFloat()
                            val x2 = (cx + Math.cos(angle) * dp(9)).toFloat()
                            val y2 = (cy + Math.sin(angle) * dp(9)).toFloat()
                            canvas.drawLine(x1, y1, x2, y2, paint)
                        }
                    }
                }
            }
        }.apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(bgColor)
            }
            layoutParams = LinearLayout.LayoutParams(dp(35), dp(35)).apply {
                marginStart = dp(2)
                marginEnd = dp(2)
            }
            setOnClickListener {
                feedback(it)
                onClick()
            }
        }
    }

            TopMode.PREDICTIONS -> {
                val backBtn = TextView(this).apply {
                    text = "<"
                    textSize = 20f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.parseColor(p.text))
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
                        textSize = 15.5f
                        typeface = if (isAmharic && !isSymbols) currentTypeface else Typeface.DEFAULT
                        setTextColor(Color.parseColor(p.text))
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
                        topStripContainer.addView(View(this).apply {
                            setBackgroundColor(Color.parseColor(p.border))
                            layoutParams = LinearLayout.LayoutParams(dp(1), dp(22)).apply {
                                gravity = Gravity.CENTER_VERTICAL
                            }
                        })
                    }
                }

                val moreBtn = TextView(this).apply {
                    text = "•••"
                    textSize = 14f
                    setTextColor(Color.parseColor(p.accent))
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

                val baseKey = FidelData.homophoneGroups.entries.firstOrNull { it.value.contains(activeFamilyKey) }?.key
                if (baseKey != null) {
                    FidelData.homophoneGroups[baseKey]?.forEach { variantFam ->
                        val active = variantFam == activeFamilyKey
                        stripRow.addView(createStripChip(variantFam, active, p) {
                            activeFamilyKey = variantFam
                            val newChar = FidelData.fidelFamilies[variantFam]?.getOrNull(activeVowelOrder) ?: variantFam
                            replaceLastCharWith(newChar)
                            renderAll()
                        })
                    }
                    stripRow.addView(TextView(this).apply {
                        text = "$activeFamilyKey ቤት"
                        textSize = 11.5f
                        typeface = currentTypeface
                        setTextColor(Color.parseColor(p.accent))
                        setPadding(dp(6), 0, dp(8), 0)
                    })
                }

                val forms = FidelData.fidelFamilies[activeFamilyKey] ?: FidelData.fidelFamilies["ሀ"] ?: emptyList()
                forms.forEachIndexed { idx, glyph ->
                    stripRow.addView(createStripChip(glyph, idx == activeVowelOrder, p) {
                        activeVowelOrder = idx
                        replaceLastCharWith(glyph)
                        renderAll()
                    })
                }

                scroll.addView(stripRow)
                topStripContainer.addView(scroll)

                topStripContainer.addView(createCircleBtn("×", p.specialKeyBg, p.text, p) {
                    topMode = TopMode.TOOLBAR
                    renderAll()
                })
            }
        }
    }

    private fun renderDrawerIfOpen(p: KeyboardTheme) {
        if (drawerMode == DrawerMode.NONE) {
            drawerContainer.visibility = View.GONE
            return
        }
        drawerContainer.visibility = View.VISIBLE

        when (drawerMode) {
            DrawerMode.MORE_PREDS -> {
                computePredictions(9).chunked(3).forEach { group ->
                    val r = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40)).apply {
                            bottomMargin = dp(4)
                        }
                    }
                    group.forEachIndexed { idx, w ->
                        val cell = TextView(this).apply {
                            text = w
                            textSize = 14.5f
                            typeface = if (isAmharic && !isSymbols) currentTypeface else Typeface.DEFAULT
                            gravity = Gravity.CENTER
                            setTextColor(Color.parseColor(p.text))
                            background = roundedBox(p.keyBg, p.border, 8)
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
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
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44)).apply {
                        bottomMargin = dp(6)
                    }
                }
                val searchBox = EditText(this).apply {
                    hint = "Search emojis or flags (e.g. skull, ethiopia)"
                    setText(emojiSearchQuery)
                    setHintTextColor(Color.parseColor(p.subText))
                    setTextColor(Color.parseColor(p.text))
                    textSize = 13f
                    setPadding(dp(12), dp(6), dp(12), dp(6))
                    background = roundedBox(p.keyBg, p.border, 10)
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
                    textSize = 13.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.parseColor(p.accentText))
                    background = roundedBox(p.accent, p.accent, 10)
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
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(38)).apply {
                        bottomMargin = dp(6)
                    }
                }
                val catRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

                catRow.addView(createStripChip("🕒", selectedEmojiCategory == "recent", p) {
                    selectedEmojiCategory = "recent"
                    renderAll()
                })
                FidelData.emojiCategories.forEach { cat ->
                    catRow.addView(createStripChip(cat.icon, selectedEmojiCategory == cat.id, p) {
                        selectedEmojiCategory = cat.id
                        renderAll()
                    })
                }
                catScroll.addView(catRow)
                drawerContainer.addView(catScroll)

                val entries: List<Pair<String, String>> = when {
                    emojiSearchQuery.isNotEmpty() -> {
                        FidelData.emojiCategories.flatMap { it.items }.filter { (glyph, kw) ->
                            kw.lowercase().contains(emojiSearchQuery) || glyph.contains(emojiSearchQuery)
                        }
                    }
                    selectedEmojiCategory == "recent" -> {
                        (prefs.getString("recent_emojis", "") ?: "")
                            .split(",").filter { it.isNotEmpty() }.map { it to it }
                    }
                    else -> {
                        FidelData.emojiCategories.firstOrNull { it.id == selectedEmojiCategory }?.items ?: emptyList()
                    }
                }

                val scroll = ScrollView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(200))
                }
                val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                entries.chunked(7).forEach { rowItems ->
                    val r = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44))
                    }
                    rowItems.forEach { (glyph, _) ->
                        r.addView(TextView(this).apply {
                            text = glyph
                            textSize = 22f
                            gravity = Gravity.CENTER
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                            setOnClickListener {
                                feedback(it)
                                commitText(glyph)
                                saveRecentEmoji(glyph)
                            }
                        })
                    }
                    grid.addView(r)
                }
                scroll.addView(grid)
                drawerContainer.addView(scroll)
            }

            DrawerMode.TYPOGRAPHY -> {
                drawerContainer.addView(createDrawerHeader("TYPOGRAPHY ENGINE", p))
                FidelData.geezFonts.forEach { opt ->
                    val active = selectedFontId == opt.id
                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(14), dp(12), dp(14), dp(12))
                        background = roundedBox(
                            fillHex = p.keyBg,
                            strokeHex = if (active) p.accent else p.border,
                            radiusDp = 12,
                            strokeDp = if (active) 2 else 1
                        )
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = dp(8)
                        }
                        setOnClickListener {
                            feedback(it)
                            selectedFontId = opt.id
                            prefs.edit().putString("selected_font_id", opt.id).apply()
                            resolveTypeface()
                            renderAll()
                        }
                    }

                    val topLine = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }
                    topLine.addView(TextView(this).apply {
                        text = opt.name
                        textSize = 15.5f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(Color.parseColor(p.text))
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    topLine.addView(TextView(this).apply {
                        text = opt.tag
                        textSize = 11.5f
                        setTextColor(Color.parseColor(p.accent))
                        setPadding(dp(8), dp(3), dp(8), dp(3))
                        background = roundedBox(p.specialKeyBg, p.border, 8)
                    })
                    card.addView(topLine)
                    card.addView(TextView(this).apply {
                        text = opt.sample
                        textSize = 14.5f
                        typeface = currentTypeface
                        setTextColor(Color.parseColor(p.subText))
                        setPadding(0, dp(6), 0, 0)
                    })
                    drawerContainer.addView(card)
                }
            }

            DrawerMode.THEMES -> {
                drawerContainer.addView(createDrawerHeader("22 CHROMATIC THEMES", p))
                val scroll = ScrollView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(250))
                }
                val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                FidelData.themes.chunked(2).forEach { pair ->
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = dp(8)
                        }
                    }
                    pair.forEachIndexed { idx, t ->
                        val active = t.id == selectedThemeId
                        val tile = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            setPadding(dp(12), dp(14), dp(12), dp(14))
                            background = roundedBox(
                                fillHex = t.keyBg,
                                strokeHex = if (active) p.accent else t.border,
                                radiusDp = 12,
                                strokeDp = if (active) 2 else 1
                            )
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                                if (idx == 0) marginEnd = dp(8)
                            }
                            setOnClickListener {
                                feedback(it)
                                selectedThemeId = t.id
                                prefs.edit().putString("selected_theme_id", t.id).apply()
                                renderAll()
                            }
                        }
                        tile.addView(TextView(this).apply {
                            text = t.name
                            textSize = 13.5f
                            typeface = Typeface.DEFAULT_BOLD
                            setTextColor(Color.parseColor(t.text))
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        tile.addView(View(this).apply {
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(Color.parseColor(t.accent))
                            }
                            layoutParams = LinearLayout.LayoutParams(dp(12), dp(12))
                        })
                        row.addView(tile)
                    }
                    grid.addView(row)
                }
                scroll.addView(grid)
                drawerContainer.addView(scroll)
            }

            DrawerMode.SETTINGS -> {
                drawerContainer.addView(createDrawerHeader("FIDELBYTE CONTROL CORE", p))
                val scroll = ScrollView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(290))
                }
                val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

                list.addView(createSectionLabel("HAPTICS & FEEDBACK", p))
                list.addView(createSettingSwitch("Key Sound", "Acoustic click", keySoundEnabled, p) {
                    keySoundEnabled = it; prefs.edit().putBoolean("key_sound", it).apply()
                })
                list.addView(createSettingSwitch("Vibration", "Tactile pulse", vibrationEnabled, p) {
                    vibrationEnabled = it; prefs.edit().putBoolean("vibration", it).apply()
                })
                list.addView(createSettingSwitch("Key Preview", "Pop-up bubble", keyPreviewEnabled, p) {
                    keyPreviewEnabled = it; prefs.edit().putBoolean("key_preview", it).apply()
                })
                list.addView(createSettingSwitch("Key Borders", "Crisp outlines", keyBordersEnabled, p) {
                    keyBordersEnabled = it; prefs.edit().putBoolean("key_borders", it).apply(); renderAll()
                })

                list.addView(createSectionLabel("SMART INPUT & ACTION KEY", p))
                list.addView(createSettingSwitch("Auto-Caps", "Start of sentence", autoCapsEnabled, p) {
                    autoCapsEnabled = it; prefs.edit().putBoolean("auto_caps", it).apply()
                })
                list.addView(createSettingSwitch("Double-Space .", "Inserts ። or .", doubleSpacePeriodEnabled, p) {
                    doubleSpacePeriodEnabled = it; prefs.edit().putBoolean("double_space_period", it).apply()
                })
                list.addView(createSettingSwitch("Smart URL-Only Go Key", "Keeps ↵ safe in chats; switches to Go only for URLs/domains", smartUrlGoEnabled, p) {
                    smartUrlGoEnabled = it; prefs.edit().putBoolean("smart_url_go", it).apply()
                })
                list.addView(createSettingSwitch("Guard Send Key (2-Tap Confirm)", "Prevent accidental sends", guardSendKeyEnabled, p) {
                    guardSendKeyEnabled = it; prefs.edit().putBoolean("guard_send_key", it).apply()
                })

                val actionRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)).apply {
                        topMargin = dp(8)
                    }
                }
                val clearBtn = createKeyBtn("Clear Learned Dictionary", p.keyBg, p.border, p.text, 1f, 40, 12f)
                clearBtn.setOnClickListener {
                    feedback(it)
                    learnedWords.clear()
                    prefs.edit().remove("learned_words").apply()
                }
                val resetBtn = createKeyBtn("Factory Defaults", p.keyBg, p.border, p.accent, 1f, 40, 12f)
                resetBtn.setOnClickListener {
                    feedback(it)
                    prefs.edit().clear().apply()
                    loadPreferences()
                    resolveTypeface()
                    renderAll()
                }
                actionRow.addView(clearBtn)
                actionRow.addView(resetBtn)
                list.addView(actionRow)

                scroll.addView(list)
                drawerContainer.addView(scroll)
            }

            DrawerMode.NONE -> Unit
        }
    }

    private fun renderAmharicKeys(p: KeyboardTheme) {
        val row1 = createRowLayout()
        FidelData.amharicGrid[0].forEach { fam -> row1.addView(createFidelKey(fam, 1f, p)) }
        keyboardRowsContainer.addView(row1)

        val row2 = createRowLayout().apply { setPadding(dp(12), 0, dp(12), 0) }
        FidelData.amharicGrid[1].forEach { fam -> row2.addView(createFidelKey(fam, 1f, p)) }
        keyboardRowsContainer.addView(row2)

        val row3 = createRowLayout().apply { setPadding(dp(14), 0, dp(2), 0) }
        FidelData.amharicGrid[2].forEach { fam -> row3.addView(createFidelKey(fam, 1f, p)) }
        row3.addView(createBackspaceButton(weight = 1.6f, p = p))
        keyboardRowsContainer.addView(row3)
    }

    private fun renderLatinOrSymbolKeys(p: KeyboardTheme) {
        val rows = when {
            isSymbols && symbolPage == 1 -> FidelData.symbolRowsPage1
            isSymbols && symbolPage == 2 -> FidelData.symbolRowsPage2
            else -> listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                listOf("z", "x", "c", "v", "b", "n", "m")
            )
        }

        rows.forEachIndexed { rowIdx, keys ->
            val r = createRowLayout()
            if (rowIdx == 1 && !isSymbols) r.setPadding(dp(14), 0, dp(14), 0)

            if (rowIdx == 2) {
                val activeShift = isShift && !isSymbols
                val leftBtn = createKeyBtn(
                    label = if (isSymbols) (if (symbolPage == 1) "፩፪" else "123") else "⬆",
                    bgHex = if (activeShift) p.accent else p.specialKeyBg,
                    borderHex = if (activeShift) p.accent else p.border,
                    textHex = if (activeShift) p.accentText else p.accent,
                    weight = 1.5f,
                    heightDp = 50,
                    textSizeSp = if (isSymbols) 14f else 18f
                )
                leftBtn.setOnClickListener {
                    feedback(it)
                    if (isSymbols) {
                        symbolPage = if (symbolPage == 1) 2 else 1
                    } else {
                        isShift = !isShift
                    }
                    renderAll()
                }
                r.addView(leftBtn)
            }

            keys.forEach { raw ->
                val label = if (!isSymbols && isShift) raw.uppercase() else raw
                val btn = createKeyBtn(label, p.keyBg, p.border, p.text, 1f, 50, 19.5f)
                btn.setOnClickListener {
                    feedback(it)
                    pendingSendConfirm = false
                    commitText(label)
                    if (!isAmharic && !isSymbols && raw.length == 1) {
                        val prefix = getCurrentWordPrefix()
                        if (prefix.length >= 2) {
                            learnedWords.add(prefix)
                            prefs.edit().putStringSet("learned_words", learnedWords).apply()
                        }
                    }
                    if (isShift && !isSymbols) isShift = false
                    if (!isSymbols && topMode == TopMode.TOOLBAR) topMode = TopMode.PREDICTIONS
                    renderAll()
                }
                val alts = FidelData.symbolAlts[raw]
                if (!alts.isNullOrEmpty()) {
                    btn.setOnLongClickListener { anchor ->
                        feedback(anchor)
                        showPopupOptions(anchor, alts, p) { chosen ->
                            commitText(chosen)
                        }
                        true
                    }
                }
                r.addView(btn)
            }

            if (rowIdx == 2) {
                r.addView(createBackspaceButton(weight = 1.5f, p = p))
            }
            keyboardRowsContainer.addView(r)
        }
    }

    private fun renderBottomRow(p: KeyboardTheme) {
        val bottomRow = createRowLayout()

        val symBtn = createKeyBtn(
            label = if (isSymbols) (if (isAmharic) "ሀለ" else "ABC") else "?123",
            bgHex = p.specialKeyBg,
            borderHex = p.border,
            textHex = p.text,
            weight = 1.45f,
            heightDp = 52,
            textSizeSp = 14f
        )
        symBtn.setOnClickListener {
            feedback(it)
            isSymbols = !isSymbols
            symbolPage = 1
            renderAll()
        }
        bottomRow.addView(symBtn)

        val commaChar = if (isAmharic && !isSymbols) "፣" else ","
        val commaBtn = createKeyBtn(commaChar, p.specialKeyBg, p.border, p.text, 0.95f, 52, 18.5f)
        commaBtn.setOnClickListener { feedback(it); commitText(commaChar) }
        bottomRow.addView(commaBtn)

        val langBtn = createKeyBtn(
            label = if (isAmharic) "AB\nሀለ" else "ሀለ\nAB",
            bgHex = p.specialKeyBg,
            borderHex = p.border,
            textHex = p.text,
            weight = 1.35f,
            heightDp = 52,
            textSizeSp = 12f
        )
        langBtn.setOnClickListener {
            feedback(it)
            isAmharic = !isAmharic
            isSymbols = false
            updateAutoCapsIfNeeded()
            renderAll()
        }
        bottomRow.addView(langBtn)

        val spaceBtn = createKeyBtn(
            label = if (isAmharic) "አማርኛ" else "English",
            bgHex = p.keyBg,
            borderHex = p.border,
            textHex = p.text,
            weight = 3.4f,
            heightDp = 52,
            textSizeSp = 14.5f
        )
        spaceBtn.setOnClickListener {
            feedback(it)
            val now = System.currentTimeMillis()
            if (doubleSpacePeriodEnabled && now - lastSpaceTapTime < 350L) {
                replaceLastCharWith(if (isAmharic && !isSymbols) "። " else ". ")
                lastSpaceTapTime = 0L
                updateAutoCapsIfNeeded()
            } else {
                commitText(" ")
                lastSpaceTapTime = now
            }
        }
        bottomRow.addView(spaceBtn)

        val periodChar = if (isAmharic && !isSymbols) "።" else "."
        val periodBtn = createKeyBtn(periodChar, p.specialKeyBg, p.border, p.text, 0.95f, 52, 18.5f)
        periodBtn.setOnClickListener {
            feedback(it)
            commitText(periodChar)
            updateAutoCapsIfNeeded()
        }
        bottomRow.addView(periodBtn)

        val urlLike = smartUrlGoEnabled && isCurrentInputUrlLike()
        val enterLabel = if (pendingSendConfirm) "✓" else if (urlLike) "Go" else "↵"
        val enterBtn = createKeyBtn(
            label = enterLabel,
            bgHex = if (pendingSendConfirm || urlLike) p.accent else p.specialKeyBg,
            borderHex = if (pendingSendConfirm || urlLike) p.accent else p.border,
            textHex = if (pendingSendConfirm || urlLike) p.accentText else p.text,
            weight = 1.6f,
            heightDp = 52,
            textSizeSp = if (urlLike) 14f else 21f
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

    private fun createFidelKey(primaryFamilyKey: String, weight: Float, p: KeyboardTheme): FrameLayout {
        val forms = FidelData.fidelFamilies[primaryFamilyKey] ?: FidelData.fidelFamilies["ሀ"]!!
        val mainChar = forms.getOrElse(activeVowelOrder) { primaryFamilyKey }
        val badgeText = FidelData.cornerBadges[primaryFamilyKey]
        val isActiveFamily = primaryFamilyKey == activeFamilyKey

        val container = FrameLayout(this).apply {
            background = roundedBox(
                fillHex = if (isActiveFamily) p.specialKeyBg else p.keyBg,
                strokeHex = if (isActiveFamily) p.accent else p.border,
                radiusDp = 9
            )
            layoutParams = LinearLayout.LayoutParams(0, dp(50), weight).apply {
                leftMargin = dp(2)
                rightMargin = dp(2)
            }
        }

        container.addView(TextView(this).apply {
            text = mainChar
            textSize = 20.5f
            typeface = currentTypeface
            setTextColor(Color.parseColor(p.text))
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        })

        if (badgeText != null) {
            container.addView(TextView(this).apply {
                text = badgeText
                textSize = 9f
                typeface = currentTypeface
                setTextColor(Color.parseColor(p.accent))
                setPadding(0, dp(2), dp(4), 0)
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                )
            })
        }

        container.setOnClickListener {
            feedback(it)
            pendingSendConfirm = false
            activeFamilyKey = primaryFamilyKey
            commitText(mainChar)
            if (topMode == TopMode.TOOLBAR) topMode = TopMode.PREDICTIONS
            renderAll()
        }

        val group = FidelData.homophoneGroups[primaryFamilyKey]
        if (group != null) {
            container.setOnLongClickListener { anchor ->
                feedback(anchor)
                val opts = group.map { fam ->
                    FidelData.fidelFamilies[fam]?.getOrNull(activeVowelOrder) ?: fam
                }
                showPopupOptions(anchor, opts, p) { chosen ->
                    val chosenFam = group.getOrNull(opts.indexOf(chosen)) ?: primaryFamilyKey
                    activeFamilyKey = chosenFam
                    commitText(chosen)
                    renderAll()
                }
                true
            }
        }
        return container
    }

    private fun showPopupOptions(
        anchor: View,
        options: List<String>,
        p: KeyboardTheme,
        onSelect: (String) -> Unit
    ) {
        dismissPopup()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(6), dp(6), dp(6), dp(6))
            background = roundedBox(p.specialKeyBg, p.accent, 11, strokeDp = 2)
        }
        options.forEach { opt ->
            row.addView(TextView(this).apply {
                text = opt
                textSize = 20f
                typeface = currentTypeface
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor(p.text))
                setPadding(dp(13), dp(8), dp(13), dp(8))
                background = roundedBox(p.keyBg, p.border, 8)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    leftMargin = dp(3)
                    rightMargin = dp(3)
                }
                setOnClickListener {
                    feedback(it)
                    dismissPopup()
                    onSelect(opt)
                }
            })
        }
        val pw = PopupWindow(row, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, false).apply {
            isOutsideTouchable = true
            elevation = dp(10).toFloat()
        }
        row.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        pw.showAsDropDown(
            anchor,
            (anchor.width - row.measuredWidth) / 2,
            -(anchor.height + row.measuredHeight + dp(6))
        )
        activePopup = pw
    }

    private fun dismissPopup() {
        activePopup?.dismiss()
        activePopup = null
    }

    private fun createBackspaceButton(weight: Float, p: KeyboardTheme): Button {
        val btn = createKeyBtn("⌫", p.specialKeyBg, p.border, p.text, weight, 50, 19f)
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
                                repeatHandler.postDelayed(this, 60)
                            }
                        }
                    }, 360)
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

    private fun createToolbarBtn(label: String, p: KeyboardTheme, active: Boolean, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 15.5f
            typeface = currentTypeface
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(if (active) p.accent else p.text))
            background = roundedBox(p.keyBg, if (active) p.accent else p.border, 9)
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { marginEnd = dp(3) }
            setOnClickListener { feedback(it); onClick() }
        }
    }

    private fun createModePill(label: String, selected: Boolean, p: KeyboardTheme, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 12f
            typeface = currentTypeface
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(if (selected) p.accentText else p.text))
            setPadding(dp(8), dp(4), dp(8), dp(4))
            background = roundedBox(
                fillHex = if (selected) p.accent else p.keyBg,
                strokeHex = if (selected) p.accent else p.border,
                radiusDp = 9
            )
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34)).apply { marginEnd = dp(3) }
            setOnClickListener { feedback(it); onClick() }
        }
    }

    private fun createStripChip(label: String, selected: Boolean, p: KeyboardTheme, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 15.5f
            typeface = currentTypeface
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(if (selected) p.accentText else p.text))
            setPadding(dp(11), dp(4), dp(11), dp(4))
            background = roundedBox(
                fillHex = if (selected) p.accent else p.keyBg,
                strokeHex = if (selected) p.accent else p.border,
                radiusDp = 9
            )
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34)).apply { marginEnd = dp(4) }
            setOnClickListener { feedback(it); onClick() }
        }
    }

    private fun createCircleBtn(label: String, bgHex: String, fgHex: String, p: KeyboardTheme, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(fgHex))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(bgHex))
                if (keyBordersEnabled) setStroke(dp(1), Color.parseColor(p.border))
            }
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(3) }
            setOnClickListener { feedback(it); onClick() }
        }
    }

    private fun createDrawerHeader(title: String, p: KeyboardTheme): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(10))
            addView(View(this@FidelByteIMEService).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(p.accent))
                }
                layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply { marginEnd = dp(8) }
            })
            addView(TextView(this@FidelByteIMEService).apply {
                text = title
                textSize = 13.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(p.text))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(Button(this@FidelByteIMEService).apply {
                text = "Done"
                isAllCaps = false
                textSize = 13.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(p.accentText))
                background = roundedBox(p.accent, p.accent, 16)
                layoutParams = LinearLayout.LayoutParams(dp(74), dp(34))
                setOnClickListener { feedback(it); drawerMode = DrawerMode.NONE; renderAll() }
            })
        }
    }

    private fun createSectionLabel(text: String, p: KeyboardTheme): TextView = TextView(this).apply {
        this.text = text
        textSize = 11f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.parseColor(p.accent))
        setPadding(dp(4), dp(8), dp(4), dp(6))
    }

    private fun createSettingSwitch(
        title: String,
        subtitle: String,
        checked: Boolean,
        p: KeyboardTheme,
        onToggle: (Boolean) -> Unit
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = roundedBox(p.keyBg, p.border, 10)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(6)
            }
            val col = LinearLayout(this@FidelByteIMEService).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(this@FidelByteIMEService).apply {
                text = title
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(p.text))
            })
            col.addView(TextView(this@FidelByteIMEService).apply {
                text = subtitle
                textSize = 11.5f
                setTextColor(Color.parseColor(p.subText))
            })
            addView(col)
            addView(Switch(this@FidelByteIMEService).apply {
                isChecked = checked
                setOnCheckedChangeListener { _, isChecked -> onToggle(isChecked) }
            })
        }
    }

    private fun createRowLayout(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(6) }
    }

    private fun createKeyBtn(
        label: String,
        bgHex: String,
        borderHex: String,
        textHex: String,
        weight: Float,
        heightDp: Int,
        textSizeSp: Float
    ): Button = Button(this).apply {
        text = label
        isAllCaps = false
        minWidth = 0
        minimumWidth = 0
        minHeight = 0
        minimumHeight = 0
        setTextColor(Color.parseColor(textHex))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
        typeface = currentTypeface
        setPadding(0, 0, 0, 0)
        background = roundedBox(bgHex, borderHex, 9)
        layoutParams = LinearLayout.LayoutParams(0, dp(heightDp), weight).apply {
            leftMargin = dp(2)
            rightMargin = dp(2)
        }
    }

    private fun roundedBox(fillHex: String, strokeHex: String, radiusDp: Int, strokeDp: Int = 1): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(fillHex))
            cornerRadius = dp(radiusDp).toFloat()
            if (keyBordersEnabled) setStroke(dp(strokeDp), Color.parseColor(strokeHex))
        }
    }

    private fun isCurrentInputUrlLike(): Boolean {
        val before = currentInputConnection?.getTextBeforeCursor(48, 0)?.toString()?.trim() ?: return false
        return before.startsWith("http://", true) || before.startsWith("https://", true) || before.startsWith("www.", true)
    }

    private fun updateAutoCapsIfNeeded() {
        if (!autoCapsEnabled || isAmharic || isSymbols) return
        val before = currentInputConnection?.getTextBeforeCursor(4, 0)?.toString() ?: ""
        if (before.isEmpty() || before.matches(Regex(".*[.!?።]\\s*$"))) isShift = true
    }

    private fun saveRecentEmoji(glyph: String) {
        val updated = (listOf(glyph) + (prefs.getString("recent_emojis", "") ?: "").split(","))
            .filter { it.isNotEmpty() }.distinct().take(24)
        prefs.edit().putString("recent_emojis", updated.joinToString(",")).apply()
    }

    private fun getCurrentWordPrefix(): String {
        val before = currentInputConnection?.getTextBeforeCursor(32, 0)?.toString() ?: return ""
        return before.takeLastWhile { !it.isWhitespace() }.lowercase()
    }

    private fun computePredictions(limit: Int): List<String> {
        val prefix = getCurrentWordPrefix()
        if (prefix.isEmpty()) {
            return if (isAmharic && !isSymbols) {
                FidelData.amharicWords.take(limit)
            } else {
                listOf("i", "the", "and", "to", "you", "for", "hello", "thanks", "please").take(limit)
            }
        }
        return if (isAmharic && !isSymbols) {
            val famMatch = FidelData.amharicWords.filter { word ->
                word.length >= prefix.length && prefix.indices.all { idx ->
                    val pCode = prefix[idx].code
                    val wCode = word[idx].code
                    if (pCode in 0x1200..0x137F && wCode in 0x1200..0x137F) {
                        ((pCode - 0x1200) shr 3) == ((wCode - 0x1200) shr 3)
                    } else pCode == wCode
                }
            }
            (famMatch + FidelData.amharicWords).distinct().take(limit)
        } else {
            val pool = (learnedWords.toList() + FidelData.englishWords).distinct()
            val matches = pool.filter { it.lowercase().startsWith(prefix) }
            (matches + pool).distinct().take(limit)
        }
    }

    private fun replaceCurrentPrefixWith(replacement: String) {
        val ic = currentInputConnection ?: return
        val prefix = getCurrentWordPrefix()
        if (prefix.isNotEmpty()) ic.deleteSurroundingText(prefix.length, 0)
        ic.commitText(replacement, 1)
    }

    private fun commitText(text: String) {
        currentInputConnection?.commitText(text, 1)
    }

    private fun replaceLastCharWith(newChar: String) {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(1, 0)
        if (!before.isNullOrEmpty()) ic.deleteSurroundingText(1, 0)
        ic.commitText(newChar, 1)
    }

    private fun deleteOneChar() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (selected.isNullOrEmpty()) ic.deleteSurroundingText(1, 0) else ic.commitText("", 1)
    }

    private fun feedback(view: View) {
        if (vibrationEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (keySoundEnabled) audioManager?.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD)
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()
}
