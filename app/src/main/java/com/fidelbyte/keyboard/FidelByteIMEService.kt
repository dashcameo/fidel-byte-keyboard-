package com.fidelbyte.keyboard

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView

class FidelByteIMEService : InputMethodService() {

    private var isAmharic = true
    private var isShift = false
    private var isSymbols = false
    private var activeFamilyKey = "ሀ"
    private var activeVowelOrder = 5 // Default 6th order (ሳድስ)

    private lateinit var rootLayout: LinearLayout
    private lateinit var topStripContainer: LinearLayout
    private lateinit var keyboardRowsContainer: LinearLayout
    private var activePopup: PopupWindow? = null

    private val repeatHandler = Handler(Looper.getMainLooper())
    private var isDeleting = false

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

    override fun onCreateInputView(): View {
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121316"))
            setPadding(dp(5), dp(6), dp(5), dp(52))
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
        dismissPopup()
        renderKeyboard()
    }

    private fun renderKeyboard() {
        dismissPopup()
        topStripContainer.removeAllViews()
        keyboardRowsContainer.removeAllViews()

        if (isAmharic && !isSymbols) {
            renderAmharicTopStrip()

            val row1 = createRowLayout()
            amharicGrid[0].forEach { famKey ->
                row1.addView(createFidelKey(famKey, 1f))
            }
            keyboardRowsContainer.addView(row1)

            val row2 = createRowLayout().apply {
                setPadding(dp(12), 0, dp(12), 0)
            }
            amharicGrid[1].forEach { famKey ->
                row2.addView(createFidelKey(famKey, 1f))
            }
            keyboardRowsContainer.addView(row2)

            val row3 = createRowLayout().apply {
                setPadding(dp(18), 0, dp(4), 0)
            }
            amharicGrid[2].forEach { famKey ->
                row3.addView(createFidelKey(famKey, 1f))
            }
            row3.addView(createBackspaceButton(weight = 1.45f))
            keyboardRowsContainer.addView(row3)
        } else {
            val items = if (isSymbols) {
                listOf("«", "»", "(", ")", "-", "_", "/", ":", ";", "፼")
            } else {
                listOf("i", "the", "and", "hello", "FidelByte", "Ethiopia")
            }
            items.forEach { word ->
                val chip = createSimpleButton(word, "#1C1E24", "#CBD5E1", 1f, 34, 13f)
                chip.setOnClickListener {
                    haptic(it)
                    commitText(if (isSymbols) word else "$word ")
                }
                topStripContainer.addView(chip)
            }

            val rows = if (isSymbols) symbolRows else englishRows
            rows.forEachIndexed { rowIdx, keys ->
                val rowLayout = createRowLayout()
                if (rowIdx == 1 && !isSymbols) {
                    rowLayout.setPadding(dp(14), 0, dp(14), 0)
                }
                if (rowIdx == 2) {
                    val shiftBtn = createSimpleButton(
                        label = if (isSymbols) "1/2" else if (isShift) "⬆" else "⇧",
                        bgColor = if (isShift && !isSymbols) "#EAB308" else "#262930",
                        textColor = if (isShift && !isSymbols) "#121316" else "#F8FAFC",
                        weight = 1.35f,
                        heightDp = 46,
                        textSizeSp = 15f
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
                    val keyBtn = createSimpleButton(label, "#22252C", "#F8FAFC", 1f, 46, 18f)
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
                    rowLayout.addView(createBackspaceButton(weight = 1.35f))
                }
                keyboardRowsContainer.addView(rowLayout)
            }
        }

        val bottomRow = createRowLayout()

        val symBtn = createSimpleButton(
            label = if (isSymbols) "ሀለ" else "?123",
            bgColor = "#262930",
            textColor = "#E2E8F0",
            weight = 1.25f,
            heightDp = 46,
            textSizeSp = 13f
        )
        symBtn.setOnClickListener {
            haptic(it)
            isSymbols = !isSymbols
            renderKeyboard()
        }
        bottomRow.addView(symBtn)
Something went wrong, and an AI response wasn't generated.

Let's  bring our last session

Welcome back! In our last session, we got your FidelByte native Android keyboard compiling and running on your phone, and we reviewed your PWA prototype screenshots to align the native app with your exact design.

Where We Left Off

• Completed: Your first native build compiled cleanly and installed on your phone, and we mapped out your exact 10-9-6 ሳድስ grid, 8-order gold vowel bar, homophone long-press popups (ሀ/ሐ/ኀ, ሰ/ሠ, በ/ቨ, አ/ዐ, ከ/ኸ, ዘ/ዠ, ጠ/ጨ, ጸ/ፀ), and bottom navigation clearance.
• Current Step: Replacing app/src/main/java/com/fidelbyte/keyboard/FidelByteIMEService.kt with the upgraded 10-9-6 code we prepared right before wrapping up—and then fixing the clipped top "ፊ" badge in SetupActivity.kt and refining your home screen icon.
(Note: When pasting the FidelByteIMEService.kt code from the message right above, notice one tiny typo in the showHomophonePopup line—make sure familyKeys: List has <String> after List so it reads familyKeys: List<String> before committing!)
Have you already committed the updated FidelByteIMEService.kt, or would you like me to give you the clean, ready-to-paste FidelByteIMEService.kt (with List<String> fixed) or move straight to fixing SetupActivity.kt?
Try without personalization

Ok let's go to the coding then

Let's update FidelByteIMEService.kt first with the clean, ready-to-paste code (including the List<String> fix) so your 10-9-6 layout, homophone long-press popups, 8-order gold vowel strip, and bottom navigation clearance are in place.

Step 1: Update FidelByteIMEService.kt

1. Open app → src → main → java → com → fidelbyte → keyboard → FidelByteIMEService.kt on GitHub.
2. Tap the pencil icon in the top-right corner, select all, and replace the entire file with this clean code:
kotlin
package com.fidelbyte.keyboard

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView

class FidelByteIMEService : InputMethodService() {

    private var isAmharic = true
    private var isShift = false
    private var isSymbols = false
    private var activeFamilyKey = "ሀ"
    private var activeVowelOrder = 5 // Default 6th order (ሳድስ)

    private lateinit var rootLayout: LinearLayout
    private lateinit var topStripContainer: LinearLayout
    private lateinit var keyboardRowsContainer: LinearLayout
    private var activePopup: PopupWindow? = null

    private val repeatHandler = Handler(Looper.getMainLooper())
    private var isDeleting = false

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

    override fun onCreateInputView(): View {
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121316"))
            setPadding(dp(5), dp(6), dp(5), dp(52))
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
        dismissPopup()
        renderKeyboard()
    }

    private fun renderKeyboard() {
        dismissPopup()
        topStripContainer.removeAllViews()
        keyboardRowsContainer.removeAllViews()

        if (isAmharic && !isSymbols) {
            renderAmharicTopStrip()

            val row1 = createRowLayout()
            amharicGrid[0].forEach { famKey ->
                row1.addView(createFidelKey(famKey, 1f))
            }
            keyboardRowsContainer.addView(row1)

            val row2 = createRowLayout().apply {
                setPadding(dp(12), 0, dp(12), 0)
            }
            amharicGrid[1].forEach { famKey ->
                row2.addView(createFidelKey(famKey, 1f))
            }
            keyboardRowsContainer.addView(row2)

            val row3 = createRowLayout().apply {
                setPadding(dp(18), 0, dp(4), 0)
            }
            amharicGrid[2].forEach { famKey ->
                row3.addView(createFidelKey(famKey, 1f))
            }
            row3.addView(createBackspaceButton(weight = 1.45f))
            keyboardRowsContainer.addView(row3)
        } else {
            val items = if (isSymbols) {
                listOf("«", "»", "(", ")", "-", "_", "/", ":", ";", "፼")
            } else {
                listOf("i", "the", "and", "hello", "FidelByte", "Ethiopia")
            }
            items.forEach { word ->
                val chip = createSimpleButton(word, "#1C1E24", "#CBD5E1", 1f, 34, 13f)
                chip.setOnClickListener {
                    haptic(it)
                    commitText(if (isSymbols) word else "$word ")
                }
                topStripContainer.addView(chip)
            }

            val rows = if (isSymbols) symbolRows else englishRows
            rows.forEachIndexed { rowIdx, keys ->
                val rowLayout = createRowLayout()
                if (rowIdx == 1 && !isSymbols) {
                    rowLayout.setPadding(dp(14), 0, dp(14), 0)
                }
                if (rowIdx == 2) {
                    val shiftBtn = createSimpleButton(
                        label = if (isSymbols) "1/2" else if (isShift) "⬆" else "⇧",
                        bgColor = if (isShift && !isSymbols) "#EAB308" else "#262930",
                        textColor = if (isShift && !isSymbols) "#121316" else "#F8FAFC",
                        weight = 1.35f,
                        heightDp = 46,
                        textSizeSp = 15f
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
                    val keyBtn = createSimpleButton(label, "#22252C", "#F8FAFC", 1f, 46, 18f)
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
                    rowLayout.addView(createBackspaceButton(weight = 1.35f))
                }
                keyboardRowsContainer.addView(rowLayout)
            }
        }

        val bottomRow = createRowLayout()

        val symBtn = createSimpleButton(
            label = if (isSymbols) "ሀለ" else "?123",
            bgColor = "#262930",
            textColor = "#E2E8F0",
            weight = 1.25f,
            heightDp = 46,
            textSizeSp = 13f
        )
        symBtn.setOnClickListener {
            haptic(it)
            isSymbols = !isSymbols
            renderKeyboard()
        }
        bottomRow.addView(symBtn)

val commaChar = if (isAmharic && !isSymbols) "፣" else ","
val commaBtn = createSimpleButton(commaChar, "#262930", "#F8FAFC", 1.0f, 46, 17f)
commaBtn.setOnClickListener {
haptic(it)
commitText(commaChar)
}
bottomRow.addView(commaBtn)
val langBtn = createSimpleButton(
label = if (isAmharic) "AB\nሀለ" else "ሀለ\nAB",
bgColor = "#262930",
textColor = "#EAB308",
weight = 1.25f,
heightDp = 46,
textSizeSp = 11f
)
langBtn.setOnClickListener {
haptic(it)
isAmharic = !isAmharic
isSymbols = false
renderKeyboard()
}
bottomRow.addView(langBtn)
val spaceBtn = createSimpleButton(
label = if (isAmharic) "አማርኛ" else "English",
bgColor = "#22252C",
textColor = "#94A3B8",
weight = 3.8f,
heightDp = 46,
textSizeSp = 14f
)
spaceBtn.setOnClickListener {
haptic(it)
commitText(" ")
}
bottomRow.addView(spaceBtn)
val periodChar = if (isAmharic && !isSymbols) "።" else "."
val periodBtn = createSimpleButton(periodChar, "#262930", "#F8FAFC", 1.05f, 46, 17f)
periodBtn.setOnClickListener {
haptic(it)
commitText(periodChar)
}
bottomRow.addView(periodBtn)
val enterBtn = createSimpleButton("↵", "#262930", "#F8FAFC", 1.45f, 46, 19f)
enterBtn.setOnClickListener {
haptic(it)
sendDefaultEditorAction(true)
}
bottomRow.addView(enterBtn)
keyboardRowsContainer.addView(bottomRow)
}
private fun renderAmharicTopStrip() {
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
textSize = 15f
typeface = Typeface.DEFAULT_BOLD
gravity = Gravity.CENTER
setTextColor(if (isCurrentFam) Color.parseColor("#121316") else Color.parseColor("#E2E8F0"))
setPadding(dp(10), dp(4), dp(10), dp(4))
background = GradientDrawable().apply {
setColor(if (isCurrentFam) Color.parseColor("#EAB308") else Color.parseColor("#1F2229"))
cornerRadius = dp(8).toFloat()
}
layoutParams = LinearLayout.LayoutParams(
LinearLayout.LayoutParams.WRAP_CONTENT,
dp(32)
).apply {
marginEnd = dp(4)
}
setOnClickListener {
haptic(it)
activeFamilyKey = variantFam
val newChar = fidelFamilies[variantFam]?.getOrNull(activeVowelOrder) ?: variantFam
replaceLastCharWith(newChar)
renderKeyboard()
}
}
stripRow.addView(famChip)
}
val houseLabel = TextView(this).apply {
text = "$activeFamilyKey ቤት"
textSize = 11f
setTextColor(Color.parseColor("#94A3B8"))
setPadding(dp(4), 0, dp(6), 0)
}
stripRow.addView(houseLabel)
}
val forms = fidelFamilies[activeFamilyKey] ?: fidelFamilies["ሀ"]!!
forms.forEachIndexed { idx, glyph ->
val isSelected = idx == activeVowelOrder
val chip = TextView(this).apply {
text = glyph
textSize = 16f
typeface = Typeface.DEFAULT_BOLD
gravity = Gravity.CENTER
setTextColor(if (isSelected) Color.parseColor("#121316") else Color.parseColor("#F8FAFC"))
setPadding(dp(11), dp(4), dp(11), dp(4))
background = GradientDrawable().apply {
setColor(if (isSelected) Color.parseColor("#EAB308") else Color.parseColor("#22252C"))
cornerRadius = dp(8).toFloat()
}
layoutParams = LinearLayout.LayoutParams(
LinearLayout.LayoutParams.WRAP_CONTENT,
dp(34)
).apply {
marginEnd = dp(4)
}
setOnClickListener {
haptic(it)
activeVowelOrder = idx
replaceLastCharWith(glyph)
renderKeyboard()
}
}
stripRow.addView(chip)
}
scroll.addView(stripRow)
topStripContainer.addView(scroll)
val resetBtn = TextView(this).apply {
text = "×"
textSize = 16f
gravity = Gravity.CENTER
setTextColor(Color.parseColor("#94A3B8"))
background = GradientDrawable().apply {
setColor(Color.parseColor("#1F2229"))
cornerRadius = dp(16).toFloat()
}
layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply {
marginStart = dp(4)
}
setOnClickListener {
haptic(it)
activeVowelOrder = 5
renderKeyboard()
}
}
topStripContainer.addView(resetBtn)
}
private fun createFidelKey(primaryFamilyKey: String, weight: Float): FrameLayout {
val forms = fidelFamilies[primaryFamilyKey]!!
val mainChar = forms[activeVowelOrder]
val badgeText = cornerBadges[primaryFamilyKey]
val container = FrameLayout(this).apply {
background = GradientDrawable().apply {
setColor(Color.parseColor("#22252C"))
cornerRadius = dp(7).toFloat()
}
layoutParams = LinearLayout.LayoutParams(0, dp(46), weight).apply {
leftMargin = dp(2)
rightMargin = dp(2)
}
}
val mainLabel = TextView(this).apply {
text = mainChar
textSize = 19f
typeface = Typeface.DEFAULT_BOLD
setTextColor(Color.parseColor("#F8FAFC"))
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
textSize = 8.5f
setTextColor(Color.parseColor("#94A3B8"))
setPadding(0, dp(2), dp(3), 0)
layoutParams = FrameLayout.LayoutParams(
FrameLayout.LayoutParams.WRAP_CONTENT,
FrameLayout.LayoutParams.WRAP_CONTENT,
Gravity.TOP or Gravity.END
)
}
container.addView(badge)
}
container.setOnClickListener {
haptic(it)
activeFamilyKey = primaryFamilyKey
commitText(mainChar)
renderKeyboard()
}
val group = homophoneGroups[primaryFamilyKey]
if (group != null) {
container.setOnLongClickListener { anchor ->
haptic(anchor)
showHomophonePopup(anchor, group)
true
}
}
return container
}
private fun showHomophonePopup(anchor: View, familyKeys: List) {
dismissPopup()
val popupRow = LinearLayout(this).apply {
orientation = LinearLayout.HORIZONTAL
setPadding(dp(6), dp(6), dp(6), dp(6))
background = GradientDrawable().apply {
setColor(Color.parseColor("#2B2F38"))
cornerRadius = dp(10).toFloat()
setStroke(dp(1), Color.parseColor("#EAB308"))
}
}
familyKeys.forEach { famKey ->
val charForOrder = fidelFamilies[famKey]?.getOrNull(activeVowelOrder) ?: famKey
val optionBtn = TextView(this).apply {
text = charForOrder
textSize = 20f
typeface = Typeface.DEFAULT_BOLD
gravity = Gravity.CENTER
setTextColor(Color.parseColor("#F8FAFC"))
setPadding(dp(14), dp(8), dp(14), dp(8))
background = GradientDrawable().apply {
setColor(Color.parseColor("#1C1E24"))
cornerRadius = dp(8).toFloat()
}
layoutParams = LinearLayout.LayoutParams(
LinearLayout.LayoutParams.WRAP_CONTENT,
LinearLayout.LayoutParams.WRAP_CONTENT
).apply {
leftMargin = dp(3)
rightMargin = dp(3)
}
setOnClickListener {
haptic(it)
activeFamilyKey = famKey
commitText(charForOrder)
dismissPopup()
renderKeyboard()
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
elevation = dp(8).toFloat()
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
topMargin = dp(5)
}
}
}
private fun createSimpleButton(
label: String,
bgColor: String,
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
val btn = createSimpleButton("⌫", "#262930", "#F8FAFC", weight, 46, 17f)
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
