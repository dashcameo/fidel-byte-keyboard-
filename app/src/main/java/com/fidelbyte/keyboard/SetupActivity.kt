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
    private val N8 = FbColors.Navy800.toInt()
    private val N7 = FbColors.Navy700.toInt()
    private val GOLD = FbColors.Gold500.toInt()
    private val GOLD6 = FbColors.Gold600.toInt()
    private val TXT = FbColors.TextPrimary.toInt()
    private val TXT2 = FbColors.TextSecondary.toInt()
    private val CRIMSON = 0xFFF04856.toInt()
    private val MAROON = 0xFF5A0A22.toInt()
    private val NAVBAR = 0xFF070C14.toInt()

    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var fb: SharedPreferences   // keyboard settings (same file the keyboard reads)
    private lateinit var app: SharedPreferences  // dashboard-only settings
    private lateinit var content: FrameLayout
    private lateinit var nav: LinearLayout
    private var scroll: ScrollView? = null

    private var tab = 0            // 0 Home, 1 Test, 2 Themes, 3 Settings
    private var paywall = false
    private var plan = Premium.YEARLY
    private var testText = ""

    // ------------------------------------------------------------------ lifecycle

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try { requestWindowFeature(Window.FEATURE_NO_TITLE) } catch (e: Exception) { }
        try { actionBar?.hide() } catch (e: Exception) { }

        fb = getSharedPreferences("fb", MODE_PRIVATE)
        app = getSharedPreferences("app", MODE_PRIVATE)
        val saved = app.getString("lang", null)
        Tx.am = if (saved != null) saved == "am" else Locale.getDefault().language == "am"

        try {
            window.statusBarColor = NAVY9
            window.navigationBarColor = NAVBAR
        } catch (e: Exception) { }

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(NAVY9)

        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(MATCH, 0, 1f))

        nav = LinearLayout(this)
        nav.orientation = LinearLayout.HORIZONTAL
        nav.setBackgroundColor(NAVBAR)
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

    /** Round badge with a vector icon in the middle. */
    private fun iconCircle(kind: Int, d: Int, fill: Int, tint: Int): View {
        val c = FrameLayout(this)
        c.background = rr(fill, d / 2)
        val size = dp(d * 55 / 100)
        c.addView(VIcon(this, kind, tint), FrameLayout.LayoutParams(size, size, Gravity.CENTER))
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
        val l = ArrayList<List<String>>(D.TH)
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

    private fun showPrivacy() {
        if (AppLinks.PRIVACY_URL.isNotEmpty()) {
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppLinks.PRIVACY_URL))) } catch (e: Exception) { }
        } else {
            AlertDialog.Builder(this)
                .setTitle(tr("privacy"))
                .setMessage(tr("privacy_text"))
                .setPositiveButton(tr("close"), null)
                .show()
        }
    }

    private fun showAbout() {
        AlertDialog.Builder(this)
            .setTitle("FidelByte")
            .setMessage(tr("about_text") + "\n\n" + tr("version") + " " + versionName())
            .setPositiveButton(tr("close"), null)
            .show()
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
            VIcon.GEAR to "nav_settings"
        )
        items.forEachIndexed { i, item ->
            val sel = tab == i
            val ink = if (sel) Color.BLACK else Color.argb(215, 255, 255, 255)
            val b = vbox()
            b.gravity = Gravity.CENTER
            b.setPadding(0, dp(9), 0, dp(8))
            if (sel) b.background = rr(Color.WHITE, 18)
            val ic = VIcon(this, item.first, ink, 2f)
            val icp = LinearLayout.LayoutParams(dp(24), dp(24))
            icp.gravity = Gravity.CENTER_HORIZONTAL
            b.addView(ic, icp)
            val lb = txt(tr(item.second), 11f, ink, sel)
            lb.gravity = Gravity.CENTER
            b.addView(lb, lp(top = 3))
            b.setOnClickListener { tab = i; render(false) }
            val p = LinearLayout.LayoutParams(0, WRAP, 1f)
            p.setMargins(dp(6), dp(8), dp(6), dp(8))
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

        // set up: two equal cards, or one "ready" bar
        if (ready) {
            val ok = hbox()
            ok.background = rr(N8, 18, 1, N7)
            ok.setPadding(dp(16), dp(14), dp(16), dp(14))
            ok.addView(txt("✓", 20f, GOLD, true))
            val t = txt(tr("ready"), 15f, TXT)
            t.setPadding(dp(12), 0, 0, 0)
            ok.addView(t)
            box.addView(ok, lp(top = 14))
        } else {
            box.addView(section(tr("setup_title")), lp(top = 20))
            box.addView(
                pair(
                    stepCard(1, tr("step1"), tr("step1_sub"), enabled) { openEnable() },
                    stepCard(2, tr("step2"), tr("step2_sub"), selected) { openPicker() }
                ), lp(top = 8)
            )
        }

        // quick actions: 2 x 2 grid
        box.addView(section(tr("quick")), lp(top = 22))
        box.addView(
            pair(
                tile(VIcon.PENCIL, tr("nav_test"), tr("tile_test_sub"), false) { tab = 1; render(false) },
                tile(VIcon.PALETTE, tr("nav_themes"), currentTheme(), false) { tab = 2; render(false) }
            ), lp(top = 8)
        )
        box.addView(
            pair(
                tile(VIcon.BOOK, tr("dict_clear"), String.format(tr("words_n"), wordsLearned()), false) { tab = 3; render(false) },
                tile(
                    VIcon.CROWN, tr("premium_row"),
                    if (premium) tr("premium_on") else tr("premium_off"),
                    !premium
                ) { openPaywall() }
            ), lp(top = 12)
        )
        return box
    }

    private fun stepCard(n: Int, title: String, sub: String, done: Boolean, click: () -> Unit): View {
        val c = cardBox(14)
        val top = hbox()
        val badge = txt(if (done) "✓" else n.toString(), 15f, if (done) NAVY9 else GOLD, true)
        badge.gravity = Gravity.CENTER
        badge.background = rr(if (done) GOLD else N7, 16)
        top.addView(badge, LinearLayout.LayoutParams(dp(32), dp(32)))
        c.addView(top, lp())
        c.addView(txt(title, 15f, TXT, true), lp(top = 12))
        val s = txt(sub, 12f, TXT2)
        s.minLines = 2
        c.addView(s, lp(top = 2))
        val spacer = View(this)
        c.addView(spacer, LinearLayout.LayoutParams(1, 0, 1f))
        val b = txt(if (done) tr("done") else tr("open"), 13f, if (done) TXT2 else NAVY9, true)
        b.gravity = Gravity.CENTER
        b.background = rr(if (done) N7 else GOLD, 12)
        b.setPadding(dp(12), dp(9), dp(12), dp(9))
        if (!done) b.setOnClickListener { click() }
        c.addView(b, lp(top = 12))
        return c
    }

    private fun tile(kind: Int, title: String, sub: String, gold: Boolean, click: () -> Unit): View {
        val c = vbox()
        if (gold) {
            val g = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(GOLD, GOLD6))
            g.cornerRadius = dp(20).toFloat()
            c.background = g
        } else {
            c.background = rr(N8, 20, 1, N7)
        }
        c.setPadding(dp(16), dp(16), dp(16), dp(16))
        val ic = if (gold) iconCircle(kind, 44, Color.argb(45, 0, 0, 0), NAVY9) else iconCircle(kind, 44, N7, Color.WHITE)
        c.addView(ic, LinearLayout.LayoutParams(dp(44), dp(44)))
        val t = txt(title, 16f, if (gold) NAVY9 else TXT, true)
        t.maxLines = 2
        c.addView(t, lp(top = 12))
        val s = txt(sub, 12f, if (gold) NAVY9 else TXT2)
        s.maxLines = 2
        c.addView(s, lp(top = 2))
        c.setOnClickListener { click() }
        return c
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
        val ethio = all.filter { it[0] in EthioThemes.NAMES }
        val classic = all.filter { it[0] !in EthioThemes.NAMES }
        box.addView(title(tr("themes_title"), String.format(tr("themes_n"), all.size) + " · " + tr("themes_sub")), lp())

        if (ethio.isNotEmpty()) {
            box.addView(section(tr("sec_ethio")), lp(top = 20))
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
                p.setMargins(dp(if (k == 0) 0 else 6), 0, dp(if (k == 0) 6 else 0), 0)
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
            box.addView(row, lp(top = 12))
            i += 2
        }
    }

    private fun themeCard(t: List<String>, selected: Boolean, locked: Boolean): View {
        val bg = Color.parseColor(t[1])
        val key = Color.parseColor(t[2])
        val tx = Color.parseColor(t[3])
        val acc = Color.parseColor(t[4])
        val box = vbox()
        box.background = rr(N8, 18, if (selected) 2 else 1, if (selected) GOLD else N7)
        box.setPadding(dp(8), dp(8), dp(8), dp(10))

        val prev = vbox()
        prev.background = rr(bg, 12)
        prev.setPadding(dp(6), dp(8), dp(6), dp(8))
        for (r in 0..1) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            for (k in 0..4) {
                val v = View(this)
                v.background = rr(if (r == 1 && k == 4) acc else key, 4)
                val p = LinearLayout.LayoutParams(0, dp(18), 1f)
                p.setMargins(dp(2), dp(2), dp(2), dp(2))
                row.addView(v, p)
            }
            prev.addView(row, lp())
        }
        val sample = txt("ሰላም Aa", 12f, tx, true)
        sample.gravity = Gravity.CENTER
        prev.addView(sample, lp(top = 4))
        box.addView(prev, lp())

        val nameRow = hbox()
        val nm = txt(t[0], 13f, TXT, true)
        nm.maxLines = 2
        nameRow.addView(nm, LinearLayout.LayoutParams(0, WRAP, 1f))
        if (selected) {
            nameRow.addView(txt("✓", 15f, GOLD, true))
        } else if (locked) {
            nameRow.addView(VIcon(this, VIcon.CROWN, GOLD), LinearLayout.LayoutParams(dp(18), dp(18)))
        }
        box.addView(nameRow, lp(top = 8))
        return box
    }

    // ------------------------------------------------------------------ SETTINGS

    private fun settingsPage(): View {
        val box = pageBox()
        box.addView(title(tr("nav_settings")), lp())
        val premium = Premium.isPremium(this)

        // premium banner / status
        if (!premium) {
            val pb = hbox()
            val pg = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(GOLD, GOLD6))
            pg.cornerRadius = dp(20).toFloat()
            pb.background = pg
            pb.setPadding(dp(18), dp(16), dp(18), dp(16))
            pb.addView(iconCircle(VIcon.CROWN, 44, Color.argb(45, 0, 0, 0), NAVY9), LinearLayout.LayoutParams(dp(44), dp(44)))
            val col = vbox()
            col.setPadding(dp(14), 0, 0, 0)
            col.addView(txt(tr("go_premium"), 17f, NAVY9, true))
            col.addView(txt(tr("go_premium_sub"), 13f, NAVY9))
            pb.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
            pb.addView(txt("›", 26f, NAVY9, true))
            pb.setOnClickListener { openPaywall() }
            box.addView(pb, lp(top = 16))
        } else {
            box.addView(infoRow(VIcon.CROWN, tr("premium_row"), tr("premium_on")) { openPaywall() }, lp(top = 16))
        }

        // general
        box.addView(section(tr("sec_general")), lp(top = 22))
        box.addView(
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
            }, lp(top = 8)
        )

        // input
        box.addView(section(tr("sec_input")), lp(top = 22))
        box.addView(toggleRow(tr("caps"), tr("caps_sub"), "caps"), lp(top = 8))
        box.addView(toggleRow(tr("dsp"), tr("dsp_sub"), "dsp"), lp(top = 10))
        box.addView(heightRow(), lp(top = 10))

        box.addView(section(tr("sec_layout")), lp(top = 22))
        box.addView(modeSegment(), lp(top = 8))

        box.addView(section(tr("sec_fonts")), lp(top = 22))
        box.addView(fontRow(tr("font_am"), "fam", FontCat.AM, "am_noto_sans"), lp(top = 8))
        box.addView(fontRow(tr("font_en"), "fen", FontCat.EN, "en_inter"), lp(top = 10))

        // feedback
        box.addView(section(tr("sec_feedback")), lp(top = 22))
        box.addView(toggleRow(tr("vib"), tr("vib_sub"), "vib"), lp(top = 8))
        box.addView(toggleRow(tr("sound"), tr("sound_sub"), "sound"), lp(top = 10))

        // data
        box.addView(section(tr("sec_data")), lp(top = 22))
        box.addView(
            infoRow(VIcon.TRASH, tr("dict_clear"), String.format(tr("words_n"), wordsLearned())) {
                confirm(tr("sure")) {
                    fb.edit().remove("learn").putLong("rev", now()).apply()
                    toast(tr("done"))
                    render(true)
                }
            }, lp(top = 8)
        )
        box.addView(
            infoRow(VIcon.RESET, tr("reset"), tr("reset_sub")) {
                confirm(tr("sure")) {
                    fb.edit().clear().putLong("rev", now()).apply()
                    toast(tr("done"))
                    render(true)
                }
            }, lp(top = 10)
        )

        // about
        box.addView(section(tr("sec_about")), lp(top = 22))
        box.addView(
            infoRow(VIcon.SHARE, tr("share"), "") {
                val i = Intent(Intent.ACTION_SEND)
                i.type = "text/plain"
                i.putExtra(Intent.EXTRA_TEXT, tr("share_text"))
                try { startActivity(Intent.createChooser(i, null)) } catch (e: Exception) { }
            }, lp(top = 8)
        )
        box.addView(infoRow(VIcon.STAR, tr("rate"), tr("rate_sub")) { rateUs() }, lp(top = 10))
        box.addView(infoRow(VIcon.SHIELD, tr("privacy"), "") { showPrivacy() }, lp(top = 10))
        box.addView(infoRow(VIcon.INFO, tr("about"), tr("about_sub")) { showAbout() }, lp(top = 10))
        box.addView(infoRow(VIcon.INFO, tr("version"), versionName()) { }, lp(top = 10))
        if (Premium.isDebuggable(this) && premium) {
            box.addView(
                infoRow(VIcon.RESET, tr("reset_prem_test"), "") {
                    Premium.setPremium(this, false)
                    render(true)
                }, lp(top = 10)
            )
        }
        return box
    }

    private fun infoRow(kind: Int, title: String, value: String, click: () -> Unit): View {
        val row = hbox()
        row.background = rr(N8, 20, 1, N7)
        row.setPadding(dp(16), dp(14), dp(16), dp(14))
        row.addView(VIcon(this, kind, Color.WHITE), LinearLayout.LayoutParams(dp(24), dp(24)))
        val col = vbox()
        col.setPadding(dp(14), 0, dp(8), 0)
        col.addView(txt(title, 16f, TXT, true))
        if (value.isNotEmpty()) col.addView(txt(value, 13f, GOLD), lp(top = 2))
        row.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        row.addView(txt("›", 24f, TXT2, true))
        row.setOnClickListener { click() }
        return row
    }

    private fun toggleRow(title: String, sub: String, key: String): View {
        val row = hbox()
        row.background = rr(N8, 20, 1, N7)
        row.setPadding(dp(16), dp(14), dp(16), dp(14))
        val col = vbox()
        col.addView(txt(title, 16f, TXT, true))
        col.addView(txt(sub, 13f, TXT2), lp(top = 2))
        row.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        val sw = Switch(this)
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        sw.thumbTintList = ColorStateList(states, intArrayOf(GOLD, TXT2))
        sw.trackTintList = ColorStateList(states, intArrayOf(Color.argb(110, 255, 196, 38), Color.argb(60, 255, 255, 255)))
        sw.isChecked = fb.getBoolean(key, true)
        sw.setOnCheckedChangeListener { _, v -> fb.edit().putBoolean(key, v).apply() }
        row.addView(sw)
        row.setOnClickListener { sw.toggle() }
        return row
    }

    private fun heightRow(): View {
        val row = hbox()
        row.background = rr(N8, 20, 1, N7)
        row.setPadding(dp(16), dp(12), dp(12), dp(12))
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

    private fun modeSegment(): View {
        val cur = fb.getString("mode", "sadis") ?: "sadis"
        val seg = hbox()
        seg.background = rr(N8, 20, 1, N7)
        seg.setPadding(dp(6), dp(6), dp(6), dp(6))
        val opts = listOf(
            Triple("sadis", tr("mode_sadis"), tr("mode_sadis_sub")),
            Triple("base", tr("mode_base"), tr("mode_base_sub"))
        )
        opts.forEachIndexed { i, o ->
            val sel = cur == o.first
            val b = vbox()
            b.gravity = Gravity.CENTER
            b.setPadding(dp(8), dp(12), dp(8), dp(12))
            if (sel) b.background = rr(GOLD, 15)
            val t1 = txt(o.second, 18f, if (sel) NAVY9 else TXT, true)
            t1.gravity = Gravity.CENTER
            val t2 = txt(o.third, 12f, if (sel) NAVY9 else TXT2)
            t2.gravity = Gravity.CENTER
            b.addView(t1)
            b.addView(t2)
            b.setOnClickListener {
                fb.edit().putString("mode", o.first).apply()
                render(true)
            }
            val p = LinearLayout.LayoutParams(0, WRAP, 1f)
            if (i > 0) p.leftMargin = dp(6)
            seg.addView(b, p)
        }
        return seg
    }

    private fun fontRow(title: String, prefKey: String, list: List<FontOpt>, defId: String): View {
        val curId = fb.getString(prefKey, null) ?: defId
        val cur = list.firstOrNull { it.id == curId } ?: list.first()
        val row = hbox()
        row.background = rr(N8, 20, 1, N7)
        row.setPadding(dp(16), dp(14), dp(16), dp(14))
        val col = vbox()
        col.addView(txt(title, 16f, TXT, true))
        col.addView(txt(cur.name, 13f, GOLD), lp(top = 2))
        row.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        row.addView(txt("›", 24f, TXT2, true))
        row.setOnClickListener {
            val premium = Premium.isPremium(this)
            val names = Array<CharSequence>(list.size) { i ->
                (if (!premium && list[i].id !in Premium.FREE_FONTS) "🔒  " else "") + list[i].name
            }
            AlertDialog.Builder(this)
                .setTitle(title)
                .setSingleChoiceItems(names, list.indexOf(cur)) { d, which ->
                    val o = list[which]
                    d.dismiss()
                    if (!premium && o.id !in Premium.FREE_FONTS) {
                        openPaywall()
                    } else {
                        fb.edit().putString(prefKey, o.id).apply()
                        render(true)
                    }
                }
                .setNegativeButton(tr("cancel"), null)
                .show()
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

        val crownWrap = FrameLayout(this)
        crownWrap.addView(VIcon(this, VIcon.CROWN, GOLD, 1.6f), FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER))
        box.addView(crownWrap, lp(top = 4))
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
            box.addView(planCard(Premium.LIFETIME, tr("plan_lifetime"), tr("one_time"), null), lp(top = 10))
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
