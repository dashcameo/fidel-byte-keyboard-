package com.fidelbyte.keyboard

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.*
import android.os.Bundle
import android.view.View
import android.view.animation.LinearInterpolator

/**
 * Intro (v12, 5 s): gold 0s and 1s gather into the logo, the crown falls, hits, jiggles and settles,
 * BYTE fades in, a shimmer crosses the logo, the mottos slide in from both sides,
 * the crown glints, then the dashboard fades in.
 */
class SplashActivity : Activity() {

    private var anim: ValueAnimator? = null
    private var launched = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Rotation / process restore: skip the intro.
        if (savedInstanceState != null) { goNext(); return }

        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.BLACK))
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        val v = LogoIntroView(this)
        setContentView(v)
        v.setOnClickListener { goNext() } // tap to skip

        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = TOTAL_MS
            interpolator = LinearInterpolator()
            addUpdateListener {
                v.progress = it.animatedValue as Float }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(a: Animator) { goNext() }
            })
            start()
        }
    }

    private fun goNext() {
        if (launched) return
        launched = true
        anim?.removeAllListeners(); anim?.cancel()
        try {
            val target = findDashboard()
            if (target != null) {
                startActivity(Intent().setClassName(packageName, target))
                @Suppress("DEPRECATION")
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            }
        } catch (e: Exception) {
            android.util.Log.e("FidelSplash", "Could not open the dashboard", e)
        }
        finish()
    }

    /** Finds the app's other activity (your dashboard) so no class name has to be hard-coded. */
    @Suppress("DEPRECATION")
    private fun findDashboard(): String? = try {
        packageManager.getPackageInfo(packageName, PackageManager.GET_ACTIVITIES)
            .activities?.map { it.name }?.firstOrNull { it != SplashActivity::class.java.name }
    } catch (e: Exception) { null }

    override fun onDestroy() { anim?.cancel(); super.onDestroy() }

    companion object { const val TOTAL_MS = 5000L }
}

private class LogoIntroView(ctx: Context) : View(ctx) {

    // Crown timing in seconds
    private val CROWN_START = 1.34f
    private val CROWN_HIT = 1.65f
    private val CROWN_END = 2.54f

    var progress = 0f
        set(value) { field = value; invalidate() }

    private val letters = BitmapFactory.decodeResource(resources, R.drawable.fb_logo_letters)
    private val crown = BitmapFactory.decodeResource(resources, R.drawable.fb_logo_crown)
    private val dp = resources.displayMetrics.density
    private val gold = 0xFFFFC426.toInt()

    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val pixelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gold
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold }
    private val bytePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val amPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gold; typeface = font("fonts/splash_ethiopic.ttf", 600)
    }
    private val enPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gold; typeface = font("fonts/splash_oxanium.ttf", 500)
    }
    private val shinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    }
    private val maskPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB4FFDC78.toInt() }
    private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun font(path: String, weight: Int): Typeface = try {
        Typeface.Builder(context.assets, path).setFontVariationSettings("'wght' $weight").build()
            ?: Typeface.DEFAULT
    } catch (e: Exception) { Typeface.DEFAULT }

    // "BYTE" exactly as drawn in the design (coordinates from the 512 px artwork)
    private val byteShape = Path().apply {
        fillType = Path.FillType.EVEN_ODD
        "M328 333 328 351 360 350 360 346 348 347 335 346 335 344 356 344 356 339 338 340 338 339 335 339 335 337 358 337 358 333zM272 333 272 337 283 337 283 351 290 350 290 337 302 336 302 333zM211 333 214 337 216 337 225 345 225 351 232 351 232 345 246 334 246 333 237 333 230 340 227 340 224 336 218 333zM152 332 152 351 180 351 184 348 184 343 182 341 184 340 185 336 182 333 179 333 178 332 170 332 170 333 165 333 164 332zM158 344 176 344 177 346 158 346zM158 337 176 337 178 339 176 340 159 340z"
            .split("z").filter { it.isNotEmpty() }.forEach { part ->
                val n = part.drop(1).split(" ").map { it.toFloat() }
                moveTo(n[0], n[1])
                for (i in 2 until n.size step 2) lineTo(n[i], n[i + 1])
                close()
            }
    }

    // Visible area of the logo letters inside their bitmap: left, right, bottom (fractions)
    private val edges: FloatArray by lazy {
        val n = 200
        val small = Bitmap.createScaledBitmap(letters, n, n, true)
        fun seen(x: Int, y: Int) = Color.alpha(small.getPixel(x, y)) > 40
        val xs = (0 until n).filter { x -> (0 until n).any { y -> seen(x, y) } }
        val ys = (0 until n).filter { y -> (0 until n).any { x -> seen(x, y) } }
        if (xs.isEmpty()) floatArrayOf(0f, 1f, 1f)
        else floatArrayOf(xs.first() / n.toFloat(), (xs.last() + 1) / n.toFloat(), (ys.last() + 1) / n.toFloat())
    }

    /** Spaces the letters so the text starts at [left] and ends at [right]. */
    private fun spread(c: Canvas, text: String, left: Float, right: Float, y: Float, p: Paint) {
        val widths = FloatArray(text.length)
        p.getTextWidths(text, widths)
        val gap = (right - left - widths.sum()) / (text.length - 1)
        var x = left
        for (i in text.indices) {
            c.drawText(text, i, i + 1, x, y, p)
            x += widths[i] + gap
        }
    }

    // Where the logo sits, and the pieces measured once the screen size is known
    private val dst = RectF()
    private var visibleW = 0f
    private var cell = 0f
    // targetX, targetY, startX, startY, delay, digit (0 or 1) for each particle
    private var pixels = FloatArray(0)
    private var glow: Bitmap? = null
    private val glowOffset = IntArray(2)

    /** Top point of the crown inside its bitmap (fractions). */
    private val tip: FloatArray by lazy {
        val n = 200
        val small = Bitmap.createScaledBitmap(crown, n, n, true)
        var found = floatArrayOf(0.5f, 0f)
        for (y in 0 until n) {
            val xs = (0 until n).filter { Color.alpha(small.getPixel(it, y)) > 120 }
            if (xs.isNotEmpty()) {
                found = floatArrayOf(xs.average().toFloat() / n, (y + 1) / n.toFloat())
                break
            }
        }
        found
    }

    /** Left, right and bottom of the crown inside its bitmap (fractions). */
    private val crownBox: FloatArray by lazy {
        val n = 200
        val small = Bitmap.createScaledBitmap(crown, n, n, true)
        fun seen(x: Int, y: Int) = Color.alpha(small.getPixel(x, y)) > 40
        val xs = (0 until n).filter { x -> (0 until n).any { y -> seen(x, y) } }
        val ys = (0 until n).filter { y -> (0 until n).any { x -> seen(x, y) } }
        if (xs.isEmpty()) floatArrayOf(0f, 1f, 1f)
        else floatArrayOf(xs.first() / n.toFloat(), (xs.last() + 1) / n.toFloat(), (ys.last() + 1) / n.toFloat())
    }

    init {
        letters.prepareToDraw()
        crown.prepareToDraw()
        edges // measured once, up front
        tip
        crownBox
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w <= 0 || h <= 0) return
        // 80% of the earlier size
        val logoW = minOf(w * 0.3024f, 140f * dp)
        val logoH = logoW * letters.height / letters.width
        val left = (w - logoW) / 2f
        visibleW = logoW * (edges[1] - edges[0])
        // Centre the whole lockup (crown tip down to the mottos) on the screen
        val lockupTop = logoH * tip[1]
        val lockupBottom = logoH * edges[2] + 60f * visibleW / 333f
        val top = h / 2f - (lockupTop + lockupBottom) / 2f
        dst.set(left, top, left + logoW, top + logoH)
        buildPixels()

        val scaled = Bitmap.createScaledBitmap(
            letters, logoW.toInt().coerceAtLeast(1), logoH.toInt().coerceAtLeast(1), true)
        val blur = Paint().apply {
            maskFilter = BlurMaskFilter(visibleW * 0.04f, BlurMaskFilter.Blur.NORMAL)
        }
        glow = scaled.extractAlpha(blur, glowOffset)
    }

    /** Samples the logo letters and gives each point a 0 or 1 and a random starting place. */
    private fun buildPixels() {
        cell = visibleW / 37f
        pixelPaint.textSize = visibleW * 0.06f
        val cols = (dst.width() / cell).toInt().coerceAtLeast(1)
        val rows = (dst.height() / cell).toInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(letters, cols, rows, true)
        val random = java.util.Random(7L)
        val out = ArrayList<Float>()
        for (y in 0 until rows) for (x in 0 until cols) {
            if (Color.alpha(small.getPixel(x, y)) <= 110) continue
            val tx = dst.left + (x + 0.5f) * dst.width() / cols
            val ty = dst.top + (y + 0.5f) * dst.height() / rows
            val angle = random.nextFloat() * 2f * Math.PI.toFloat()
            val far = kotlin.math.sqrt(random.nextFloat()) * visibleW * 1.75f
            out.add(tx); out.add(ty)
            out.add(dst.centerX() + kotlin.math.cos(angle) * far)
            out.add(dst.centerY() + kotlin.math.sin(angle) * far)
            out.add(random.nextFloat() * 0.18f)
            out.add(random.nextInt(2).toFloat())
        }
        pixels = out.toFloatArray()
    }

    private fun clamp(v: Float) = v.coerceIn(0f, 1f)

    /** Falls, squashes on impact, bounces twice and rocks until it settles. */
    private fun moveCrown(c: Canvas, t: Float) {
        if (t >= CROWN_END) return
        // Bottom centre of the crown: the point it lands and rocks on
        val px = dst.left + dst.width() * (crownBox[0] + crownBox[1]) / 2f
        val py = dst.top + dst.height() * crownBox[2]
        val lift: Float
        val angle: Float // degrees, positive = clockwise
        val sx: Float
        val sy: Float
        if (t < CROWN_HIT) {
            val p = (t - CROWN_START) / (CROWN_HIT - CROWN_START)
            lift = (py + visibleW * 0.05f) * (1f - p * p)
            angle = 14f * (1f - p)
            sx = 1f - 0.06f * p
            sy = 1f + 0.1f * p
        } else {
            val k = (t - CROWN_HIT) / 0.045f // steps of 45 ms after impact
            val fade = clamp(1f - (t - CROWN_HIT) / (CROWN_END - CROWN_HIT))
            val squash = 0.28f * kotlin.math.exp(-k / 2.2f) * kotlin.math.cos(k * 1.25f) * fade
            sx = 1f + squash * 0.7f
            sy = 1f - squash
            angle = -11f * kotlin.math.exp(-k / 5.5f) * kotlin.math.sin(k * 1.05f) * fade
            val pi = Math.PI.toFloat()
            lift = visibleW * when {
                k < 7f -> 0.12f * kotlin.math.sin(pi * k / 7f)
                k < 11f -> 0.033f * kotlin.math.sin(pi * (k - 7f) / 4f)
                else -> 0f
            }
        }
        c.translate(0f, -lift)
        c.rotate(angle, px, py)
        c.scale(sx, sy, px, py)
    }

    /** A slanted band of light centred on [pos]. */
    private fun band(pos: Float, midY: Float, half: Float, slant: Float, color: Int): Shader {
        val scale = half / (1f + slant * slant)
        val clear = color and 0x00FFFFFF
        val soft = clear or 0x40000000
        return LinearGradient(
            pos - scale, midY - slant * scale, pos + scale, midY + slant * scale,
            intArrayOf(clear, soft, color, color, soft, clear),
            floatArrayOf(0f, 0.2f, 0.38f, 0.62f, 0.8f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(Color.BLACK)
        if (dst.isEmpty) return
        val t = progress * SplashActivity.TOTAL_MS / 1000f

        drawPixels(c, t)
        drawShimmerGlow(c, t)
        drawLetters(c, t)
        drawCrown(c, t)
        drawByte(c, t)
        drawMottos(c, t)
        drawStar(c, t)
    }

    private fun drawPixels(c: Canvas, t: Float) {
        if (t >= 1.3f) return
        val fade = 1f - clamp((t - 0.98f) / 0.31f)
        pixelPaint.alpha = (clamp(0.28f + t / 0.58f) * fade * 255).toInt()
        val baseline = -(pixelPaint.ascent() + pixelPaint.descent()) / 2f
        var i = 0
        while (i < pixels.size) {
            val delay = pixels[i + 4]
            val p = clamp((t / 0.98f - delay) / (1f - delay))
            val e = p * p * (3f - 2f * p)
            val x = pixels[i + 2] + (pixels[i] - pixels[i + 2]) * e
            val y = pixels[i + 3] + (pixels[i + 1] - pixels[i + 3]) * e
            c.drawText(if (pixels[i + 5] == 0f) "0" else "1", x, y + baseline, pixelPaint)
            i += 6
        }
    }

    private fun shimmerPosition(t: Float): Float {
        val u = clamp((t - 2.0f) / 1.0f)
        val e = u * u * (3f - 2f * u)
        val left = dst.left + dst.width() * edges[0]
        return left - visibleW * 0.3f + e * visibleW * 1.6f
    }

    private fun drawShimmerGlow(c: Canvas, t: Float) {
        val g = glow ?: return
        if (t < 2.0f || t > 3.0f) return
        val save = c.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
        c.drawBitmap(g, dst.left + glowOffset[0], dst.top + glowOffset[1], glowPaint)
        maskPaint.shader = band(shimmerPosition(t), dst.centerY(), visibleW * 0.18f, 0.45f, Color.WHITE)
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), maskPaint)
        c.restoreToCount(save)
    }

    private fun drawLetters(c: Canvas, t: Float) {
        val a = clamp((t - 0.98f) / 0.31f)
        if (a <= 0f) return
        val save = c.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
        bmpPaint.alpha = (a * 255).toInt()
        c.drawBitmap(letters, null, dst, bmpPaint)
        if (t in 2.0f..3.0f) {
            shinePaint.shader = band(
                shimmerPosition(t), dst.centerY(), visibleW * 0.13f, 0.45f, 0xFFFFFFF5.toInt())
            c.drawRect(dst, shinePaint)
        }
        c.restoreToCount(save)
    }

    private fun drawCrown(c: Canvas, t: Float) {
        if (t < CROWN_START) return
        val save = c.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
        moveCrown(c, t)
        bmpPaint.alpha = 255
        c.drawBitmap(crown, null, dst, bmpPaint)
        // shimmer passing by, then a quick sweep just before the glint
        if (t in 2.0f..3.0f) {
            shinePaint.shader = band(
                shimmerPosition(t), dst.centerY(), visibleW * 0.13f, 0.45f, 0xFFFFFFF5.toInt())
            c.drawRect(dst, shinePaint)
        } else if (t in 3.28f..3.73f) {
            val u = (t - 3.28f) / 0.45f
            val pos = dst.centerX() - visibleW * 0.35f + u * visibleW * 0.7f
            val tipY = dst.top + dst.height() * tip[1]
            shinePaint.shader = band(pos, tipY, visibleW * 0.07f, 0.5f, 0xE6FFFFFF.toInt())
            c.drawRect(dst, shinePaint)
        }
        c.restoreToCount(save)
    }

    // BYTE and the mottos keep the proportions of the 512 px design
    private fun unit() = visibleW / 333f
    private fun dx(v: Float) = dst.left + dst.width() * edges[0] + (v - 91f) * unit()
    private fun dy(v: Float) = dst.top + dst.height() * edges[2] + (v - 323f) * unit()

    /** BYTE fades and rises in one letter at a time. */
    private fun drawByte(c: Canvas, t: Float) {
        val columns = floatArrayOf(150f, 198f, 260f, 315f, 365f)
        for (i in 0..3) {
            val a = clamp((t - 1.6f - i * 0.12f) / 0.24f)
            if (a <= 0f) continue
            bytePaint.alpha = (a * 255).toInt()
            c.save()
            c.translate(dx(0f), dy(0f) + (1f - a) * visibleW * 0.043f)
            c.scale(unit(), unit())
            c.clipRect(columns[i], 320f, columns[i + 1], 365f)
            c.drawPath(byteShape, bytePaint)
            c.restore()
        }
    }

    /** Each motto comes in from its own side of the screen, then the dash appears. */
    private fun drawMottos(c: Canvas, t: Float) {
        val p = clamp((t - 2.4f) / 0.64f)
        if (p <= 0f) return
        val e = 1f - (1f - p) * (1f - p) * (1f - p)
        val alpha = (clamp(p * 2f) * 255).toInt()
        amPaint.textSize = 19f * unit(); enPaint.textSize = 19f * unit()
        amPaint.alpha = alpha; enPaint.alpha = alpha
        val fromLeft = -(1f - e) * dx(214f)
        val fromRight = (1f - e) * (width - dx(272f))
        spread(c, "መተየቢያ", dx(122f) + fromLeft, dx(214f) + fromLeft, dy(383f), amPaint)
        spread(c, "KEYBOARD", dx(272f) + fromRight, dx(388f) + fromRight, dy(383f), enPaint)

        goldPaint.alpha = (clamp((t - 2.88f) / 0.32f) * 255).toInt()
        c.drawRect(dx(232f), dy(376f), dx(254f), dy(378.5f), goldPaint)
    }

    /** Twinkling star on the top point of the crown. */
    private fun drawStar(c: Canvas, t: Float) {
        val s = t - 3.4f
        val a = clamp(s / 0.2f) * clamp((1.1f - s) / 0.3f)
        if (s <= 0f || a <= 0f) return
        val x = dst.left + dst.width() * tip[0]
        val y = dst.top + dst.height() * tip[1]
        val pulse = 1f + 0.14f * kotlin.math.sin(s * 2f * Math.PI.toFloat() * 1.6f)
        val r = visibleW * 0.148f * pulse * (0.5f + 0.5f * a)

        starPaint.shader = RadialGradient(
            x, y, r * 0.6f, 0xAAFFF0C8.toInt(), 0x00FFF0C8, Shader.TileMode.CLAMP)
        starPaint.alpha = (a * 255).toInt()
        c.drawCircle(x, y, r * 0.6f, starPaint)

        starPaint.shader = null
        starPaint.color = 0xFFFFFAE1.toInt()
        starPaint.alpha = (a * 255).toInt()
        val thick = visibleW * 0.0096f
        for ((angle, length) in listOf(0f to 1f, 90f to 1f, 45f to 0.45f, 135f to 0.45f)) {
            c.save()
            c.rotate(angle + s * 22f, x, y)
            val ray = Path().apply {
                moveTo(x + r * length, y); lineTo(x, y + thick)
                lineTo(x - r * length, y); lineTo(x, y - thick)
                close()
            }
            c.drawPath(ray, starPaint)
            c.restore()
        }
        c.drawCircle(x, y, visibleW * 0.017f, starPaint)
    }
}
