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
    private var inputOpen = false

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

    private fun themeToggle(): View {
        val t = txt(if (dark) "☀" else "☾", 18f, TXT, true)
        t.gravity = Gravity.CENTER
        t.background = rr(N8, 14, 1, N7)
        t.contentDescription = if (dark) "Light mode" else "Dark mode"
        t.setOnClickListener {
            app.edit().putString("ui", if (dark) "light" else "dark").apply()
            intent.putExtra("tab", tab)
            recreate()
        }
        return t
    }

    /** A settings row that opens its text underneath instead of in a pop-up. */
    private fun expandRow(kind: Int, title: String, value: String, body: String): View {
        val wrap = vbox()
        val text = txt(body, 13f, TXT2)
        text.setLineSpacing(dp(3).toFloat(), 1f)
        text.setPadding(dp(12), dp(6), dp(10), dp(6))
        val folder = subFolder(listOf(text))
        folder.visibility = View.GONE
        val row = infoRow(kind, title, value) {} as LinearLayout
        val chev = row.getChildAt(row.childCount - 1)
        row.setOnClickListener {
            val open = folder.visibility == View.GONE
            folder.visibility = if (open) View.VISIBLE else View.GONE
            chev.rotation = if (open) 90f else 0f
        }
        wrap.addView(row, lp())
        wrap.addView(folder, folderLp())
        return wrap
    }

    private fun howToText(): String = if (Tx.am) """1. በመነሻ ገጽ ኪቦርዱን ያንቁ፣ ከዚያ ይምረጡ።
2. አማርኛ ለመጻፍ ፊደል ይንኩ፣ ከዚያ ከላይ ካለው ረድፍ ቅርጹን ይምረጡ።
3. AB/ሀሁ ቋንቋ ይቀይራል።
4. ፎ ፊደል ዓይነት፣ የቀለም ምልክት ገጽታ ይቀይራል።
5. በኢሞጂ ገጽ የማጥፊያ ቁልፉን ይዘው በመቆየት ደጋግመው ያጥፉ።
6. AI ጽሑፍ ያርማል። ዘመናዊ እርማት የAPI ቁልፍና ኢንተርኔት ይፈልጋል፤ ጽሑፉ ወደ Anthropic ይላካል።"""
        else """1. On Home, enable the keyboard, then select it.
2. For Amharic, tap a letter, then pick its form from the row above.
3. AB/ሀሁ switches language.
4. ፎ changes fonts. The palette icon changes themes.
5. On the emoji page, hold the delete arrow to erase repeatedly.
6. AI fixes text. Smart fix needs an API key and internet, and sends your text to Anthropic."""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try { requestWindowFeature(Window.FEATURE_NO_TITLE) } catch (e: Exception) { }
        try { actionBar?.hide() } catch (e: Exception) { }

        fb = getSharedPreferences("fb", MODE_PRIVATE)
        app = getSharedPreferences("app", MODE_PRIVATE)
        applyPalette()
        tab = intent.getIntExtra("tab", tab)
        val saved = app.getString("lang", null)
        Tx.am = if (saved != null) saved == "am" else Locale.getDefault().language == "am"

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
        if (bold) t.typeface = Typeface.DEFAULT_BOLD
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
        b.addView(txt(s, 28f, TXT, true))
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

    private fun openPaywall() {
        paywall = true
        render(false)
    }

    private fun setLang(l: String) {
        app.edit().putString("lang", l).apply()
        Tx.am = l == "am"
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
            b.setOnClickListener { tab = i; render(false) }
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
        head.addView(txt("FidelByte", 26f, TXT, true), LinearLayout.LayoutParams(0, WRAP, 1f))
        val lang = txt(if (Tx.am) "EN" else "አማ", 13f, GOLD, true)
        lang.gravity = Gravity.CENTER
        lang.background = rr(N8, 14, 1, N7)
        lang.setPadding(dp(12), dp(8), dp(12), dp(8))
        lang.setOnClickListener { setLang(if (Tx.am) "en" else "am") }
        head.addView(lang)
        val tp = LinearLayout.LayoutParams(dp(44), dp(40))
        tp.leftMargin = dp(8)
        head.addView(themeToggle(), tp)
        val crown = FrameLayout(this)
        crown.background = rr(N8, 14, 1, N7)
        crown.addView(VIcon(this, VIcon.CROWN, if (premium) GOLD else TXT), FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
        crown.setOnClickListener { openPaywall() }
        val cp = LinearLayout.LayoutParams(dp(44), dp(40))
        cp.leftMargin = dp(8)
        head.addView(crown, cp)
        box.addView(head, lp())

        // hero
        val hero = hbox()
        val g = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(CRIMSON, MAROON))
        g.cornerRadius = dp(28).toFloat()
        hero.background = g
        hero.setPadding(dp(22), dp(22), dp(18), dp(22))
        val left = vbox()
        left.addView(txt("ሰላም", 38f, Color.WHITE, true))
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
        hero.addView(logo, LinearLayout.LayoutParams(dp(112), dp(72)))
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
        if (!premium) box.addView(premiumBar(), lp(top = 16))

        // voice input bar (coming soon)
        val vb = hbox()
        vb.background = rr(N8, 20, 1, N7)
        vb.setPadding(dp(16), dp(14), dp(16), dp(14))
        vb.addView(VIcon(this, VIcon.MIC, TXT), LinearLayout.LayoutParams(dp(26), dp(26)))
        val vcol = vbox()
        vcol.setPadding(dp(14), 0, dp(8), 0)
        vcol.addView(txt(tr("voice"), 16f, TXT, true))
        val pill = txt(tr("soon").uppercase(Locale.getDefault()), 10f, NAVY9, true)
        pill.background = rr(GOLD, 8)
        pill.setPadding(dp(8), dp(3), dp(8), dp(3))
        vcol.addView(pill, lp(WRAP, WRAP, 6))
        vb.addView(vcol, LinearLayout.LayoutParams(0, WRAP, 1f))
        vb.setOnClickListener { toast(tr("soon")) }
        box.addView(vb, lp(top = 10))
        return box
    }

    /** Horizontal gold bar with the 3D crown emoji. */
    private fun premiumBar(): View {
        val pb = hbox()
        val pg = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(GOLD, GOLD6))
        pg.cornerRadius = dp(14).toFloat()
        pb.background = pg
        pb.setPadding(dp(16), dp(9), dp(16), dp(9))
        pb.minimumHeight = dp(46)
        pb.gravity = Gravity.CENTER_VERTICAL
        pb.addView(txt("👑", 22f))
        val col = vbox()
        col.setPadding(dp(14), 0, dp(8), 0)
        col.addView(txt(tr("go_premium"), 15f, NAVY9, true))
        col.addView(txt(tr("go_premium_sub"), 12f, NAVY9), lp(top = 1))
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
        col.addView(txt(title, 15f, TXT, true))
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

    private fun addThemeGrid(box: LinearLayout, themes: List<List<String>>) {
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
        addFontRows(list, "fam", FontCat.AM, "am_system", tr("sample_am"))
        list.addView(miniHeader(tr("sec_font_en")), lp(top = 8))
        addFontRows(list, "fen", FontCat.EN, "en_inter", tr("sample_en"))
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
            if (face != null) sm.typeface = face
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
        c.setPadding(0, 0, 0, dp(6))
        items.forEach { c.addView(it, lp()) }
        return c
    }

    /** Indented panel with a gold edge, shown under an opened row. */
    private fun subFolder(rows: List<View>): LinearLayout {
        val frame = hbox()
        frame.background = rr(BG0, 12, 1, N7)
        frame.setPadding(dp(8), dp(6), dp(4), dp(6))
        val edge = View(this)
        edge.background = rr(GOLD, 2)
        frame.addView(edge, LinearLayout.LayoutParams(dp(3), MATCH))
        val inner = vbox()
        rows.forEach { inner.addView(it, lp()) }
        frame.addView(inner, LinearLayout.LayoutParams(0, WRAP, 1f))
        return frame
    }

    private fun folderLp(): LinearLayout.LayoutParams {
        val l = lp(top = 2)
        l.leftMargin = dp(12)
        l.rightMargin = dp(12)
        l.bottomMargin = dp(6)
        return l
    }

    private fun settingsPage(): View {
        val box = pageBox()
        box.addView(title(tr("nav_settings")), lp())
        val premium = Premium.isPremium(this)

        if (!premium) box.addView(premiumBar(), lp(top = 16))
        val items = ArrayList<View>()
        if (premium) items.add(infoRow(VIcon.CROWN, tr("premium_row"), tr("premium_on")) { openPaywall() })

        items.add(miniHeader(tr("sec_general")))
        items.addAll(
            listOf(
                infoRow(VIcon.GLOBE, tr("lang"), if (Tx.am) "አማርኛ" else "English") {
                    val names = arrayOf<CharSequence>("English", "አማርኛ")
                    AlertDialog.Builder(this)
                        .setTitle(tr("lang"))
                        .setSingleChoiceItems(names, if (Tx.am) 1 else 0) { d, which ->
                            d.dismiss()
                            setLang(if (which == 1) "am" else "en")
                        }
                        .setNegativeButton(tr("cancel"), null)
                        .show()
                },
                expandRow(VIcon.INFO, if (Tx.am) "አጠቃቀም" else "How to use", "", howToText())
            )
        )

        items.add(miniHeader(tr("sec_input")))
        items.add(inputFolder())

        items.add(miniHeader(tr("sec_data")))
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
        about.add(expandRow(VIcon.INFO, if (Tx.am) "ስለ እኛ" else "About us", "", "Just as 8 bits form a byte—the building block of digital data—8 syllabic forms shape the Ge'ez script, turning every consonant into complete, expressive language. Powered by open-source Hunspell Libraries, FidelByte brings those two worlds together at your fingertips."))
        if (Premium.isDebuggable(this) && premium) {
            about.add(infoRow(VIcon.RESET, tr("reset_prem_test"), "") {
                Premium.setPremium(this, false)
                render(true)
            })
        }
        items.add(miniHeader(tr("sec_about")))
        items.addAll(about)
        box.addView(settingsCard(items), lp(top = 12))
        val ver = txt("FidelByte v" + versionName(), 12f, TXT2)
        ver.gravity = Gravity.CENTER
        box.addView(ver, lp(top = 24))
        return box
    }

    /** The "Input" folder: tap to open or close. */
    private fun inputFolder(): View {
        val c = vbox()
        val head = rowBox()
        head.addView(VIcon(this, VIcon.KEYBOARD, TXT), LinearLayout.LayoutParams(dp(22), dp(22)))
        val col = vbox()
        col.setPadding(dp(14), 0, dp(8), 0)
        col.addView(txt(tr("input_folder"), 15f, TXT, true))
        col.addView(txt(tr("input_folder_sub"), 12f, TXT2), lp(top = 1))
        head.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        val chev = txt("›", 20f, TXT2, true)
        chev.rotation = if (inputOpen) 90f else 0f
        head.addView(chev)
        head.setOnClickListener { inputOpen = !inputOpen; render(true) }
        c.addView(head, lp())
        if (inputOpen) {
            val rows = listOf(
                toggleRow(tr("caps"), tr("caps_sub"), "caps"),
                toggleRow(tr("dsp"), tr("dsp_sub"), "dsp"),
                heightRow(),
                toggleRow(tr("vib"), tr("vib_sub"), "vib"),
                toggleRow(tr("sound"), tr("sound_sub"), "sound"),
                soonRow(tr("voice_key"))
            )
            c.addView(subFolder(rows), folderLp())
        }
        return c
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
        col.addView(txt(title, 15f, TXT, true))
        if (value.isNotEmpty() && !chip) col.addView(txt(value, 12f, GOLD), lp(top = 1))
        row.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        if (chip) {
            val c = txt(value, 12f, GOLD)
            c.setPadding(dp(10), dp(4), dp(10), dp(4))
            c.background = rr((GOLD and 0x00FFFFFF) or (36 shl 24), 6, 1, (GOLD and 0x00FFFFFF) or (90 shl 24))
            val cl = LinearLayout.LayoutParams(WRAP, WRAP)
            cl.rightMargin = dp(10)
            row.addView(c, cl)
        }
        row.addView(txt("›", 20f, TXT2, true))
        row.setOnClickListener { click() }
        return row
    }

    private fun toggleRow(title: String, sub: String, key: String): View {
        val row = rowBox()
        val col = vbox()
        col.addView(txt(title, 16f, TXT, true))
        col.addView(txt(sub, 13f, TXT2), lp(top = 2))
        row.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        val sw = Switch(this)
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        sw.thumbTintList = ColorStateList(states, intArrayOf(GOLD, TXT2))
        sw.trackTintList = ColorStateList(states, intArrayOf(Color.argb(110, 255, 196, 38), (TXT and 0x00FFFFFF) or (70 shl 24)))
        sw.isChecked = fb.getBoolean(key, true)
        sw.setOnCheckedChangeListener { _, v -> fb.edit().putBoolean(key, v).apply() }
        row.addView(sw)
        row.setOnClickListener { sw.toggle() }
        return row
    }

    /** A row for a feature that is not built yet. */
    private fun soonRow(title: String): View {
        val row = rowBox()
        val t = txt(title, 16f, TXT, true)
        t.alpha = 0.6f
        row.addView(t, LinearLayout.LayoutParams(0, WRAP, 1f))
        val pill = txt(tr("soon").uppercase(Locale.getDefault()), 10f, NAVY9, true)
        pill.background = rr(GOLD, 8)
        pill.setPadding(dp(8), dp(3), dp(8), dp(3))
        row.addView(pill)
        row.setOnClickListener { toast(tr("soon")) }
        return row
    }

    private fun heightRow(): View {
        val row = rowBox()
        val col = vbox()
        col.addView(txt(tr("key_height"), 16f, TXT, true))
        col.addView(txt(tr("key_height_sub"), 13f, TXT2), lp(top = 2))
        row.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        val cur = fb.getInt("kh", 50)
        for (d in intArrayOf(-2, 2)) {
            val b = txt(if (d < 0) "−" else "+", 22f, TXT, true)
            b.gravity = Gravity.CENTER
            b.background = rr(N7, 12)
            b.setOnClickListener {
                fb.edit().putInt("kh", (fb.getInt("kh", 50) + d).coerceIn(42, 64)).apply()
                render(true)
            }
            val p = LinearLayout.LayoutParams(dp(44), dp(40))
            p.leftMargin = dp(6)
            if (d > 0) {
                val v = txt("$cur", 15f, GOLD, true)
                v.gravity = Gravity.CENTER
                row.addView(v, LinearLayout.LayoutParams(dp(36), WRAP))
            }
            row.addView(b, p)
        }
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
            box.addView(planCard(Premium.THREE_YEARS, tr("plan_three_years"), tr("per_three_years"), null), lp(top = 10))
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
