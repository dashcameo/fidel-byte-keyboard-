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
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator

/**
 * Intro: letters rise in one by one, the crown drops on with a bounce,
 * a gold shimmer sweeps across, then the dashboard fades in.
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
            addUpdateListener { // about 3.4 s of movement, then the finished design holds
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

    companion object { const val TOTAL_MS = 6000L }
}

private class LogoIntroView(ctx: Context) : View(ctx) {

    var progress = 0f
        set(value) { field = value; invalidate() }

    private val letters = BitmapFactory.decodeResource(resources, R.drawable.fb_logo_letters)
    private val crown = BitmapFactory.decodeResource(resources, R.drawable.fb_logo_crown)
    private val dp = resources.displayMetrics.density
    private val gold = 0xFFFFC426.toInt()

    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold }
    private val bytePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val amPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gold; typeface = font("fonts/splash_ethiopic.ttf", 600)
    }
    private val enPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gold; typeface = font("fonts/splash_oxanium.ttf", 500)
    }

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

    // Column boundaries of the three letters inside the logo bitmap (fractions of its width).
    private val cuts = floatArrayOf(0f, 0.345f, 0.652f, 1f)
    private val over = OvershootInterpolator(1.6f)
    private val settle = OvershootInterpolator(0.45f)
    private val decel = DecelerateInterpolator(2f)

    /** 0..1 for a move that starts [from] seconds into the intro and lasts [length] seconds. */
    private fun step(from: Float, length: Float) = ((progress * 6f - from) / length).coerceIn(0f, 1f)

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

    init {
        letters.prepareToDraw()
        crown.prepareToDraw()
        edges // measured once, up front
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(Color.BLACK)
        val w = width.toFloat()
        val logoW = minOf(w * 0.378f, 175f * dp) // the current intro size
        val logoH = logoW * letters.height / letters.width
        val left = (w - logoW) / 2f
        val top = height * 0.42f - logoH / 2f
        val dst = RectF(left, top, left + logoW, top + logoH)

        // letters rise one after another
        for (i in 0..2) {
            val p = step(0.3f + i * 0.5f, 1.2f)
            if (p <= 0f) continue
            val src = Rect((cuts[i] * letters.width).toInt(), 0, (cuts[i + 1] * letters.width).toInt(), letters.height)
            val out = RectF(dst.left + cuts[i] * logoW, dst.top, dst.left + cuts[i + 1] * logoW, dst.bottom)
            out.offset(0f, (1f - over.getInterpolation(p)) * 40f * dp)
            bmpPaint.alpha = (decel.getInterpolation(p) * 255).toInt()
            c.drawBitmap(letters, src, out, bmpPaint)
        }

        // crown drops into place
        val cp = step(0.3f, 2.2f) // same start and finish as the letters
        if (cp > 0f) {
            c.save()
            c.translate(0f, (1f - settle.getInterpolation(cp)) * -(top * 0.5f))
            bmpPaint.alpha = (minOf(1f, cp * 3f) * 255).toInt()
            c.drawBitmap(crown, null, dst, bmpPaint)
            c.restore()
        }

        // BYTE and the mottos keep the proportions of the 512 px design
        val vl = dst.left + logoW * edges[0]
        val k = logoW * (edges[1] - edges[0]) / 333f
        val vb = dst.top + logoH * edges[2]
        fun x(v: Float) = vl + (v - 91f) * k
        fun y(v: Float) = vb + (v - 323f) * k

        // BYTE opens from its centre at the same pace as the letters
        val bp = decel.getInterpolation(step(1.5f, 1.2f))
        if (bp > 0f) {
            bytePaint.alpha = (bp * 255).toInt()
            c.save()
            c.scale(0.3f + 0.7f * bp, 1f, x(255f), y(342f))
            c.translate(x(0f), y(0f))
            c.scale(k, k)
            c.drawPath(byteShape, bytePaint)
            c.restore()
        }

        // the mottos slide in from both sides
        val mp = decel.getInterpolation(step(2.2f, 1.0f))
        if (mp > 0f) {
            val slide = (1f - mp) * 30f * dp
            val alpha = (mp * 255).toInt()
            amPaint.textSize = 19f * k; enPaint.textSize = 19f * k
            amPaint.alpha = alpha; enPaint.alpha = alpha; goldPaint.alpha = alpha
            spread(c, "መተየቢያ", x(122f) - slide, x(214f) - slide, y(383f), amPaint)
            c.drawRect(x(232f), y(376f), x(254f), y(378.5f), goldPaint)
            spread(c, "KEYBOARD", x(272f) + slide, x(388f) + slide, y(383f), enPaint)
        }
    }
}
