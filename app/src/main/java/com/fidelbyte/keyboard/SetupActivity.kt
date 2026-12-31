package com.fidelbyte.keyboard

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowInsets
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

/**
 * FidelByte dashboard: Home / Test / Themes / Settings + Premium screen.
 * Plain Android views only (no extra libraries). Navy + gold, crimson hero to match the icon.
 * Controls the keyboard through the same "fb" SharedPreferences the keyboard service reads.
 */
class SetupActivity : Activity() {

    // ---- palette ----
    private val NAVY9 = FbColors.Navy900.toInt()
    private var N8 = 0xFF0A4468.toInt()     // card fill (deep teal)
    private var N7 = 0xFF14618F.toInt()     // raised fill / hairlines
    private var BG0 = 0xFF0C5482.toInt()    // same teal as the intro screen (edge)
    private var BG1 = 0xFF2399BE.toInt()    // same teal as the intro screen (glow)
    private var GOLD = FbColors.Gold500.toInt()
    private val GOLD6 = FbColors.Gold600.toInt()
    private var TXT = FbColors.TextPrimary.toInt()
    private var TXT2 = 0xFFBFDDEB.toInt()
    private val CRIMSON = 0xFFF04856.toInt()
    private val MAROON = 0xFF5A0A22.toInt()

    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var fb: SharedPreferences   // keyboard settings (same file the keyboard reads)
    private lateinit var app: SharedPreferences  // dashboard-only settings
    private lateinit var content: FrameLayout
    private lateinit var nav: LinearLayout
    private var scroll: ScrollView? = null

    private var tab = 0            // 0 Home, 1 Test, 2 Themes, 3 Fonts, 4 Settings
    private var paywall = false
    private var plan = Premium.YEARLY
    private var testText = ""
    private var folderPage = ""    // "", "how", "input" or "about" inside Settings

    // Plus Jakarta Sans for all dashboard text; Ge'ez characters fall back to the system Ethiopic font
    private fun face(style: String): Typeface? =
        runCatching { Typeface.createFromAsset(assets, "PlusJakartaSans-$style.ttf") }.getOrNull()
    private val uiFace: Typeface? by lazy { face("Medium") }
    private val uiMedium: Typeface? by lazy { face("SemiBold") }
    private val uiItalic: Typeface? by lazy { face("MediumItalic") }

    // ------------------------------------------------------------------ lifecycle

    @Suppress("DEPRECATION")
    private var dark = false

    /** Light mode is the original teal design; dark mode replaces it with near-black. */
    private fun applyPalette() {
        dark = app.getString("ui", "light") == "dark"
        if (!dark) return
        N8 = 0xFF171B21.toInt()
        N7 = 0xFF2C333D.toInt()
        BG0 = 0xFF0A0C0F.toInt()
        BG1 = 0xFF151A21.toInt()
        TXT2 = 0xFFA3AEBB.toInt()
    }

    /** Gold header icons drawn on a 24 x 24 grid: 0 sun, 1 moon, 2 crown. */
    private fun headIcon(kind: Int): View = object : View(this) {
        private val pt = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(c: android.graphics.Canvas) {
            val z = minOf(width, height) * 0.62f / 24f
            c.translate(width / 2f - 12 * z, height / 2f - 12 * z)
            c.scale(z, z)
            pt.color = GOLD
            pt.style = android.graphics.Paint.Style.FILL
            pt.strokeWidth = 2.2f
            pt.strokeCap = android.graphics.Paint.Cap.ROUND
            val path = android.graphics.Path()
            when (kind) {
                0 -> {
                    c.drawCircle(12f, 12f, 5f, pt)
                    for (i in 0 until 8) {
                        c.drawLine(12f, 1.5f, 12f, 4f, pt)
                        c.rotate(45f, 12f, 12f)
                    }
                }
                1 -> {
                    path.moveTo(14f, 2f)
                    path.cubicTo(7f, 2f, 2f, 6.5f, 2f, 12.5f)
                    path.cubicTo(2f, 18f, 6.5f, 22f, 12f, 22f)
                    path.cubicTo(17f, 22f, 21f, 19f, 22f, 15f)
                    path.cubicTo(14f, 18f, 8f, 9f, 14f, 2f)
                    c.drawPath(path, pt)
                    c.drawCircle(19f, 6f, 1.5f, pt)
                }
                else -> {
                    path.moveTo(3f, 17f); path.lineTo(2f, 7f); path.lineTo(7.5f, 11.5f)
                    path.lineTo(12f, 4f); path.lineTo(16.5f, 11.5f); path.lineTo(22f, 7f)
                    path.lineTo(21f, 17f); path.close()
                    c.drawPath(path, pt)
                    c.drawRoundRect(3f, 19f, 21f, 22f, 1.5f, 1.5f, pt)
                    listOf(2f to 6f, 12f to 3f, 22f to 6f).forEach { (x, y) -> c.drawCircle(x, y, 1.8f, pt) }
                }
            }
        }
    }.apply {
        background = rr((GOLD and 0x00FFFFFF) or (38 shl 24), 14, 1, GOLD)
    }

    private fun themeToggle(): View {
        val t = headIcon(if (dark) 0 else 1)
        t.contentDescription = if (dark) "Light mode" else "Dark mode"
        t.setOnClickListener {
            app.edit().putString("ui", if (dark) "light" else "dark").apply()
            intent.putExtra("tab", tab)
            recreate()
        }
        return t
    }

    private fun howToText(): String = Tx.pick(
        """"SET UP
1. On Home, enable the keyboard, then select it.

TYPING ENGLISH
2. Tap the letters to type.
3. Tap a suggested word above the keyboard to finish it.

MORE
4. Use the space bar to change language. EN/ቃል switches to English only.
5. The palette changes themes.
6. Tap Shift once for one capital, twice quickly for caps lock.
7. AI fixes spelling, spacing and punctuation on your phone.""",
        """ማዋቀር
1. በመነሻ ገጽ ኪቦርዱን ያንቁ፣ ከዚያ ይምረጡ።

አማርኛ መጻፍ
2. ፊደል ሲነኩ ሰባቱ ቅርጾቹ ከኪቦርዱ በላይ ይታያሉ። የሚፈልጉትን ይንኩ።
3. በአንድ ቁልፍ የተጣመሩ ፊደላት (ሀ ሐ ኀ፣ ሰ ሠ፣ በ ቨ፣ አ ዐ፣ ከ ኸ፣ ዘ ዠ፣ ጠ ጨ፣ ጸ ፀ) በረድፉ መጀመሪያ ላይ ናቸው።

ሌሎች
4. ቋንቋ ለመቀየር የክፍተት ቁልፉን ይጠቀሙ። EN/ቃል ወደ እንግሊዝኛ ብቻ ይቀይራል።
5. የቁጥር ቁልፍን ይዘው በመቆየት የግዕዝ ቁጥር ይጻፉ።
6. ፎ ፊደል ዓይነት፣ የቀለም ምልክት ገጽታ ይቀይራል።
7. AI ጽሑፍ በስልክዎ ላይ ያርማል።""",
        """ምድላው
1. ኣብ መበገሲ ኪቦርድ ኣንቅሑ፣ ካብኡ ምረጽዎ።

ትግርኛ ምጽሓፍ
2. ፊደል ክትጥውቑ ሸውዓተ ቅርጽታቱ ኣብ ልዕሊ ኪቦርድ ይረኣዩ። እትደልይዎ ጠውቑ።
3. ኣብ ሓደ መፍትሕ ዝተጠርነፉ ፊደላት (ሀ ሐ ኀ፣ ሰ ሠ፣ በ ቨ፣ አ ዐ፣ ዘ ዠ፣ ጠ ጨ፣ ጸ ፀ) ንምርካብ ነቲ መፍትሕ ሒዝኩም ጽንሑ።
4. ናይ ትግርኛ ተወሰኽቲ ፊደላት ቐ ከምኡውን ኸ ምስ ቅርጽታቶም ናይ ባዕሎም መፍትሕ ኣለዎም። ቘ ንምርካብ ቐ፣ ዀ ንምርካብ ኸ ሒዝኩም ጽንሑ።

ካልእ
5. ቋንቋ ንምቕያር ናይ ክፍተት መፍትሕ ተጠቐሙ። EN/ቃል ናብ እንግሊዝኛ ጥራይ ይቕይር።
6. ቁጽሪ ግእዝ ንምጽሓፍ መፍትሕ ቁጽሪ ሒዝኩም ጽንሑ።
7. ፎ ፊደል ይቕይር፣ ሕብሪ ድማ መልክዕ ይቕይር።
8. Shift ሓደ ግዜ ንሓደ ዓቢ ፊደል፣ ክልተ ግዜ ንcaps lock።
9. AI ኣጸሓሕፋ፣ ክፍተትን ስርዓተ ነጥብን ኣብ ስልክኹም የአርም።""",
        """QOPHEESSUU
1. Jalqaba irratti kiiboordii dandeessisi, sana booda fili.

AFAAN OROMOO BARREESSUU
2. Qubee barbaaddu kallattiin tuqi.
3. Jecha yaadame kiiboordii gubbaatti mul'atu tuquun filadhu.

DABALATA
4. Afaan jijjiiruuf furtuu iddoo duwwaa fayyadami. EN/ቃል gara Ingiliffaatti qofa jijjiira.
5. Halluun bifa jijjiira.
6. Qubee guddaa tokkoof Shift si'a tokko, caps lock'f si'a lama tuqi.
7. AI qubeessuu, iddoo fi sirna tuqaalee bilbila kee irratti sirreessa.""")

    private fun aboutText(): String = Tx.pick(
        "Just as 8 bits form a byte, the building block of digital data, 8 syllabic glyphs in a row create one Ge'ez family formation, turning every consonant into rich, expressive language. FidelByte was born where these two worlds meet. FidelByte pairs smart design with open-source language resources to deliver instant offline word predictions, smart next-word suggestions and spell checking across Amharic, Tigrinya, Afaan Oromoo and English, all at your fingertips.",
        "ልክ 8 ቢቶች አንድ ባይት እንደሚመሠርቱ፣ በአንድ ረድፍ ያሉ 8 የፊደል ቅርጾች አንድ የግዕዝ ፊደል ቤተሰብ ይፈጥራሉ፤ እያንዳንዱን ተነባቢ ወደ ባለጸጋና ገላጭ ቋንቋ ይለውጣሉ። ፊደልባይት እነዚህ ሁለት ዓለማት ከተገናኙበት ተወለደ። ፊደልባይት ከኢንተርኔት ውጭ የቃላት ጥቆማ፣ የቀጣይ ቃል ሐሳብና የፊደል ማረሚያ በአማርኛ፣ በትግርኛ፣ በአፋን ኦሮሞና በእንግሊዝኛ ያቀርባል።",
        "ከምቲ 8 ቢት ሓደ ባይት ዝሰርሑ፣ ኣብ ሓደ መስርዕ ዘለዉ 8 ቅርጽታት ፊደል ሓደ ስድራ ፊደል ግእዝ ይፈጥሩ፤ ንነፍሲ ወከፍ ተነባቢ ናብ ሃብታምን ገላጺን ቋንቋ ይቕይሩ። FidelByte እዞም ክልተ ዓለማት ኣብ ዝራኸብሉ ተወሊዱ። FidelByte ብዘይ ኢንተርኔት ግምት ቃላት፣ ዝቕጽል ቃልን ምእራም ኣጸሓሕፋን ብኣምሓርኛ፣ ትግርኛ፣ ኦሮምኛን እንግሊዝኛን የቕርብ።",
        "Akkuma bitiin 8 baayitii tokko ijaaru, bocni qubee 8 toora tokko irra jiran maatii qubee Gi'iizii tokko uumu; dubbifamaa hunda gara afaan badhaadhaa fi ibsaa ta'etti jijjiiru. FidelByte bakka addunyaan lamaan kun wal arganitti dhalate. FidelByte interneetii malee tilmaama jechootaa, yaada jecha itti aanuu fi sirreeffama qubee Amaariffa, Tigriffa, Afaan Oromoo fi Ingiliffaan dhiheessa.")

    private var flipIn = false

    /** Flips the language label edge-on, switches to the next language, then flips it back. */
    private fun flipLang(label: View) {
        label.cameraDistance = 8000 * resources.displayMetrics.density
        label.animate().rotationX(90f).setDuration(120).withEndAction {
            flipIn = true
            setLang(Tx.CODES[(Tx.CODES.indexOf(Tx.lang) + 1) % Tx.CODES.size])
        }.start()
    }

    private fun finishFlip(label: View) {
        if (!flipIn) return
        flipIn = false
        label.cameraDistance = 8000 * resources.displayMetrics.density
        label.rotationX = -90f
        label.animate().rotationX(0f).setDuration(120).start()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try { requestWindowFeature(Window.FEATURE_NO_TITLE) } catch (e: Exception) { }
        try { actionBar?.hide() } catch (e: Exception) { }

        // announcements about updates and new services, sent from the Firebase console
        runCatching { com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("updates") }
        if (android.os.Build.VERSION.SDK_INT >= 33 && savedInstanceState == null &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 7)

        fb = getSharedPreferences("fb", MODE_PRIVATE)
        app = getSharedPreferences("app", MODE_PRIVATE)
        applyPalette()
        tab = intent.getIntExtra("tab", tab)
        val saved = app.getString("lang", null)
        Tx.lang = (saved ?: Locale.getDefault().language).takeIf { it in Tx.CODES } ?: "en"

        try {
            window.statusBarColor = BG0
            window.navigationBarColor = BG0
        } catch (e: Exception) { }

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        val bgd = GradientDrawable()
        bgd.gradientType = GradientDrawable.RADIAL_GRADIENT
        bgd.setColors(intArrayOf(BG1, BG0))
        bgd.setGradientCenter(0.5f, 0.35f)
        bgd.gradientRadius = resources.displayMetrics.heightPixels * 0.65f
        root.background = bgd

        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(MATCH, 0, 1f))

        nav = LinearLayout(this)
        nav.orientation = LinearLayout.HORIZONTAL
        nav.setBackgroundColor(BG0)
        root.addView(nav, LinearLayout.LayoutParams(MATCH, WRAP))

        root.setOnApplyWindowInsetsListener { v, ins ->
            if (Build.VERSION.SDK_INT >= 30) {
                val i = ins.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                v.setPadding(i.left, i.top, i.right, i.bottom)
            } else {
                v.setPadding(ins.systemWindowInsetLeft, ins.systemWindowInsetTop, ins.systemWindowInsetRight, ins.systemWindowInsetBottom)
            }
            ins
        }
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        render(true)
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        when {
            paywall -> { paywall = false; render(false) }
            tab == 4 && folderPage.isNotEmpty() -> { folderPage = ""; render(false) }
            tab != 0 -> { tab = 0; render(false) }
            else -> super.onBackPressed()
        }
    }

    // ------------------------------------------------------------------ small helpers

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()
    private fun tr(k: String): String = Tx.t(k)
    private fun now(): Long = System.currentTimeMillis()

    private fun rr(fill: Int, r: Int, stroke: Int = 0, sc: Int = 0): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(fill)
        g.cornerRadius = dp(r).toFloat()
        if (stroke > 0) g.setStroke(dp(stroke), sc)
        return g
    }

    private fun txt(s: String, sp: Float, color: Int = TXT, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = sp
        t.setTextColor(color)
        t.typeface = (if (bold) uiMedium else uiFace) ?: Typeface.DEFAULT
        return t
    }

    private fun lp(w: Int = MATCH, h: Int = WRAP, top: Int = 0): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(w, h)
        p.topMargin = dp(top)
        return p
    }

    private fun vbox(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        return l
    }

    private fun hbox(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.HORIZONTAL
        l.gravity = Gravity.CENTER_VERTICAL
        return l
    }

    private fun pageBox(): LinearLayout {
        val b = vbox()
        b.setPadding(dp(20), dp(14), dp(20), dp(28))
        return b
    }

    private fun title(s: String, sub: String? = null): View {
        val b = vbox()
        b.addView(txt(s, 24f, TXT, true))
        if (sub != null) b.addView(txt(sub, 15f, TXT2), lp(top = 4))
        return b
    }

    private fun section(s: String): View {
        val t = txt(s, 12f, TXT2, true)
        t.letterSpacing = 0.08f
        t.setPadding(dp(4), 0, 0, 0)
        return t
    }

    private fun cardBox(pad: Int = 16, fill: Int = N8, stroke: Int = N7): LinearLayout {
        val c = vbox()
        c.background = rr(fill, 20, 1, stroke)
        c.setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
        return c
    }

    private fun goldButton(label: String, click: () -> Unit): TextView {
        val b = txt(label, 16f, NAVY9, true)
        b.gravity = Gravity.CENTER
        b.background = rr(GOLD, 16)
        b.setPadding(dp(20), dp(14), dp(20), dp(14))
        b.setOnClickListener { click() }
        return b
    }

    private fun softButton(label: String, click: () -> Unit): TextView {
        val b = txt(label, 16f, TXT, true)
        b.gravity = Gravity.CENTER
        b.background = rr(N8, 16, 1, N7)
        b.setPadding(dp(20), dp(14), dp(20), dp(14))
        b.setOnClickListener { click() }
        return b
    }

    /** Two views side by side, equal width and equal height. */
    private fun pair(a: View, b: View): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.weightSum = 2f
        val pa = LinearLayout.LayoutParams(0, MATCH, 1f)
        pa.rightMargin = dp(6)
        val pb = LinearLayout.LayoutParams(0, MATCH, 1f)
        pb.leftMargin = dp(6)
        row.addView(a, pa)
        row.addView(b, pb)
        return row
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun confirm(message: String, action: () -> Unit) {
        AlertDialog.Builder(this)
            .setMessage(message)
            .setPositiveButton(tr("yes")) { _, _ -> action() }
            .setNegativeButton(tr("cancel"), null)
            .show()
    }

    private fun isNight(): Boolean =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private fun currentTheme(): String = fb.getString("theme", null) ?: if (isNight()) "Aqua Night" else "Sky Cloud"

    private fun allThemes(): List<List<String>> {
        val l = ArrayList<List<String>>()
        for (t in D.TH) if (t[0] !in EthioThemes.REMOVED) l.add(t)
        l.addAll(EthioThemes.LIST)
        return l.distinctBy { it[0] }
    }

    private fun wordsLearned(): Int =
        (fb.getString("learn", "") ?: "").split("\n").count { it.contains("\t") }

    private fun imeEnabled(): Boolean = try {
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).enabledInputMethodList.any { it.packageName == packageName }
    } catch (e: Exception) { false }

    private fun imeSelected(): Boolean = try {
        (Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: "").startsWith(packageName)
    } catch (e: Exception) { false }

    private fun openEnable() {
        try { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) } catch (e: Exception) { }
    }

    private fun openPicker() {
        try { (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker() } catch (e: Exception) { }
    }

    // Turn on only after Google Play Billing is connected
    private val sellPremium = false

    /** "BYTE" as drawn in the intro, placed just under the 112 x 72 dp logo. */
    private fun byteMark(): View = object : View(this) {
        private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        private val shape = android.graphics.Path().apply {
            fillType = android.graphics.Path.FillType.EVEN_ODD
            "M328 333 328 351 360 350 360 346 348 347 335 346 335 344 356 344 356 339 338 340 338 339 335 339 335 337 358 337 358 333zM272 333 272 337 283 337 283 351 290 350 290 337 302 336 302 333zM211 333 214 337 216 337 225 345 225 351 232 351 232 345 246 334 246 333 237 333 230 340 227 340 224 336 218 333zM152 332 152 351 180 351 184 348 184 343 182 341 184 340 185 336 182 333 179 333 178 332 170 332 170 333 165 333 164 332zM158 344 176 344 177 346 158 346zM158 337 176 337 178 339 176 340 159 340z"
                .split("z").filter { it.isNotEmpty() }.forEach { part ->
                    val n = part.drop(1).split(" ").map { it.toFloat() }
                    moveTo(n[0], n[1])
                    for (i in 2 until n.size step 2) lineTo(n[i], n[i + 1])
                    close()
                }
        }
        private val art = android.graphics.BitmapFactory.decodeResource(resources, R.drawable.fb_logo_letters)

        // visible left, right and bottom of the letters inside their picture (fractions)
        private val edges: FloatArray by lazy {
            val n = 200
            val small = android.graphics.Bitmap.createScaledBitmap(art, n, n, true)
            fun seen(x: Int, y: Int) = Color.alpha(small.getPixel(x, y)) > 40
            val xs = (0 until n).filter { x -> (0 until n).any { y -> seen(x, y) } }
            val ys = (0 until n).filter { y -> (0 until n).any { x -> seen(x, y) } }
            if (xs.isEmpty()) floatArrayOf(0f, 1f, 1f)
            else floatArrayOf(xs.first() / n.toFloat(), (xs.last() + 1) / n.toFloat(), (ys.last() + 1) / n.toFloat())
        }

        override fun onDraw(c: android.graphics.Canvas) {
            val scale = minOf(dp(112) / art.width.toFloat(), dp(72) / art.height.toFloat())
            val w = art.width * scale
            val h = art.height * scale
            val left = (dp(112) - w) / 2f + w * edges[0]
            val k = w * (edges[1] - edges[0]) / 333f
            c.translate(left, (dp(72) - h) / 2f + h * edges[2])
            c.scale(k, k)
            c.translate(-91f, -323f)
            c.drawPath(shape, paint)
        }
    }

    private fun openPaywall() {
        if (!sellPremium) return
        paywall = true
        render(false)
    }

    private fun setLang(l: String) {
        app.edit().putString("lang", l).apply()
        Tx.lang = l
        render(true)
    }

    private fun rateUs() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")))
        } catch (e: Exception) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName")))
            } catch (e2: Exception) { }
        }
    }


    @Suppress("DEPRECATION")
    private fun versionName(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: ""
    } catch (e: Exception) { "" }

    // ------------------------------------------------------------------ render + nav

    private fun render(keepScroll: Boolean) {
        val y = if (keepScroll) (scroll?.scrollY ?: 0) else 0
        content.removeAllViews()
        nav.visibility = if (paywall) View.GONE else View.VISIBLE
        val page: View = when {
            paywall -> paywallPage()
            tab == 0 -> homePage()
            tab == 1 -> testPage()
            tab == 2 -> themesPage()
            tab == 3 -> fontsPage()
            else -> settingsPage()
        }
        val sv = ScrollView(this)
        sv.overScrollMode = View.OVER_SCROLL_NEVER
        sv.addView(page, ViewGroup.LayoutParams(MATCH, WRAP))
        content.addView(sv, FrameLayout.LayoutParams(MATCH, MATCH))
        scroll = sv
        if (y > 0) sv.post { sv.scrollTo(0, y) }
        buildNav()
    }

    private fun buildNav() {
        nav.removeAllViews()
        val items = listOf(
            VIcon.HOME to "nav_home",
            VIcon.PENCIL to "nav_test",
            VIcon.PALETTE to "nav_themes",
            VIcon.FONT to "nav_fonts",
            VIcon.GEAR to "nav_settings"
        )
        items.forEachIndexed { i, item ->
            val sel = tab == i
            val ink = if (sel) TXT else (TXT and 0x00FFFFFF) or (140 shl 24)
            val b = vbox()
            b.gravity = Gravity.CENTER
            b.setPadding(0, dp(9), 0, dp(8))
            val ic = VIcon(this, item.first, ink, 2f)
            val icp = LinearLayout.LayoutParams(dp(24), dp(24))
            icp.gravity = Gravity.CENTER_HORIZONTAL
            b.addView(ic, icp)
            val lb = txt(tr(item.second), 10.5f, ink, sel)
            lb.maxLines = 1
            lb.gravity = Gravity.CENTER
            b.addView(lb, lp(top = 3))
            b.setOnClickListener { tab = i; folderPage = ""; render(false) }
            val p = LinearLayout.LayoutParams(0, WRAP, 1f)
            p.setMargins(dp(3), dp(8), dp(3), dp(8))
            nav.addView(b, p)
        }
    }

    // ------------------------------------------------------------------ HOME

    private fun homePage(): View {
        val box = pageBox()
        val enabled = imeEnabled()
        val selected = imeSelected()
        val ready = enabled && selected
        val premium = Premium.isPremium(this)

        // header
        val head = hbox()
        head.addView(txt("FidelByte", 22f, TXT, true), LinearLayout.LayoutParams(0, WRAP, 1f))
        val lang = txt(Tx.pick("EN", "አማ", "ትግ", "OR"), 11.5f, GOLD, true)
        lang.gravity = Gravity.CENTER
        lang.background = rr(N8, 14, 1, N7)
        lang.setPadding(dp(9), dp(6), dp(9), dp(6))
        lang.setOnClickListener { flipLang(lang) }
        finishFlip(lang)
        head.addView(lang)
        val tp = LinearLayout.LayoutParams(dp(34), dp(32))
        tp.leftMargin = dp(8)
        head.addView(themeToggle(), tp)
        val crown = headIcon(2)
        crown.contentDescription = "Premium"
        crown.setOnClickListener { openPaywall() }
        val cp = LinearLayout.LayoutParams(dp(34), dp(32))
        cp.leftMargin = dp(8)
        if (sellPremium) head.addView(crown, cp)
        box.addView(head, lp())

        // hero
        val hero = hbox()
        val g = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(CRIMSON, MAROON))
        g.cornerRadius = dp(28).toFloat()
        hero.background = g
        hero.setPadding(dp(22), dp(22), dp(18), dp(22))
        val left = vbox()
        left.addView(txt(Tx.pick("Hello", "ሰላም", "ሰላም", "Akkam"), 38f, Color.WHITE, true))
        left.addView(txt(if (ready) tr("hero_ready") else tr("hero_sub"), 14f, Color.argb(225, 255, 255, 255)), lp(top = 4))
        val sw = txt(tr("switch_kb"), 14f, Color.WHITE, true)
        sw.gravity = Gravity.CENTER
        sw.background = rr(Color.argb(40, 255, 255, 255), 14, 1, Color.argb(130, 255, 255, 255))
        sw.setPadding(dp(16), dp(10), dp(16), dp(10))
        sw.setOnClickListener { openPicker() }
        left.addView(sw, lp(WRAP, WRAP, 14))
        hero.addView(left, LinearLayout.LayoutParams(0, WRAP, 1f))
        val logo = FrameLayout(this)
        for (res in intArrayOf(R.drawable.fb_logo_letters, R.drawable.fb_logo_crown)) {
            val iv = ImageView(this)
            iv.setImageResource(res)
            iv.scaleType = ImageView.ScaleType.FIT_CENTER
            logo.addView(iv, FrameLayout.LayoutParams(dp(112), dp(72)))
        }
        logo.addView(byteMark(), FrameLayout.LayoutParams(dp(112), dp(90)))
        hero.addView(logo, LinearLayout.LayoutParams(dp(112), dp(90)))
        box.addView(hero, lp(top = 16))

        // set up: horizontal bars
        if (ready) {
            val ok = hbox()
            ok.background = rr(N8, 18, 1, N7)
            ok.setPadding(dp(16), dp(14), dp(16), dp(14))
            ok.addView(txt("✓", 20f, GOLD, true))
            val t = txt(tr("ready"), 15f, TXT)
            t.setPadding(dp(12), 0, 0, 0)
            ok.addView(t)
            box.addView(ok, lp(top = 16))
        } else {
            box.addView(section(tr("setup_title")), lp(top = 20))
            box.addView(stepRow(1, tr("step1"), tr("step1_sub"), enabled) { openEnable() }, lp(top = 8))
            box.addView(stepRow(2, tr("step2"), tr("step2_sub"), selected) { openPicker() }, lp(top = 10))
        }

        // premium bar
        if (!premium && sellPremium) box.addView(premiumBar(), lp(top = 16))

        return box
    }

    /** Horizontal gold bar with the 3D crown emoji. */
    private fun premiumBar(): View {
        val pb = hbox()
        val pg = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(GOLD, GOLD6))
        pg.cornerRadius = dp(14).toFloat()
        pb.background = pg
        pb.setPadding(dp(22), dp(22), dp(22), dp(22))
        pb.minimumHeight = dp(92)
        pb.gravity = Gravity.CENTER_VERTICAL
        pb.addView(txt("👑", 34f))
        val col = vbox()
        col.setPadding(dp(14), 0, dp(8), 0)
        col.addView(txt(tr("go_premium"), 20f, NAVY9, true))
        col.addView(txt(tr("go_premium_sub"), 14f, NAVY9), lp(top = 3))
        pb.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        pb.addView(txt("›", 20f, NAVY9, true))
        pb.setOnClickListener { openPaywall() }
        return pb
    }

    private fun stepRow(n: Int, title: String, sub: String, done: Boolean, click: () -> Unit): View {
        val row = hbox()
        row.background = rr(N8, 20, 1, N7)
        row.setPadding(dp(14), dp(14), dp(14), dp(14))
        val badge = txt(if (done) "✓" else n.toString(), 15f, if (done) NAVY9 else GOLD, true)
        badge.gravity = Gravity.CENTER
        badge.background = rr(if (done) GOLD else N7, 16)
        row.addView(badge, LinearLayout.LayoutParams(dp(32), dp(32)))
        val col = vbox()
        col.setPadding(dp(12), 0, dp(8), 0)
        col.addView(txt(title, 14f, TXT, true))
        col.addView(txt(sub, 12f, TXT2))
        row.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        if (!done) {
            val b = txt(tr("open"), 13f, NAVY9, true)
            b.gravity = Gravity.CENTER
            b.background = rr(GOLD, 12)
            b.setPadding(dp(16), dp(8), dp(16), dp(8))
            b.setOnClickListener { click() }
            row.addView(b)
        }
        return row
    }

    // ------------------------------------------------------------------ TEST

    private fun testPage(): View {
        val box = pageBox()
        box.addView(title(tr("test_title"), tr("test_sub")), lp())

        val et = EditText(this)
        et.hint = tr("test_hint")
        et.setHintTextColor(TXT2)
        et.setTextColor(TXT)
        et.textSize = 18f
        uiFace?.let { et.typeface = it }
        et.gravity = Gravity.TOP or Gravity.START
        et.minLines = 8
        et.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        et.background = rr(N8, 20, 1, N7)
        et.setPadding(dp(18), dp(16), dp(18), dp(16))
        et.setText(testText)
        et.setSelection(et.text.length)
        et.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) { }
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) { testText = s?.toString() ?: "" }
            override fun afterTextChanged(s: Editable?) { }
        })
        box.addView(et, lp(top = 18))

        val clear = softButton(tr("clear")) { testText = ""; et.setText("") }
        val sw = goldButton(tr("switch_kb")) { openPicker() }
        box.addView(pair(clear, sw), lp(top = 14))

        if (!imeSelected()) {
            val tip = hbox()
            tip.background = rr(N8, 16, 1, N7)
            tip.setPadding(dp(14), dp(12), dp(14), dp(12))
            tip.addView(VIcon(this, VIcon.INFO, GOLD), LinearLayout.LayoutParams(dp(22), dp(22)))
            val t = txt(tr("test_tip"), 13f, TXT2)
            t.setPadding(dp(12), 0, 0, 0)
            tip.addView(t, LinearLayout.LayoutParams(0, WRAP, 1f))
            box.addView(tip, lp(top = 16))
        }
        return box
    }

    // ------------------------------------------------------------------ THEMES

    private fun themesPage(): View {
        val box = pageBox()
        val all = allThemes()
        val modes = all.filter { it[0] in EthioThemes.MODES }
        val ethio = all.filter { it[0] in EthioThemes.NAMES && it[0] !in EthioThemes.MODES }
        val classic = all.filter { it[0] !in EthioThemes.NAMES }
        box.addView(title(tr("themes_title"), String.format(tr("themes_n"), all.size) + " · " + tr("themes_sub")), lp())

        // big live picture of the theme that is active now
        val cur = all.firstOrNull { it[0] == currentTheme() } ?: all.first()
        box.addView(section(tr("current_theme")), lp(top = 18))
        val big = KbPreview(this, Color.parseColor(cur[1]), Color.parseColor(cur[2]), Color.parseColor(cur[3]), Color.parseColor(cur[4]))
        box.addView(big, lp(MATCH, dp(165), 8))
        box.addView(txt(cur[0], 15f, GOLD, true), lp(top = 8))

        if (modes.isNotEmpty()) {
            box.addView(section(tr("sec_modes")), lp(top = 22))
            addThemeGrid(box, modes)
        }
        if (ethio.isNotEmpty()) {
            box.addView(section(tr("sec_ethio")), lp(top = 24))
            addThemeGrid(box, ethio)
        }
        box.addView(section(tr("sec_classic")), lp(top = 24))
        addThemeGrid(box, classic)
        return box
    }

    private fun addThemeGrid(box: LinearLayout, all: List<List<String>>) {
        val themes = all.filter { sellPremium || it[0] in Premium.FREE_THEMES }
        val premium = Premium.isPremium(this)
        val cur = currentTheme()
        var i = 0
        while (i < themes.size) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.weightSum = 2f
            for (k in 0..1) {
                val idx = i + k
                val p = LinearLayout.LayoutParams(0, WRAP, 1f)
                p.setMargins(dp(if (k == 0) 0 else 4), 0, dp(if (k == 0) 4 else 0), 0)
                if (idx < themes.size) {
                    val t = themes[idx]
                    val locked = !premium && t[0] !in Premium.FREE_THEMES
                    val card = themeCard(t, t[0] == cur, locked)
                    card.setOnClickListener {
                        if (locked) {
                            openPaywall()
                        } else {
                            fb.edit().putString("theme", t[0]).apply()
                            render(true)
                        }
                    }
                    row.addView(card, p)
                } else {
                    row.addView(View(this), p)
                }
            }
            box.addView(row, lp(top = 8))
            i += 2
        }
    }

    private fun themeCard(t: List<String>, selected: Boolean, locked: Boolean): View {
        val box = vbox()
        box.background = rr(N8, 14, if (selected) 2 else 1, if (selected) GOLD else N7)
        box.setPadding(dp(6), dp(6), dp(6), dp(7))

        val kb = KbPreview(this, Color.parseColor(t[1]), Color.parseColor(t[2]), Color.parseColor(t[3]), Color.parseColor(t[4]), false)
        box.addView(kb, lp(MATCH, dp(80)))

        val nameRow = hbox()
        val nm = txt(t[0], 12f, TXT, true)
        nm.maxLines = 1
        nm.ellipsize = TextUtils.TruncateAt.END
        nameRow.addView(nm, LinearLayout.LayoutParams(0, WRAP, 1f))
        if (selected) {
            nameRow.addView(txt("✓", 14f, GOLD, true))
        } else if (locked) {
            nameRow.addView(VIcon(this, VIcon.CROWN, GOLD), LinearLayout.LayoutParams(dp(16), dp(16)))
        }
        box.addView(nameRow, lp(top = 6))
        return box
    }

    // ------------------------------------------------------------------ FONTS

    private val faceCache = HashMap<String, Typeface?>()

    private fun previewFace(o: FontOpt): Typeface? {
        if (faceCache.containsKey(o.id)) return faceCache[o.id]
        val asset = o.asset
        val family = o.family
        val face: Typeface? = try {
            if (asset != null) Typeface.createFromAsset(assets, asset)
            else if (family != null) Typeface.create(family, Typeface.NORMAL)
            else null
        } catch (e: Exception) { null }
        faceCache[o.id] = face
        return face
    }

    private fun fontsPage(): View {
        val box = pageBox()
        box.addView(title(tr("fonts_title"), tr("fonts_sub")), lp())
        val list = vbox()
        list.addView(miniHeader(tr("sec_font_am")), lp())
        addFontRows(list, "fam", FontCat.AM.filter { sellPremium || it.id in Premium.FREE_FONTS }, "am_system", tr("sample_am"))
        list.addView(miniHeader(tr("sec_font_en")), lp(top = 8))
        addFontRows(list, "fen", FontCat.EN.filter { sellPremium || it.id in Premium.FREE_FONTS }, "en_inter", tr("sample_en"))
        box.addView(list, lp(top = 8))
        return box
    }

    private fun miniHeader(s: String): View {
        val t = txt(s, 11f, TXT2, true)
        t.letterSpacing = 0.08f
        t.setPadding(dp(16), dp(12), dp(16), dp(4))
        return t
    }

    private fun divider(): View {
        val d = View(this)
        d.setBackgroundColor(N7)
        return d
    }

    private fun addFontRows(card: LinearLayout, prefKey: String, list: List<FontOpt>, defId: String, sample: String) {
        val premium = Premium.isPremium(this)
        val curId = fb.getString(prefKey, null) ?: defId
        list.forEachIndexed { i, o ->
            val locked = !premium && o.id !in Premium.FREE_FONTS
            val sel = o.id == curId
            val row = hbox()
            row.setPadding(dp(16), dp(8), dp(12), dp(8))
            row.minimumHeight = dp(44)
            row.gravity = Gravity.CENTER_VERTICAL
            row.background = rr(N8, 14, 1, N7)
            val nm = txt(o.name, 13f, if (sel) GOLD else TXT, sel)
            nm.maxLines = 1
            nm.ellipsize = TextUtils.TruncateAt.END
            row.addView(nm, LinearLayout.LayoutParams(0, WRAP, 1f))
            val sm = txt(sample, 16f, TXT)
            sm.gravity = Gravity.END
            sm.maxLines = 1
            sm.ellipsize = TextUtils.TruncateAt.END
            val face = previewFace(o)
            sm.typeface = face ?: Typeface.DEFAULT
            row.addView(sm, LinearLayout.LayoutParams(0, WRAP, 1f))
            val st: View = when {
                sel -> txt("✓", 17f, GOLD, true)
                locked -> VIcon(this, VIcon.CROWN, GOLD)
                else -> View(this)
            }
            val sp = LinearLayout.LayoutParams(dp(24), dp(24))
            sp.leftMargin = dp(8)
            row.addView(st, sp)
            row.setOnClickListener {
                if (locked) {
                    openPaywall()
                } else {
                    fb.edit().putString(prefKey, o.id).apply()
                    render(true)
                }
            }
            card.addView(row, lp(top = if (i > 0) 8 else 0))
        }
    }

    // ------------------------------------------------------------------ SETTINGS

    /** The single settings card: small section labels and rows, no dividers. */
    private fun settingsCard(items: List<View>): View {
        val c = vbox()
        c.background = rr(N8, 16, 1, N7)
        c.setPadding(0, dp(6), 0, dp(6))
        items.forEach { c.addView(it, lp()) }
        return c
    }

    private fun settingsPage(): View {
        if (folderPage.isNotEmpty()) return folderView()
        val box = pageBox()
        box.addView(title(tr("nav_settings")), lp())
        val premium = Premium.isPremium(this)

        if (!premium && sellPremium) box.addView(premiumBar(), lp(top = 16))
        val items = ArrayList<View>()
        if (premium && sellPremium) items.add(infoRow(VIcon.CROWN, tr("premium_row"), tr("premium_on")) { openPaywall() })

        box.addView(section(tr("sec_general")), lp(top = 20))
        items.addAll(
            listOf(
                infoRow(VIcon.GLOBE, tr("lang"), Tx.name()) { },
                folderRow(VIcon.INFO, "how")
            )
        )

        box.addView(settingsCard(items), lp(top = 8))
        items.clear()
        box.addView(section(Tx.pick("Keyboard & data", "ኪቦርድ እና ዳታ", "ኪቦርድን ዳታን", "Kiiboordii fi deetaa")), lp(top = 20))
        items.add(folderRow(VIcon.KEYBOARD, "input"))

        items.addAll(
            listOf(
                infoRow(VIcon.TRASH, tr("dict_clear"), String.format(tr("words_n"), wordsLearned())) {
                    confirm(tr("sure")) {
                        fb.edit().remove("learn").putLong("rev", now()).apply()
                        toast(tr("done"))
                        render(true)
                    }
                },
                infoRow(VIcon.RESET, tr("reset"), tr("reset_sub")) {
                    confirm(tr("sure")) {
                        fb.edit().clear().putLong("rev", now()).apply()
                        toast(tr("done"))
                        render(true)
                    }
                }
            )
        )

        val about = ArrayList<View>()
        about.add(infoRow(VIcon.SHARE, tr("share"), "") {
            val i = Intent(Intent.ACTION_SEND)
            i.type = "text/plain"
            i.putExtra(Intent.EXTRA_TEXT, tr("share_text"))
            try { startActivity(Intent.createChooser(i, null)) } catch (e: Exception) { }
        })
        about.add(infoRow(VIcon.STAR, tr("rate"), tr("rate_sub")) { rateUs() })
                about.add(folderRow(VIcon.INFO, "about"))
        if (Premium.isDebuggable(this) && premium) {
            about.add(infoRow(VIcon.RESET, tr("reset_prem_test"), "") {
                Premium.setPremium(this, false)
                render(true)
            })
        }
        box.addView(settingsCard(items), lp(top = 8))
        box.addView(section(tr("sec_about")), lp(top = 20))
        about.add(infoRow(VIcon.INFO, Tx.pick("Privacy policy", "የግላዊነት ፖሊሲ", "ፖሊሲ ብሕትውና", "Imaammata dhuunfaa"), "") {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://dashcameo.github.io/privacy")))
        })
        box.addView(settingsCard(about), lp(top = 8))
        val ver = txt("FidelByte v" + versionName(), 12f, TXT2)
        ver.gravity = Gravity.CENTER
        box.addView(ver, lp(top = 24))
        return box
    }

    private fun folderTitle(id: String): String = when (id) {
        "how" -> Tx.pick("How to use", "አጠቃቀም", "ኣጠቓቕማ", "Akkaataa itti fayyadamaa")
        "about" -> Tx.pick("About us", "ስለ እኛ", "ብዛዕባና", "Waa'ee keenya")
        else -> tr("input_folder")
    }

    private fun folderRow(kind: Int, id: String): View =
        infoRow(kind, folderTitle(id), if (id == "input") tr("input_folder_sub") else "") {
            folderPage = id
            render(false)
        }

    private class Step(val hint: String, val typed: String, val tray: List<String>, val chosen: String, val key: String)

    /** Loops through typing a greeting the way that language's keyboard does it. */
    private fun typingDemo(): View {
        val box = vbox()
        box.setPadding(dp(16), dp(14), dp(16), dp(6))
        val hint = txt("", 13f, GOLD, true)
        val out = txt(" ", 28f, TXT, true)
        out.gravity = Gravity.CENTER
        val tray = hbox()
        val keys = hbox()
        fun chips(row: LinearLayout, items: List<String>, on: String) {
            row.removeAllViews()
            items.forEach {
                val t = txt(it, 19f, if (it == on) NAVY9 else TXT)
                t.gravity = Gravity.CENTER
                t.background = rr(if (it == on) GOLD else BG0, 8, 1, N7)
                val l = LinearLayout.LayoutParams(0, dp(40), 1f)
                l.setMargins(dp(2), 0, dp(2), 0)
                row.addView(t, l)
            }
        }
        val tap = Tx.pick("Tap the letter", "ፊደሉን ይንኩ", "ፊደል ጠውቑ", "Qubee tuqi")
        val pick = Tx.pick("Pick its form", "ቅርጹን ይምረጡ", "ቅርጹ ምረጹ", "")
        // each step: hint, typed text, tray (forms or suggestions), chosen item, pressed key
        fun step(h: String, typed: String, row: List<String>, on: String, key: String) =
            Step(h, typed, row, on, key)
        fun forms(f: String) = f.split(" ")
        val keyRow: List<String>
        val steps: List<Step>
        when (Tx.lang) {
            "en" -> {
                // Latin keys type directly; a suggested word completes it
                val sug = listOf("Help", "Hello", "Held")
                keyRow = listOf("H", "E", "L", "O", "P")
                steps = listOf(
                    step("1. $tap H", "H", sug, "", "H"),
                    step("2. $tap E", "He", sug, "", "E"),
                    step("3. $tap L", "Hel", sug, "", "L"),
                    step("4. Pick the suggested word", "Hello ", sug, "Hello", ""),
                    step("✓ Hello", "Hello ", emptyList(), "", "")
                )
            }
            "om" -> {
                // Latin keys type directly; a suggested word completes it
                val sug = listOf("Akka", "Akkam", "Akkasumas")
                val choose = "Jecha yaadame filadhu"
                keyRow = listOf("A", "K", "M", "N", "S")
                steps = listOf(
                    step("1. $tap A", "A", sug, "", "A"),
                    step("2. $tap K", "Ak", sug, "", "K"),
                    step("3. $tap K", "Akk", sug, "", "K"),
                    step("4. $choose", "Akkam ", sug, "Akkam", ""),
                    step("✓ Akkam", "Akkam ", emptyList(), "", "")
                )
            }
            "ti" -> {
                val k = forms("ከ ኩ ኪ ካ ኬ ክ ኮ")
                val m = forms("መ ሙ ሚ ማ ሜ ም ሞ")
                keyRow = listOf("ህ", "ል", "ም", "ክ", "ይ")
                steps = listOf(
                    step("1. $tap ክ", "ክ", k, "", "ክ"), step("2. $pick ከ", "ከ", k, "ከ", ""),
                    step("3. $tap ም", "ከም", m, "", "ም"), step("4. $pick መ", "ከመ", m, "መ", ""),
                    step("5. $tap ይ", "ከመይ", emptyList(), "", "ይ"), step("✓ ከመይ", "ከመይ", emptyList(), "", "")
                )
            }
            else -> {
                val s = forms("ሰ ሱ ሲ ሳ ሴ ስ ሶ")
                val l = forms("ለ ሉ ሊ ላ ሌ ል ሎ")
                keyRow = listOf("ህ", "ል", "ም", "ር", "ስ")
                steps = listOf(
                    step("1. $tap ስ", "ስ", s, "", "ስ"), step("2. $pick ሰ", "ሰ", s, "ሰ", ""),
                    step("3. $tap ል", "ሰል", l, "", "ል"), step("4. $pick ላ", "ሰላ", l, "ላ", ""),
                    step("5. $tap ም", "ሰላም", emptyList(), "", "ም"), step("✓ ሰላም", "ሰላም", emptyList(), "", "")
                )
            }
        }
        box.addView(hint, lp())
        box.addView(out, lp(top = 8))
        box.addView(tray, LinearLayout.LayoutParams(MATCH, dp(40)))
        box.addView(keys, lp(top = 10))
        var i = 0
        val play = object : Runnable {
            override fun run() {
                val st = steps[i % steps.size]
                hint.text = st.hint
                out.text = st.typed
                chips(tray, st.tray, st.chosen)
                chips(keys, keyRow, st.key)
                i++
                box.postDelayed(this, 1300)
            }
        }
        box.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { play.run() }
            override fun onViewDetachedFromWindow(v: View) { v.removeCallbacks(play) }
        })
        return box
    }

    /** A full page inside the Settings tab, with its own back arrow. */
    private fun folderView(): View {
        val box = pageBox()
        val head = hbox()
        head.gravity = Gravity.CENTER_VERTICAL
        val back = txt("‹", 30f, TXT, true)
        back.gravity = Gravity.CENTER
        back.setOnClickListener { folderPage = ""; render(false) }
        head.addView(back, LinearLayout.LayoutParams(dp(40), dp(44)))
        head.addView(txt(folderTitle(folderPage), 18f, TXT, true))
        box.addView(head, lp())
        val rows: List<View> = if (folderPage == "input") listOf(
            toggleRow(tr("caps"), tr("caps_sub"), "caps"),
            heightRow(),
            toggleRow(Tx.pick("Borderless keyboard", "ድንበር የሌለው ኪቦርድ", "ዶብ ዘይብሉ ኪቦርድ", "Kiiboordii daangaa hin qabne"),
                Tx.pick("Remove key borders for a seamless look", "የቁልፎችን ድንበር ያስወግዳል", "ዶብ መፍትሕ የልግስ", "Daangaa furtuu balleessi"), "borderless", false),
            toggleRow(tr("vib"), tr("vib_sub"), "vib"),
            toggleRow(tr("sound"), tr("sound_sub"), "sound")
        ) else {
            val body = txt(if (folderPage == "how") howToText() else aboutText(), 14f, TXT)
            body.setLineSpacing(dp(5).toFloat(), 1f)
            body.setPadding(dp(16), dp(14), dp(16), dp(10))
            if (folderPage == "how") listOf(typingDemo(), body)
            else {
                val credits = txt("Credits: Language resources acquired from Wikilangs and Wikipedia (MIT, CC BY-SA 4.0), Tigrinya-WordCount (MIT), wordfreq by Robyn Speer (CC BY-SA 4.0) and the LibreOffice dictionary (SCOWL).\nFull Credits: https://dashcameo.github.io/licenses", 14f, TXT)
                credits.typeface = uiItalic ?: Typeface.defaultFromStyle(Typeface.ITALIC)
                credits.setLineSpacing(dp(4).toFloat(), 1f)
                credits.setPadding(dp(16), dp(4), dp(16), dp(10))
                android.text.util.Linkify.addLinks(credits, android.text.util.Linkify.WEB_URLS)
                credits.setLinkTextColor(GOLD)
                val contact = txt("Contact us: instashortner@gmail.com", 14f, TXT)
                contact.typeface = uiItalic ?: Typeface.defaultFromStyle(Typeface.ITALIC)
                contact.gravity = Gravity.CENTER_HORIZONTAL
                contact.setPadding(dp(16), dp(4), dp(16), dp(10))
                android.text.util.Linkify.addLinks(contact, android.text.util.Linkify.EMAIL_ADDRESSES)
                contact.setLinkTextColor(GOLD)
                listOf(infoRow(VIcon.GLOBE, tr("lang"), Tx.name()) { }, body, credits, contact)
            }
        }
        box.addView(settingsCard(rows), lp(top = 12))
        return box
    }

    private fun rowBox(): LinearLayout {
        val row = hbox()
        row.setPadding(dp(16), dp(9), dp(16), dp(9))
        row.minimumHeight = dp(46)
        row.gravity = Gravity.CENTER_VERTICAL
        return row
    }

    private fun infoRow(kind: Int, title: String, value: String, click: () -> Unit): View {
        val row = rowBox()
        val chip = kind == VIcon.GLOBE
        row.addView(VIcon(this, kind, TXT), LinearLayout.LayoutParams(dp(22), dp(22)))
        val col = vbox()
        col.setPadding(dp(14), 0, dp(8), 0)
        col.addView(txt(title, 14f, TXT, true))
        if (value.isNotEmpty() && !chip) col.addView(txt(value, 12f, GOLD), lp(top = 1))
        row.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        if (chip) {
            val c = txt(value, 12f, GOLD)
            c.setPadding(dp(10), dp(4), dp(10), dp(4))
            c.background = rr((GOLD and 0x00FFFFFF) or (36 shl 24), 6, 1, (GOLD and 0x00FFFFFF) or (90 shl 24))
            val cl = LinearLayout.LayoutParams(WRAP, WRAP)
            cl.rightMargin = dp(10)
            row.addView(c, cl)
            row.setOnClickListener { flipLang(c) }
            finishFlip(c)
        } else {
            row.addView(txt("›", 20f, TXT2, true))
            row.setOnClickListener { click() }
        }
        return row
    }

    private fun toggleRow(title: String, sub: String, key: String, def: Boolean = true): View {
        val row = rowBox()
        val col = vbox()
        col.addView(txt(title, 14f, TXT, true))
        col.addView(txt(sub, 12f, TXT2), lp(top = 2))
        row.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        val sw = Switch(this)
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        sw.thumbTintList = ColorStateList(states, intArrayOf(Color.WHITE, TXT2))
        sw.trackTintList = ColorStateList(states, intArrayOf(GOLD, (TXT and 0x00FFFFFF) or (70 shl 24)))
        sw.isChecked = fb.getBoolean(key, def)
        sw.setOnCheckedChangeListener { _, v -> fb.edit().putBoolean(key, v).apply() }
        row.addView(sw)
        row.setOnClickListener { sw.toggle() }
        return row
    }

    private fun heightRow(): View {
        val row = rowBox()
        val col = vbox()
        col.addView(txt(tr("key_height"), 14f, TXT, true))
        col.addView(txt(tr("key_height_sub"), 12f, TXT2), lp(top = 2))
        row.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))

        fun percent(kh: Int) = "${(kh - 42) * 100 / 22}%"
        val start = fb.getInt("kh", 56).coerceIn(42, 64)
        val label = txt(percent(start), 14f, GOLD, true)
        label.gravity = Gravity.CENTER
        val bar = android.widget.SeekBar(this)
        bar.max = 22
        bar.progress = start - 42
        bar.progressTintList = ColorStateList.valueOf(GOLD)
        bar.thumbTintList = ColorStateList.valueOf(GOLD)
        bar.setPadding(dp(8), 0, dp(8), 0)
        bar.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: android.widget.SeekBar, v: Int, user: Boolean) {
                label.text = percent(v + 42)
                fb.edit().putInt("kh", v + 42).apply()
            }
            override fun onStartTrackingTouch(sb: android.widget.SeekBar) {}
            override fun onStopTrackingTouch(sb: android.widget.SeekBar) {}
        })
        val line = hbox()
        line.gravity = Gravity.CENTER_VERTICAL
        for (d in intArrayOf(-2, 2)) {
            val b = txt(if (d < 0) "−" else "+", 22f, TXT2)
            b.gravity = Gravity.CENTER
            b.setOnClickListener { bar.progress = bar.progress + d }
            if (d > 0) line.addView(bar, LinearLayout.LayoutParams(0, dp(36), 1f))
            line.addView(b, LinearLayout.LayoutParams(dp(28), dp(36)))
        }
        val side = vbox()
        side.addView(label, lp())
        side.addView(line, lp())
        row.addView(side, LinearLayout.LayoutParams(dp(170), WRAP))
        return row
    }

    // ------------------------------------------------------------------ PREMIUM

    private fun paywallPage(): View {
        val box = pageBox()
        val premium = Premium.isPremium(this)

        val top = hbox()
        top.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val close = txt("✕", 18f, TXT, true)
        close.gravity = Gravity.CENTER
        close.background = rr(N8, 14, 1, N7)
        close.setOnClickListener { paywall = false; render(false) }
        top.addView(close, LinearLayout.LayoutParams(dp(44), dp(40)))
        box.addView(top, lp())

        val crownBig = TextView(this)
        crownBig.text = "👑"
        crownBig.textSize = 56f
        crownBig.gravity = Gravity.CENTER
        box.addView(crownBig, lp(top = 4))
        val h = txt(if (premium) tr("you_prem") else tr("prem_title"), 26f, GOLD, true)
        h.gravity = Gravity.CENTER
        box.addView(h, lp(top = 8))
        val s = txt(if (premium) tr("thanks") else tr("prem_sub"), 15f, TXT2)
        s.gravity = Gravity.CENTER
        box.addView(s, lp(top = 6))

        val perks = cardBox(18)
        for (k in listOf("b1", "b2", "b3", "b4")) {
            val r = hbox()
            r.addView(txt("✓", 17f, GOLD, true), LinearLayout.LayoutParams(dp(28), WRAP))
            val label = if (k == "b1") String.format(tr(k), allThemes().size) else tr(k)
            r.addView(txt(label, 15f, TXT), LinearLayout.LayoutParams(0, WRAP, 1f))
            perks.addView(r, lp(top = if (k == "b1") 0 else 12))
        }
        box.addView(perks, lp(top = 20))

        if (!premium) {
            box.addView(planCard(Premium.YEARLY, tr("plan_yearly"), tr("per_year"), tr("best")), lp(top = 16))
            box.addView(planCard(Premium.MONTHLY, tr("plan_monthly"), tr("per_month"), null), lp(top = 10))
            box.addView(planCard(Premium.THREE_YEARS, if (Tx.am) "ሦስት ዓመት" else "Three Years", if (Tx.am) "በየ 3 ዓመቱ" else "every 3 years", null), lp(top = 10))
            box.addView(goldButton(tr("cont")) {
                Premium.purchase(this, plan) { render(false) }
            }, lp(top = 18))
            val rs = txt(tr("restore"), 14f, TXT2, true)
            rs.gravity = Gravity.CENTER
            rs.setPadding(0, dp(14), 0, dp(6))
            rs.setOnClickListener { Premium.restore(this) { render(false) } }
            box.addView(rs, lp())
            val fine = txt(tr("fine"), 11f, TXT2)
            fine.gravity = Gravity.CENTER
            box.addView(fine, lp(top = 6))
        } else {
            box.addView(goldButton(tr("back")) { paywall = false; render(false) }, lp(top = 22))
        }
        return box
    }

    private fun planCard(id: String, name: String, per: String, badge: String?): View {
        val sel = plan == id
        val row = hbox()
        row.background = rr(N8, 20, if (sel) 2 else 1, if (sel) GOLD else N7)
        row.setPadding(dp(16), dp(16), dp(16), dp(16))
        row.addView(txt(if (sel) "●" else "○", 18f, if (sel) GOLD else TXT2, true), LinearLayout.LayoutParams(dp(30), WRAP))
        val col = vbox()
        val nameRow = hbox()
        nameRow.addView(txt(name, 17f, TXT, true))
        if (badge != null) {
            val b = txt(badge, 10f, NAVY9, true)
            b.background = rr(GOLD, 8)
            b.setPadding(dp(8), dp(3), dp(8), dp(3))
            val bp = LinearLayout.LayoutParams(WRAP, WRAP)
            bp.leftMargin = dp(8)
            nameRow.addView(b, bp)
        }
        col.addView(nameRow)
        col.addView(txt(per, 13f, TXT2), lp(top = 2))
        row.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        row.addView(txt(Premium.PRICES[id] ?: "", 20f, GOLD, true))
        row.setOnClickListener { plan = id; render(true) }
        return row
    }
}
