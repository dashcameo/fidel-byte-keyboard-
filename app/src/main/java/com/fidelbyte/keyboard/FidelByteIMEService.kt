package com.fidelbyte.keyboard

import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.core.graphics.ColorUtils

class K(
    val label: String, val w: Float = 1f, val style: Int = 0, val alts: List<String> = emptyList(),
    val rep: Boolean = false, val tall: Boolean = false, val pick: ((String) -> Unit)? = null, val tap: () -> Unit
)

class FidelService : InputMethodService() {
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private lateinit var p: SharedPreferences
    private lateinit var body: LinearLayout
    private lateinit var strip: LinearLayout
    private lateinit var togBox: LinearLayout
    private val togs = ArrayList<Pair<String, TextView>>()
    private var th = D.TH[1]
    private var tf: Typeface = Typeface.DEFAULT
    private var lang = "am"
    private var layer = "abc"
    private var shift = 0
    private var auto = false
    private var rendUp = false
    private var lastBase = -1
    private var lastStr = ""
    private var eTab = 1
    private val learned = HashMap<String, Int>()
    private val h = Handler(Looper.getMainLooper())
    private var popup: PopupWindow? = null
    private var popItems = listOf<TextView>()
    private var hi = -1
    private var held = false

    // ---------- helpers ----------
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun col(i: Int) = Color.parseColor(th[i])
    private fun mix(a: Int, b: Int, t: Float) = ColorUtils.blendARGB(a, b, t)
    private fun onAcc() = if (ColorUtils.calculateLuminance(col(4)) > 0.4) Color.parseColor("#04141c") else Color.WHITE
    private fun rr(c: Int, r: Int = 10): GradientDrawable { val g = GradientDrawable(); g.setColor(c); g.cornerRadius = dp(r).toFloat(); return g }
    private fun b(k: String, d: Boolean = true) = p.getBoolean(k, d)
    private fun khDp() = p.getInt("kh", 50)
    private fun mode() = p.getString("mode", "sadis") ?: "sadis"
    private fun sh() = if (mode() == "sadis") 5 else 0
    private fun ch(base: Int) = (base + sh()).toChar().toString()
    private fun rb(c: Char) = 0x1200 + (((c.code - 0x1200) shr 3) shl 3)
    private fun up() = lang == "en" && layer == "abc" && (shift > 0 || auto)
    private fun before(n: Int): String = currentInputConnection?.getTextBeforeCursor(n, 0)?.toString() ?: ""
    private fun word(): String =
        Regex("[\u1200-\u137F]+\$|[A-Za-z’']+\$").find(before(30))?.value ?: ""

    private fun fb(v: View) {
        if (b("vib")) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (b("sound")) (getSystemService(AUDIO_SERVICE) as AudioManager).playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD)
    }

    // ---------- lifecycle ----------
    override fun onCreateInputView(): View {
        p = getSharedPreferences("fb", MODE_PRIVATE)
        learned.clear()
        (p.getString("learn", "") ?: "").split("\n").forEach {
            val a = it.split("\t"); if (a.size == 2) learned[a[0]] = a[1].toIntOrNull() ?: 1
        }
        return build()
    }

    override fun onEvaluateFullscreenMode() = false

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        layer = if (info != null && (info.inputType and android.text.InputType.TYPE_MASK_CLASS) == android.text.InputType.TYPE_CLASS_NUMBER) "num" else "abc"
        shift = 0; lastBase = -1
        if (::body.isInitialized) { render(); afterEdit() }
    }

    override fun onUpdateSelection(a: Int, b2: Int, c: Int, d: Int, e: Int, f: Int) {
        super.onUpdateSelection(a, b2, c, d, e, f)
        if (::body.isInitialized) afterEdit()
    }

    private fun build(): View {
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val tn = p.getString("theme", null) ?: if (night) "Aqua Night" else "Sky Cloud"
        th = D.TH.firstOrNull { it[0] == tn } ?: D.TH[1]
        tf = Typeface.create(p.getString("font", "sans-serif"), Typeface.NORMAL)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(col(1))
        root.setPadding(dp(4), dp(2), dp(4), dp(8))
        root.addView(toolbar())
        val hs = HorizontalScrollView(this)
        hs.isHorizontalScrollBarEnabled = false
        strip = LinearLayout(this)
        strip.gravity = Gravity.CENTER_VERTICAL
        strip.minimumHeight = dp(46)
        hs.addView(strip)
        root.addView(hs)
        body = LinearLayout(this)
        body.orientation = LinearLayout.VERTICAL
        root.addView(body)
        render(); refreshStrip()
        return root
    }

    // ---------- toolbar ----------
    private fun styleTogs() {
        togs.forEach { (m, t) ->
            val on = m == mode()
            t.setTextColor(if (on) onAcc() else col(3))
            t.background = if (on) rr(col(4), 17) else null
        }
    }

    private fun toolbar(): View {
        val r = LinearLayout(this)
        r.gravity = Gravity.CENTER_VERTICAL
        r.setPadding(dp(4), dp(4), dp(4), dp(2))
        fun ib(t: String, f: () -> Unit): TextView {
            val v = TextView(this)
            v.text = t; v.textSize = 19f; v.gravity = Gravity.CENTER; v.setTextColor(col(3)); v.background = rr(col(2), 21)
            val lp = LinearLayout.LayoutParams(dp(42), dp(42)); lp.setMargins(dp(3), 0, dp(3), 0); v.layoutParams = lp
            v.setOnClickListener { fb(it); f() }
            return v
        }
        togBox = LinearLayout(this)
        togBox.background = rr(col(2), 20)
        togBox.setPadding(dp(3), dp(3), dp(3), dp(3))
        togs.clear()
        for ((lab, m) in listOf("ሀለመ" to "base", "ሳድስ" to "sadis")) {
            val t = TextView(this)
            t.text = lab; t.textSize = 14f; t.typeface = Typeface.DEFAULT_BOLD
            t.setPadding(dp(12), dp(8), dp(12), dp(8))
            t.setOnClickListener { fb(it); p.edit().putString("mode", m).apply(); styleTogs(); render() }
            togs.add(m to t); togBox.addView(t)
        }
        styleTogs()
        r.addView(ib("☺") { emojiPanel() })
        r.addView(ib("ፎ") { fontsPanel() })
        r.addView(togBox)
        r.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        r.addView(ib("🎨") { themesPanel() })
        r.addView(ib("⚙") { settingsPanel() })
        return r
    }

    // ---------- text operations ----------
    private fun commit(s: String) {
        val w = if (s.isNotEmpty() && !s[0].isLetter()) word() else ""
        if (w.length > 1) learn(w)
        currentInputConnection?.commitText(s, 1)
        lastBase = -1
        afterEdit()
    }

    private fun commitF(s: String) {
        commit(s); lastBase = rb(s[0]); lastStr = s; refreshStrip()
    }

    private fun del() {
        val ic = currentInputConnection ?: return
        if (!ic.getSelectedText(0).isNullOrEmpty()) ic.commitText("", 1)
        else { val t = before(2); ic.deleteSurroundingText(if (t.length == 2 && Character.isLowSurrogate(t[1])) 2 else 1, 0) }
        lastBase = -1; afterEdit()
    }

    private fun space() {
        val t = before(2)
        if (b("dsp") && t.length == 2 && t[1] == ' ' && !t[0].isWhitespace() && t[0] !in ".።!?,") {
            currentInputConnection?.deleteSurroundingText(1, 0)
            commit(if (lang == "am") "። " else ". ")
        } else commit(" ")
    }

    private fun enter() {
        val ei = currentInputEditorInfo
        val a = (ei?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        if (ei != null && (ei.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0 &&
            a != EditorInfo.IME_ACTION_NONE && a != EditorInfo.IME_ACTION_UNSPECIFIED
        ) currentInputConnection?.performEditorAction(a) else commit("\n")
    }

    private fun typeCh(c: String) {
        val u = up() && layer == "abc"
        if (shift == 1) shift = 0
        commit(if (u) c.uppercase() else c)
    }

    private fun afterEdit() {
        auto = lang == "en" && b("caps") && ((currentInputConnection?.getCursorCapsMode(currentInputEditorInfo?.inputType ?: 0) ?: 0) != 0)
        if (up() != rendUp) render()
        refreshStrip()
    }

    // ---------- prediction ----------
    private fun learn(w: String) {
        if (w.length < 2) return
        learned[w] = (learned[w] ?: 0) + 1
        if (learned.size > 1500) learned.remove(learned.keys.first())
        p.edit().putString("learn", learned.entries.joinToString("\n") { it.key + "\t" + it.value }).apply()
    }

    private fun isE(c: Char) = c.code in 0x1200..0x137F

    private fun preds(): List<String> {
        val w = word()
        if (w.isEmpty()) return if (lang == "am") listOf("ሰላም", "እንዴት", "አመሰግናለሁ", "እሺ") else listOf("I", "the", "Thank", "Hello")
        val e = isE(w[0])
        val pool = learned.entries.sortedByDescending { it.value }.map { it.key }.filter { isE(it[0]) == e } + (if (e) D.AM else D.EN)
        val out = ArrayList<String>()
        for (c in pool) {
            if (out.size >= 4) break
            if (c == w || out.contains(c)) continue
            val ok = if (e) c.length >= w.length && w.indices.all { ((c[it].code - 0x1200) shr 3) == ((w[it].code - 0x1200) shr 3) }
            else c.startsWith(w, true)
            if (ok) out.add(c)
        }
        return if (!e && w[0].isUpperCase()) out.map { it.replaceFirstChar { x -> x.uppercase() } } else out
    }

    private fun chip(t: String, on: Boolean, f: () -> Unit) {
        val v = TextView(this)
        v.text = t; v.textSize = 19f; v.typeface = tf
        v.setTextColor(if (on) onAcc() else col(3))
        v.background = rr(if (on) col(4) else col(2), 12)
        v.setPadding(dp(14), dp(6), dp(14), dp(6))
        val lp = LinearLayout.LayoutParams(WRAP, WRAP); lp.setMargins(dp(3), dp(3), dp(3), dp(3)); v.layoutParams = lp
        v.setOnClickListener { fb(it); f() }
        strip.addView(v)
    }

    private fun sep() {
        val v = View(this); v.setBackgroundColor(mix(col(1), col(3), 0.3f))
        val lp = LinearLayout.LayoutParams(dp(1), dp(26)); lp.setMargins(dp(4), 0, dp(4), 0); strip.addView(v, lp)
    }

    private fun refreshStrip() {
        if (!::strip.isInitialized) return
        strip.removeAllViews()
        if (lastBase >= 0 && before(lastStr.length) != lastStr) lastBase = -1
        if (lastBase >= 0 && lang == "am") {
            val o = lastStr[0].code - lastBase
            val g = D.G.firstOrNull { lastBase in it } ?: emptyList()
            g.forEach { x -> chip((x + o).toChar().toString(), x == lastBase) { replaceLast(x, o) } }
            if (g.isNotEmpty()) sep()
            for (i in 0..6) chip((lastBase + i).toChar().toString(), i == o) { replaceLast(lastBase, i) }
            sep()
        }
        preds().forEach { w -> chip(w, false) { applyPred(w) } }
    }

    private fun replaceLast(nb: Int, o: Int) {
        val s = (nb + o).toChar().toString()
        currentInputConnection?.deleteSurroundingText(lastStr.length, 0)
        currentInputConnection?.commitText(s, 1)
        lastStr = s; lastBase = nb; refreshStrip()
    }

    private fun applyPred(w: String) {
        val cw = word()
        currentInputConnection?.deleteSurroundingText(cw.length, 0)
        currentInputConnection?.commitText("$w ", 1)
        learn(w); lastBase = -1; afterEdit()
    }

    // ---------- layouts ----------
    private fun rel(base: Int): List<Int> {
        val g = D.G.firstOrNull { base in it }?.filter { it != base } ?: emptyList()
        return g + (D.X[base.toChar()] ?: emptyList())
    }

    private fun ek(c: Char): K {
        val base = c.code
        val alts = (0..6).map { (base + it).toChar().toString() } + rel(base).map { ch(it) }
        return K(ch(base), 1f, alts = alts, pick = { commitF(it) }, tap = { commitF(ch(base)) })
    }

    private fun ck(c: String, alts: String = ""): K =
        K(if (up() && layer == "abc") c.uppercase() else c, 1f, alts = D.sp(alts.ifEmpty { D.SA[c] ?: "" }), tap = { typeCh(c) })

    private fun sy(s: String) = D.sp(s).map { ck(it) }
    private fun bs() = K("⌫", 1.5f, 1, rep = true, tap = { del() })
    private fun fnk(l: String, w: Float, f: () -> Unit) = K(l, w, 1, tap = f)

    private fun bottom(): List<K> {
        val abc = layer == "abc"; val am = lang == "am"
        val pc = if (am) "፣" else ","; val dt = if (am) "።" else "."
        return listOf(
            K(if (abc) "?123" else if (am) "ፊደል" else "ABC", 1.3f, 1, tall = true, tap = { layer = if (abc) "num" else "abc"; render() }),
            K(pc, 1f, 1, D.sp(D.SA[pc] ?: ""), tall = true, tap = { commit(pc) }),
            K("A/አ", 1f, 1, tall = true, tap = { lang = if (am) "en" else "am"; layer = "abc"; shift = 0; lastBase = -1; render(); refreshStrip() }),
            K(if (am) "አማርኛ" else "English", 4.5f, 0, tall = true, tap = { space() }),
            K(dt, 1f, 1, D.sp(D.SA[dt] ?: ""), tall = true, tap = { commit(dt) }),
            K("↵", 1.3f, 2, tall = true, tap = { enter() })
        )
    }

    private fun render() {
        rendUp = up()
        if (::togBox.isInitialized) togBox.visibility = if (lang == "am") View.VISIBLE else View.GONE
        body.removeAllViews()
        val rows: List<List<K>> = when {
            layer == "num" -> listOf(
                "1234567890".map { ck(it.toString(), D.GZ[(it - '0' + 9) % 10].toString() + D.SUP[it - '0']) },
                sy("@#\$%&-+()/"),
                listOf(fnk("=\\<", 1.5f) { layer = "sym"; render() }) + sy("*\"':;!?") + bs()
            )
            layer == "sym" -> listOf(
                sy("~`|•√π÷×¶∆"), sy("£¥€₿^°={}\\"),
                listOf(fnk("፩፪", 1.5f) { layer = "geez"; render() }) + sy("©®™[]<>") + bs()
            )
            layer == "geez" -> listOf(
                sy(D.GZ), sy("፳፴፵፶፷፸፹፺፻፼"),
                listOf(fnk("123", 1.5f) { layer = "num"; render() }) + sy("።፣፤፥፦፧፨፠") + bs()
            )
            lang == "am" -> listOf(
                D.ROWS[0].map { ek(it) }, D.ROWS[1].map { ek(it) }, D.ROWS[2].map { ek(it) } + bs()
            )
            else -> listOf(
                "qwertyuiop".mapIndexed { i, c -> ck(c.toString(), "${(i + 1) % 10}" + (D.EA[c] ?: "")) },
                "asdfghjkl".map { ck(it.toString(), D.EA[it] ?: "") },
                listOf(K(if (shift == 2) "⇪" else "⇧", 1.5f, if (up()) 2 else 1, tap = { shift = (shift + 1) % 3; render() })) +
                    "zxcvbnm".map { ck(it.toString(), D.EA[it] ?: "") } + bs()
            )
        }
        (rows + listOf(bottom())).forEach { body.addView(rowView(it)) }
    }

    private fun rowView(ks: List<K>): View {
        val r = LinearLayout(this)
        ks.forEach { r.addView(keyView(it)) }
        return r
    }

    private fun keyView(k: K): View {
        val t = TextView(this)
        t.text = k.label; t.gravity = Gravity.CENTER; t.typeface = tf
        t.textSize = if (k.style == 1) 19f else 22f
        t.setTextColor(if (k.style == 2) onAcc() else col(3))
        t.background = rr(when (k.style) { 0 -> col(2); 1 -> mix(col(2), col(4), 0.28f); else -> col(4) })
        val lp = LinearLayout.LayoutParams(0, dp(khDp() + if (k.tall) 6 else 0), k.w)
        lp.setMargins(dp(2), dp(3), dp(2), dp(3)); t.layoutParams = lp
        t.setOnTouchListener { v, e -> touch(v, e, k) }
        return t
    }

    // ---------- touch: tap, hold-to-repeat, long-press pop-out ----------
    private fun touch(v: View, e: MotionEvent, k: K): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                v.alpha = 0.6f; fb(v); held = false
                if (k.rep) {
                    k.tap()
                    val r = object : Runnable { override fun run() { k.tap(); h.postDelayed(this, 55) } }
                    h.postDelayed(r, 380)
                } else if (k.alts.isNotEmpty()) h.postDelayed({ held = true; showPop(v, k) }, 330)
            }
            MotionEvent.ACTION_MOVE -> if (popup != null) track(e)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                v.alpha = 1f; h.removeCallbacksAndMessages(null)
                val pw = popup
                if (pw != null) {
                    val s = popItems.getOrNull(hi)?.text?.toString()
                    pw.dismiss(); popup = null
                    if (s != null && e.actionMasked == MotionEvent.ACTION_UP) { val f: (String) -> Unit = k.pick ?: { x -> commit(x) }; f(s) }
                } else if (!held && !k.rep && e.actionMasked == MotionEvent.ACTION_UP) k.tap()
            }
        }
        return true
    }

    private fun showPop(v: View, k: K) {
        val items = ArrayList<TextView>()
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        val bg = rr(col(2), 12); bg.setStroke(dp(1), col(4)); box.background = bg
        box.setPadding(dp(6), dp(6), dp(6), dp(6))
        k.alts.chunked(7).forEach { chunk ->
            val r = LinearLayout(this)
            chunk.forEach { s ->
                val t = TextView(this)
                t.text = s; t.textSize = 24f; t.gravity = Gravity.CENTER; t.typeface = tf; t.setTextColor(col(3))
                t.layoutParams = LinearLayout.LayoutParams(dp(46), dp(48))
                items.add(t); r.addView(t)
            }
            box.addView(r)
        }
        box.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val loc = IntArray(2); v.getLocationOnScreen(loc)
        val sw = resources.displayMetrics.widthPixels
        val x = (loc[0] + v.width / 2 - box.measuredWidth / 2).coerceIn(0, maxOf(0, sw - box.measuredWidth))
        val y = maxOf(0, loc[1] - box.measuredHeight - dp(6))
        val pw = PopupWindow(box, WRAP, WRAP)
        pw.isTouchable = false
        pw.showAtLocation(v, Gravity.NO_GRAVITY, x, y)
        popup = pw; popItems = items; hi = -1
    }

    private fun track(e: MotionEvent) {
        hi = -1
        popItems.forEachIndexed { i, t ->
            val l = IntArray(2); t.getLocationOnScreen(l)
            val inside = e.rawX >= l[0] && e.rawX <= l[0] + t.width && e.rawY >= l[1] && e.rawY <= l[1] + t.height
            t.background = if (inside) rr(col(4), 10) else null
            t.setTextColor(if (inside) onAcc() else col(3))
            if (inside) hi = i
        }
    }

    // ---------- panels ----------
    private fun panel(title: String, content: View) {
        body.removeAllViews()
        val hd = LinearLayout(this)
        hd.gravity = Gravity.CENTER_VERTICAL
        hd.setPadding(dp(8), dp(4), dp(8), dp(4))
        val tt = TextView(this)
        tt.text = "● $title"; tt.textSize = 16f; tt.setTextColor(col(3)); tt.typeface = Typeface.DEFAULT_BOLD
        hd.addView(tt, LinearLayout.LayoutParams(0, WRAP, 1f))
        val dn = TextView(this)
        dn.text = "Done"; dn.textSize = 16f; dn.setTextColor(onAcc()); dn.background = rr(col(4), 20)
        dn.setPadding(dp(22), dp(8), dp(22), dp(8)); dn.setOnClickListener { fb(it); render() }
        hd.addView(dn)
        val sc = ScrollView(this); sc.addView(content)
        body.addView(hd)
        body.addView(sc, LinearLayout.LayoutParams(MATCH, dp(khDp() * 4 + 8)))
    }

    private fun vbox(): LinearLayout {
        val c = LinearLayout(this); c.orientation = LinearLayout.VERTICAL; c.setPadding(dp(6), dp(4), dp(6), dp(4)); return c
    }

    private fun card(on: Boolean, v: View, f: () -> Unit): View {
        val c = LinearLayout(this)
        val bg = rr(if (on) mix(col(2), col(4), 0.25f) else col(2), 14)
        bg.setStroke(dp(2), if (on) col(4) else Color.TRANSPARENT)
        c.background = bg; c.setPadding(dp(14), dp(10), dp(14), dp(10)); c.addView(v, LinearLayout.LayoutParams(MATCH, WRAP))
        val lp = LinearLayout.LayoutParams(MATCH, WRAP); lp.setMargins(0, dp(4), 0, dp(4)); c.layoutParams = lp
        c.setOnClickListener { fb(it); f() }
        return c
    }

    private fun fontsPanel() {
        val box = vbox(); val cur = p.getString("font", "sans-serif")
        D.FONTS.forEach { (name, tag, fam) ->
            val v = LinearLayout(this); v.orientation = LinearLayout.VERTICAL
            val a = TextView(this); a.text = "$name  •  $tag"; a.textSize = 15f; a.setTextColor(col(3)); a.typeface = Typeface.DEFAULT_BOLD
            val s = TextView(this); s.text = "ሰላም ኢትዮጵያ • ሀ ሁ ሂ ሃ ሄ ህ ሆ"; s.textSize = 18f; s.setTextColor(col(3)); s.typeface = Typeface.create(fam, Typeface.NORMAL)
            v.addView(a); v.addView(s)
            box.addView(card(cur == fam, v) { p.edit().putString("font", fam).apply(); setInputView(build()); fontsPanel() })
        }
        panel("TYPOGRAPHY ENGINE", box)
    }

    private fun themesPanel() {
        val box = vbox()
        D.TH.toList().chunked(2).forEach { pair ->
            val r = LinearLayout(this)
            pair.forEach { t ->
                val v = TextView(this)
                val sp = SpannableString(t[0] + "  ●")
                sp.setSpan(ForegroundColorSpan(Color.parseColor(t[4])), sp.length - 1, sp.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                v.text = sp; v.textSize = 15f; v.setTextColor(Color.parseColor(t[3])); v.typeface = Typeface.DEFAULT_BOLD
                val bg = rr(Color.parseColor(t[1]), 14); bg.setStroke(dp(2), if (t[0] == th[0]) col(4) else Color.parseColor(t[2]))
                v.background = bg; v.gravity = Gravity.CENTER_VERTICAL; v.setPadding(dp(14), 0, dp(14), 0)
                val lp = LinearLayout.LayoutParams(0, dp(64), 1f); lp.setMargins(dp(4), dp(4), dp(4), dp(4)); v.layoutParams = lp
                v.setOnClickListener { fb(it); p.edit().putString("theme", t[0]).apply(); setInputView(build()); themesPanel() }
                r.addView(v)
            }
            box.addView(r)
        }
        panel("${D.TH.size} CHROMATIC THEMES", box)
    }

    private fun settingsPanel() {
        val box = vbox()
        listOf(
            Triple("vib", "Vibration", "Tactile pulse"), Triple("sound", "Key Sound", "Acoustic click"),
            Triple("caps", "Auto-Caps", "Start of sentence"), Triple("dsp", "Double-Space .", "Inserts ። or .")
        ).forEach { (key, title, sub) ->
            val row = LinearLayout(this); row.gravity = Gravity.CENTER_VERTICAL
            val tx = TextView(this); tx.text = "$title\n$sub"; tx.textSize = 15f; tx.setTextColor(col(3))
            row.addView(tx, LinearLayout.LayoutParams(0, WRAP, 1f))
            val on = b(key)
            val sw = TextView(this); sw.text = if (on) "ON" else "OFF"; sw.textSize = 14f; sw.typeface = Typeface.DEFAULT_BOLD
            sw.setTextColor(if (on) onAcc() else col(3)); sw.background = rr(if (on) col(4) else mix(col(2), col(3), 0.2f), 16)
            sw.setPadding(dp(16), dp(6), dp(16), dp(6)); row.addView(sw)
            box.addView(card(false, row) { p.edit().putBoolean(key, !on).apply(); settingsPanel() })
        }
        val hr = LinearLayout(this); hr.gravity = Gravity.CENTER_VERTICAL
        val ht = TextView(this); ht.text = "Key height: ${khDp()} dp"; ht.textSize = 15f; ht.setTextColor(col(3))
        hr.addView(ht, LinearLayout.LayoutParams(0, WRAP, 1f))
        for ((lab, dlt) in listOf("−" to -2, "+" to 2)) {
            val bt = TextView(this); bt.text = lab; bt.textSize = 22f; bt.gravity = Gravity.CENTER; bt.setTextColor(col(3)); bt.background = rr(mix(col(2), col(4), 0.3f), 12)
            bt.setOnClickListener { fb(it); p.edit().putInt("kh", (khDp() + dlt).coerceIn(42, 64)).apply(); setInputView(build()); settingsPanel() }
            val lp = LinearLayout.LayoutParams(dp(48), dp(40)); lp.setMargins(dp(4), 0, dp(4), 0); hr.addView(bt, lp)
        }
        box.addView(card(false, hr) {})
        fun action(t: String, f: () -> Unit) {
            val a = TextView(this); a.text = t; a.textSize = 15f; a.gravity = Gravity.CENTER; a.setTextColor(col(3))
            box.addView(card(false, a) { f() })
        }
        action("Clear Learned Dictionary") { learned.clear(); p.edit().remove("learn").apply(); Toast.makeText(this, "Dictionary cleared", Toast.LENGTH_SHORT).show() }
        action("Factory Defaults") { p.edit().clear().apply(); learned.clear(); setInputView(build()); settingsPanel() }
        panel("FIDELBYTE CONTROL CORE", box)
    }

    private fun emojiPanel() {
        body.removeAllViews()
        val top = LinearLayout(this); top.gravity = Gravity.CENTER_VERTICAL; top.setPadding(dp(4), dp(4), dp(4), dp(4))
        val back = TextView(this); back.text = "ABC"; back.textSize = 15f; back.typeface = Typeface.DEFAULT_BOLD; back.gravity = Gravity.CENTER
        back.setTextColor(onAcc()); back.background = rr(col(4), 14)
        back.setOnClickListener { fb(it); render() }
        top.addView(back, LinearLayout.LayoutParams(dp(64), dp(44)))
        val tabs = LinearLayout(this)
        val icons = listOf("🕒") + D.EM.map { it.first } + listOf("🚩")
        icons.forEachIndexed { i, ic ->
            val t = TextView(this); t.text = ic; t.textSize = 22f; t.gravity = Gravity.CENTER
            t.background = rr(if (i == eTab) mix(col(2), col(4), 0.4f) else col(2), 12)
            t.setOnClickListener { fb(it); eTab = i; emojiPanel() }
            val lp = LinearLayout.LayoutParams(dp(52), dp(44)); lp.setMargins(dp(3), 0, dp(3), 0); tabs.addView(t, lp)
        }
        val hs = HorizontalScrollView(this); hs.isHorizontalScrollBarEnabled = false; hs.addView(tabs)
        top.addView(hs, LinearLayout.LayoutParams(0, WRAP, 1f))
        body.addView(top)
        val list: List<String> = when (eTab) {
            0 -> (p.getString("rc", "") ?: "").split(",").filter { it.isNotEmpty() }
            icons.size - 1 -> D.FLAGS
            else -> D.EM[eTab - 1].second.flatMap { r -> r.map { String(Character.toChars(it)) } }
        }
        val grid = LinearLayout(this); grid.orientation = LinearLayout.VERTICAL
        if (list.isEmpty()) { val e = TextView(this); e.text = "No recent emoji yet"; e.setTextColor(col(3)); e.setPadding(dp(12), dp(12), dp(12), dp(12)); grid.addView(e) }
        list.chunked(8).forEach { chunk ->
            val r = LinearLayout(this)
            for (j in 0 until 8) {
                val t = TextView(this); t.gravity = Gravity.CENTER; t.textSize = 26f
                val s = chunk.getOrNull(j)
                if (s != null) {
                    t.text = s
                    t.setOnClickListener {
                        fb(it); commit(s)
                        val rc = listOf(s) + (p.getString("rc", "") ?: "").split(",").filter { x -> x.isNotEmpty() && x != s }
                        p.edit().putString("rc", rc.take(30).joinToString(",")).apply()
                    }
                }
                r.addView(t, LinearLayout.LayoutParams(0, dp(48), 1f))
            }
            grid.addView(r)
        }
        val sc = ScrollView(this); sc.addView(grid)
        body.addView(sc, LinearLayout.LayoutParams(MATCH, dp(khDp() * 4 - 36)))
    }
}
