package com.fidelbyte.keyboard

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout

class FidelByteIMEService : InputMethodService() {

    private var isAmharic = true
    private var isShift = false
    private var isSymbols = false
    private var activeBaseIndex = 0
    private var activeVowelOrder = 0 // 0 = ግዕዝ, 5 = ሳድስ

    private lateinit var rootLayout: LinearLayout
    private lateinit var vowelStrip: LinearLayout
    private lateinit var keyboardRowsContainer: LinearLayout

    private val repeatHandler = Handler(Looper.getMainLooper())
    private var isDeleting = false

    // 33 Core Amharic Fidel Families (7 orders each: ግዕዝ, ካዕብ, ሣልስ, ራብዕ, ኃምስ, ሳድስ, ሳብዕ)
    private val amharicFamilies = listOf(
        listOf("ሀ", "ሁ", "ሂ", "ሃ", "ሄ", "ህ", "ሆ"),
        listOf("ለ", "ሉ", "ሊ", "ላ", "ሌ", "ል", "ሎ"),
        listOf("ሐ", "ሑ", "ሒ", "ሓ", "ሔ", "ሕ", "ሖ"),
        listOf("መ", "ሙ", "ሚ", "ማ", "ሜ", "ም", "ሞ"),
        listOf("ሠ", "ሡ", "ሢ", "ሣ", "ሤ", "ሥ", "ሦ"),
        listOf("ረ", "ሩ", "ሪ", "ራ", "ሬ", "ር", "ሮ"),
        listOf("ሰ", "ሱ", "ሲ", "ሳ", "ሴ", "ስ", "ሶ"),
        listOf("ሸ", "ሹ", "ሺ", "ሻ", "ሼ", "ሽ", "ሾ"),
        listOf("ቀ", "ቁ", "ቂ", "ቃ", "ቄ", "ቅ", "ቆ"),
        listOf("በ", "ቡ", "ቢ", "ባ", "ቤ", "ብ", "ቦ"),
        listOf("ተ", "ቱ", "ቲ", "ታ", "ቴ", "ት", "ቶ"),
        listOf("ቸ", "ቹ", "ቺ", "ቻ", "ቼ", "ች", "ቾ"),
        listOf("ኀ", "ኁ", "ኂ", "ኃ", "ኄ", "ኅ", "ኆ"),
        listOf("ነ", "ኑ", "ኒ", "ና", "ኔ", "ን", "ኖ"),
        listOf("ኘ", "ኙ", "ኚ", "ኛ", "ኜ", "ኝ", "ኞ"),
        listOf("አ", "ኡ", "ኢ", "ኣ", "ኤ", "እ", "ኦ"),
        listOf("ከ", "ኩ", "ኪ", "ካ", "ኬ", "ክ", "ኮ"),
        listOf("ኸ", "ኹ", "ኺ", "ኻ", "ኼ", "ኽ", "ኾ"),
        listOf("ወ", "ዉ", "ዊ", "ዋ", "ዌ", "ው", "ዎ"),
        listOf("ዐ", "ዑ", "ዒ", "ዓ", "ዔ", "ዕ", "ዖ"),
        listOf("ዘ", "ዙ", "ዚ", "ዛ", "ዜ", "ዝ", "ዞ"),
        listOf("ዠ", "ዡ", "ዢ", "ዣ", "ዤ", "ዥ", "ዦ"),
        listOf("የ", "ዩ", "ዪ", "ያ", "ዬ", "ይ", "ዮ"),
        listOf("ደ", "ዱ", "ዲ", "ዳ", "ዴ", "ድ", "ዶ"),
        listOf("ጀ", "ጁ", "ጂ", "ጃ", "ጄ", "ጅ", "ጆ"),
        listOf("ገ", "ጉ", "ጊ", "ጋ", "ጌ", "ግ", "ጎ"),
        listOf("ጠ", "ጡ", "ጢ", "ጣ", "ጤ", "ጥ", "ጦ"),
        listOf("ጨ", "ጩ", "ጪ", "ጫ", "ጬ", "ጭ", "ጮ"),
        listOf("ጰ", "ጱ", "ጲ", "ጳ", "ጴ", "ጵ", "ጶ"),
        listOf("ጸ", "ጹ", "ጺ", "ጻ", "ጼ", "ጽ", "ጾ"),
        listOf("ፀ", "ፁ", "ፂ", "ፃ", "ፄ", "ፅ", "ፆ"),
        listOf("ፈ", "ፉ", "ፊ", "ፋ", "ፌ", "ፍ", "ፎ"),
        listOf("ፐ", "ፑ", "ፒ", "ፓ", "ፔ", "ፕ", "ፖ")
    )

    private val amharicRowIndices = listOf(
        listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10),
        listOf(11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21),
        listOf(22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32)
    )

    private val englishRows = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
        listOf("z", "x", "c", "v", "b", "n", "m")
    )

    private val symbolRows = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
        listOf("@", "#", "ብር", "፡", "።", "፣", "፤", "(", ")"),
        listOf("-", "_", "\"", "'", "!", "?", "/")
    )

    override fun onCreateInputView(): View {
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#111318"))
            setPadding(dp(4), dp(6), dp(4), dp(8))
        }

        // Top 7-Order Vowel Bar (FynGeez / Gboard suggestion strip)
        val scrollStrip = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42)
            )
        }
        vowelStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        scrollStrip.addView(vowelStrip)
        rootLayout.addView(scrollStrip)

        keyboardRowsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        rootLayout.addView(keyboardRowsContainer)

        renderKeyboard()
        return rootLayout
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        renderKeyboard()
    }

    private fun renderKeyboard() {
        vowelStrip.removeAllViews()
        keyboardRowsContainer.removeAllViews()

        if (isAmharic && !isSymbols) {
            val forms = amharicFamilies[activeBaseIndex]
            forms.forEachIndexed { idx, char ->
                val isSelected = idx == activeVowelOrder
                val chip = createKeyButton(
                    label = char,
                    bgColor = if (isSelected) "#FACC15" else "#1F242D",
                    textColor = if (isSelected) "#111318" else "#F8FAFC",
                    weight = 1f,
                    heightDp = 36
                )
                chip.setOnClickListener {
                    haptic(it)
                    activeVowelOrder = idx
                    replaceLastCharWith(char)
                    renderKeyboard()
                }
                vowelStrip.addView(chip)
            }

            // 3 Rows of 11 Amharic Base Letters (33 total)
            amharicRowIndices.forEachIndexed { rowIdx, indices ->
                val rowLayout = createRowLayout()
                indices.forEach { familyIdx ->
                    val displayChar = amharicFamilies[familyIdx][activeVowelOrder]
                    val keyBtn = createKeyButton(
                        label = displayChar,
                        bgColor = if (familyIdx == activeBaseIndex) "#2B313E" else "#1E222B",
                        textColor = "#F8FAFC",
                        weight = 1f
                    )
                    keyBtn.setOnClickListener {
                        haptic(it)
                        activeBaseIndex = familyIdx
                        commitText(displayChar)
                        renderKeyboard()
                    }
                    rowLayout.addView(keyBtn)
                }
                if (rowIdx == 2) {
                    val delBtn = createBackspaceButton(weight = 1.4f)
                    rowLayout.addView(delBtn)
                }
                keyboardRowsContainer.addView(rowLayout)
            }
        } else {
            // Quick punctuation / numbers strip for English & Symbols
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").forEach { num ->
                val chip = createKeyButton(num, "#1F242D", "#CBD5E1", 1f, 34)
                chip.setOnClickListener {
                    haptic(it)
                    commitText(num)
                }
                vowelStrip.addView(chip)
            }

            val rows = if (isSymbols) symbolRows else englishRows
            rows.forEachIndexed { rowIdx, keys ->
                val rowLayout = createRowLayout()
                if (rowIdx == 2) {
                    val shiftBtn = createKeyButton(
                        label = if (isSymbols) "ABC" else if (isShift) "⬆" else "⇧",
                        bgColor = if (isShift && !isSymbols) "#FACC15" else "#2A303C",
                        textColor = if (isShift && !isSymbols) "#111318" else "#F8FAFC",
                        weight = 1.4f
                    )
                    shiftBtn.setOnClickListener {
                        haptic(it)
                        if (isSymbols) isSymbols = false else isShift = !isShift
                        renderKeyboard()
                    }
                    rowLayout.addView(shiftBtn)
                }

                keys.forEach { rawKey ->
                    val label = if (!isSymbols && isShift) rawKey.uppercase() else rawKey
                    val keyBtn = createKeyButton(label, "#1E222B", "#F8FAFC", 1f)
                    keyBtn.setOnClickListener {
                        haptic(it)
                        commitText(label)
                        if (isShift && !isSymbols) {
                            isShift = false
                            renderKeyboard()
                        }
                    }
                    rowLayout.addView(keyBtn)
                }

                if (rowIdx == 2) {
                    rowLayout.addView(createBackspaceButton(weight = 1.4f))
                }
                keyboardRowsContainer.addView(rowLayout)
            }
        }

        // Bottom Gboard Control Row (?123 | 🌐 | Order/Space | ።/. | Enter)
        val bottomRow = createRowLayout()

        val symBtn = createKeyButton(
            label = if (isSymbols) "ABC" else "?123",
            bgColor = "#2A303C",
            textColor = "#E2E8F0",
            weight = 1.3f
        )
        symBtn.setOnClickListener {
            haptic(it)
            isSymbols = !isSymbols
            renderKeyboard()
        }
        bottomRow.addView(symBtn)

        val langBtn = createKeyButton(
            label = if (isAmharic) "EN" else "አማ",
            bgColor = "#2A303C",
            textColor = "#FACC15",
            weight = 1.2f
        )
        langBtn.setOnClickListener {
            haptic(it)
            isAmharic = !isAmharic
            isSymbols = false
            renderKeyboard()
        }
        bottomRow.addView(langBtn)

        if (isAmharic && !isSymbols) {
            val orderToggle = createKeyButton(
                label = if (activeVowelOrder == 0) "ግዕዝ" else "ሳድስ",
                bgColor = "#2A303C",
                textColor = "#FACC15",
                weight = 1.2f
            )
            orderToggle.setOnClickListener {
                haptic(it)
                activeVowelOrder = if (activeVowelOrder == 0) 5 else 0
                renderKeyboard()
            }
            bottomRow.addView(orderToggle)
        }

        val spaceBtn = createKeyButton(
            label = if (isAmharic) "FidelByte • አማርኛ" else "FidelByte • English",
            bgColor = "#1E222B",
            textColor = "#94A3B8",
            weight = 3.8f
        )
        spaceBtn.setOnClickListener {
            haptic(it)
            commitText(" ")
        }
        bottomRow.addView(spaceBtn)

        val periodChar = if (isAmharic) "።" else "."
        val periodBtn = createKeyButton(periodChar, "#2A303C", "#F8FAFC", 1.1f)
        periodBtn.setOnClickListener {
            haptic(it)
            commitText(periodChar)
        }
        bottomRow.addView(periodBtn)

        val enterBtn = createKeyButton("↵", "#FACC15", "#111318", 1.5f)
        enterBtn.setOnClickListener {
            haptic(it)
            sendDefaultEditorAction(true)
        }
        bottomRow.addView(enterBtn)

        keyboardRowsContainer.addView(bottomRow)
    }

    private fun createRowLayout(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4)
            }
        }
    }

    private fun createKeyButton(
        label: String,
        bgColor: String,
        textColor: String,
        weight: Float,
        heightDp: Int = 46
    ): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.parseColor(textColor))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (label.length > 2) 13f else 18f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, 0)
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgColor))
                cornerRadius = dp(7).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(heightDp), weight).apply {
                leftMargin = dp(2)
                rightMargin = dp(2)
            }
        }
    }

    private fun createBackspaceButton(weight: Float): Button {
        val btn = createKeyButton("⌫", "#2A303C", "#F8FAFC", weight)
        btn.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    haptic(v)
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
                    true
                }
                else -> false
            }
        }
        return btn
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

    private fun haptic(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}
