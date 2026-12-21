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
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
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
 * FidelByte dashboard: Home / Input / Themes / Settings + Premium screen.
 * Plain Android views only (no extra libraries). Navy + gold, crimson hero to match the icon.
 * Controls the keyboard through the same "fb" SharedPreferences the keyboard service reads.
 */
class SetupActivity : Activity() {

    // ---- palette ----
    private val NAVY9 = FbColors.Navy900.toInt()
    private val N8 = FbColors.Navy800.toInt()
    private val N7 = FbColors.Navy700.toInt()
    private val N6 = FbColors.Navy600.toInt()
    private val GOLD = FbColors.Gold500.toInt()
    private val GOLD6 = FbColors.Gold600.toInt()
    private val TXT = FbColors.TextPrimary.toInt()
    private val TXT2 = FbColors.TextSecondary.toInt()
    private val CRIMSON = 0xFFF04856.toInt()
    private val MAROON = 0xFF5A0A22.toInt()

    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var fb: SharedPreferences   // keyboard settings (same file the keyboard reads)
    private lateinit var app: SharedPreferences  // dashboard-only settings
    private lateinit var content: FrameLayout
    private lateinit var nav: LinearLayout
    private var scroll: ScrollView? = null

    private var tab = 0
    private var paywall = false
    private var plan = Premium.YEARLY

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
            window.navigationBarColor = NAVY9
        } catch (e: Exception) { }

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(NAVY9)

        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(MATCH, 0, 1f))

        nav = LinearLayout(this)
        nav.orientation = LinearLayout.HORIZONTAL
        nav.setBackgroundColor(N8)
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

    // ------------------------------------------------------------------ render + nav

    private fun render(keepScroll: Boolean) {
        val y = if (keepScroll) (scroll?.scrollY ?: 0) else 0
        content.removeAllViews()
        nav.visibility = if (paywall) View.GONE else View.VISIBLE
        val page: View = when {
            paywall -> paywallPage()
            tab == 0 -> homePage()
            tab == 1 -> inputPage()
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
        val items = listOf("🏠" to "nav_home", "⌨️" to "nav_input", "🎨" to "nav_themes", "⚙️" to "nav_settings")
        items.forEachIndexed { i, item ->
            val sel = tab == i
            val b = vbox()
            b.gravity = Gravity.CENTER
            b.setPadding(0, dp(8), 0, dp(8))
            if (sel) b.background = rr(Color.argb(45, 255, 196, 38), 16)
            val ic = TextView(this)
            ic.text = item.first
            ic.textSize = 20f
            ic.gravity = Gravity.CENTER
            b.addView(ic)
            val lb = txt(tr(item.second), 11f, if (sel) GOLD else TXT2, sel)
            lb.gravity = Gravity.CENTER
            b.addView(lb)
            b.setOnClickListener { tab = i; render(false) }
            val p = LinearLayout.LayoutParams(0, WRAP, 1f)
            p.setMargins(dp(6), dp(6), dp(6), dp(6))
            nav.addView(b, p)
        }
    }

    // ------------------------------------------------------------------ HOME

    private fun homePage(): View {
        val box = pageBox()
        val enabled = imeEnabled()
        val selected = imeSelected()
        val ready = enabled && selected

        // header: name, language chip, crown
        val head = hbox()
        head.addView(txt("FidelByte", 26f, TXT, true), LinearLayout.LayoutParams(0, WRAP, 1f))
        val lang = txt(if (Tx.am) "EN" else "አማ", 13f, GOLD, true)
        lang.gravity = Gravity.CENTER
        lang.background = rr(N8, 14, 1, N7)
        lang.setPadding(dp(12), dp(8), dp(12), dp(8))
        lang.setOnClickListener { setLang(if (Tx.am) "en" else "am") }
        head.addView(lang)
        val crown = TextView(this)
        crown.text = "👑"
        crown.textSize = 20f
        crown.gravity = Gravity.CENTER
        crown.background = rr(if (Premium.isPremium(this)) GOLD6 else N8, 14, 1, N7)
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
        val swp = lp(WRAP, WRAP, 14)
        left.addView(sw, swp)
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

        // setup status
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
            val c = cardBox()
            c.addView(txt(tr("setup_title"), 17f, TXT, true))
            c.addView(stepRow(1, tr("step1"), tr("step1_sub"), enabled) { openEnable() }, lp(top = 12))
            c.addView(stepRow(2, tr("step2"), tr("step2_sub"), selected) { openPicker() }, lp(top = 10))
            box.addView(c, lp(top = 14))
        }

        // premium banner
        if (!Premium.isPremium(this)) {
            val pb = hbox()
            val pg = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(GOLD, GOLD6))
            pg.cornerRadius = dp(20).toFloat()
            pb.background = pg
            pb.setPadding(dp(18), dp(16), dp(18), dp(16))
            pb.addView(txt("👑", 26f))
            val col = vbox()
            col.setPadding(dp(14), 0, 0, 0)
            col.addView(txt(tr("go_premium"), 17f, NAVY9, true))
            col.addView(txt(tr("go_premium_sub"), 13f, NAVY9))
            pb.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
            pb.addView(txt("›", 26f, NAVY9, true))
            pb.setOnClickListener { openPaywall() }
            box.addView(pb, lp(top = 14))
        }

        // stats
        box.addView(section(tr("your_kb")), lp(top = 22))
        val stats = hbox()
        stats.weightSum = 3f
        val data = listOf(
            tr("stat_theme") to currentTheme(),
            tr("stat_words") to wordsLearned().toString(),
            tr("stat_height") to fb.getInt("kh", 50).toString() + " dp"
        )
        data.forEachIndexed { i, d ->
            val c = cardBox(12)
            c.addView(txt(d.first, 11f, TXT2))
            val v = txt(d.second, 15f, GOLD, true)
            v.maxLines = 2
            c.addView(v, lp(top = 4))
            val p = LinearLayout.LayoutParams(0, WRAP, 1f)
            if (i > 0) p.leftMargin = dp(8)
            stats.addView(c, p)
        }
        box.addView(stats, lp(top = 8))

        // live test
        box.addView(section(tr("test_title")), lp(top = 22))
        val et = EditText(this)
        et.hint = tr("test_hint")
        et.setHintTextColor(TXT2)
        et.setTextColor(TXT)
        et.textSize = 17f
        et.gravity = Gravity.TOP or Gravity.START
        et.minLines = 4
        et.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        et.background = rr(N8, 18, 1, N7)
        et.setPadding(dp(16), dp(14), dp(16), dp(14))
        box.addView(et, lp(top = 8))
        val clear = txt(tr("clear"), 14f, TXT, true)
        clear.gravity = Gravity.CENTER
        clear.background = rr(N7, 14)
        clear.setPadding(dp(22), dp(10), dp(22), dp(10))
        clear.setOnClickListener { et.setText("") }
        val cl = lp(WRAP, WRAP, 10)
        cl.gravity = Gravity.END
        box.addView(clear, cl)
        return box
    }

    private fun stepRow(n: Int, title: String, sub: String, done: Boolean, click: () -> Unit): View {
        val row = hbox()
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

    // ------------------------------------------------------------------ INPUT

    private fun inputPage(): View {
        val box = pageBox()
        box.addView(title(tr("input_title")), lp())

        box.addView(section(tr("sec_feedback")), lp(top = 20))
        box.addView(toggleRow(tr("vib"), tr("vib_sub"), "vib"), lp(top = 8))
        box.addView(toggleRow(tr("sound"), tr("sound_sub"), "sound"), lp(top = 10))

        box.addView(section(tr("sec_typing")), lp(top = 22))
        box.addView(toggleRow(tr("caps"), tr("caps_sub"), "caps"), lp(top = 8))
        box.addView(toggleRow(tr("dsp"), tr("dsp_sub"), "dsp"), lp(top = 10))
        box.addView(heightRow(), lp(top = 10))

        box.addView(section(tr("sec_layout")), lp(top = 22))
        box.addView(modeSegment(), lp(top = 8))

        box.addView(section(tr("sec_fonts")), lp(top = 22))
        box.addView(fontRow(tr("font_am"), "fam", FontCat.AM, "am_noto_sans"), lp(top = 8))
        box.addView(fontRow(tr("font_en"), "fen", FontCat.EN, "en_inter"), lp(top = 10))
        return box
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
                (if (!premium && list[i].id !in Premium.FREE_FONTS) "👑  " else "") + list[i].name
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

    // ------------------------------------------------------------------ THEMES

    private fun themesPage(): View {
        val box = pageBox()
        box.addView(title(tr("themes_title"), tr("themes_sub")), lp())
        val premium = Premium.isPremium(this)
        val cur = currentTheme()
        val themes = D.TH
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
        return box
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
        nameRow.addView(txt(t[0], 13f, TXT, true), LinearLayout.LayoutParams(0, WRAP, 1f))
        if (selected) nameRow.addView(txt("✓", 15f, GOLD, true))
        else if (locked) nameRow.addView(txt("👑", 13f))
        box.addView(nameRow, lp(top = 8))
        return box
    }

    // ------------------------------------------------------------------ SETTINGS

    private fun settingsPage(): View {
        val box = pageBox()
        box.addView(title(tr("settings_title")), lp())
        val premium = Premium.isPremium(this)

        box.addView(section(tr("sec_general")), lp(top = 20))
        box.addView(
            infoRow("🌐", tr("lang"), if (Tx.am) "አማርኛ" else "English") {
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
        box.addView(
            infoRow("👑", tr("premium_row"), if (premium) tr("premium_on") else tr("premium_off")) { openPaywall() },
            lp(top = 10)
        )

        box.addView(section(tr("sec_data")), lp(top = 22))
        box.addView(
            infoRow("📖", tr("dict_clear"), String.format(tr("words_n"), wordsLearned())) {
                confirm(tr("sure")) {
                    fb.edit().remove("learn").putLong("rev", now()).apply()
                    toast(tr("done"))
                    render(true)
                }
            }, lp(top = 8)
        )
        box.addView(
            infoRow("↺", tr("reset"), tr("reset_sub")) {
                confirm(tr("sure")) {
                    fb.edit().clear().putLong("rev", now()).apply()
                    toast(tr("done"))
                    render(true)
                }
            }, lp(top = 10)
        )

        box.addView(section(tr("sec_about")), lp(top = 22))
        box.addView(
            infoRow("↗", tr("share"), "") {
                val i = Intent(Intent.ACTION_SEND)
                i.type = "text/plain"
                i.putExtra(Intent.EXTRA_TEXT, tr("share_text"))
                try { startActivity(Intent.createChooser(i, null)) } catch (e: Exception) { }
            }, lp(top = 8)
        )
        box.addView(infoRow("ℹ", tr("version"), versionName()) { }, lp(top = 10))
        if (Premium.isDebuggable(this) && premium) {
            box.addView(
                infoRow("🧪", tr("reset_prem_test"), "") {
                    Premium.setPremium(this, false)
                    render(true)
                }, lp(top = 10)
            )
        }
        return box
    }

    @Suppress("DEPRECATION")
    private fun versionName(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: ""
    } catch (e: Exception) { "" }

    private fun infoRow(icon: String, title: String, value: String, click: () -> Unit): View {
        val row = hbox()
        row.background = rr(N8, 20, 1, N7)
        row.setPadding(dp(16), dp(14), dp(16), dp(14))
        val ic = TextView(this)
        ic.text = icon
        ic.textSize = 20f
        ic.gravity = Gravity.CENTER
        row.addView(ic, LinearLayout.LayoutParams(dp(32), WRAP))
        val col = vbox()
        col.setPadding(dp(12), 0, dp(8), 0)
        col.addView(txt(title, 16f, TXT, true))
        if (value.isNotEmpty()) col.addView(txt(value, 13f, GOLD), lp(top = 2))
        row.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        row.addView(txt("›", 24f, TXT2, true))
        row.setOnClickListener { click() }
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

        val crown = TextView(this)
        crown.text = "👑"
        crown.textSize = 52f
        crown.gravity = Gravity.CENTER
        box.addView(crown, lp(top = 4))
        val h = txt(if (premium) tr("you_prem") else tr("prem_title"), 26f, GOLD, true)
        h.gravity = Gravity.CENTER
        box.addView(h, lp(top = 6))
        val s = txt(if (premium) tr("thanks") else tr("prem_sub"), 15f, TXT2)
        s.gravity = Gravity.CENTER
        box.addView(s, lp(top = 6))

        val perks = cardBox(18)
        for (k in listOf("b1", "b2", "b3", "b4")) {
            val r = hbox()
            r.addView(txt("✓", 17f, GOLD, true), LinearLayout.LayoutParams(dp(28), WRAP))
            r.addView(txt(tr(k), 15f, TXT), LinearLayout.LayoutParams(0, WRAP, 1f))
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
