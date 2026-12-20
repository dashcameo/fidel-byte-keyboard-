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

        val v = LogoIntroView(this)
        setContentView(v)
        v.setOnClickListener { goNext() } // tap to skip

        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = TOTAL_MS
            interpolator = LinearInterpolator()
            addUpdateListener { v.progress = it.animatedValue as Float }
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

    companion object { const val TOTAL_MS = 2600L }
}

private class LogoIntroView(ctx: Context) : View(ctx) {

    var progress = 0f
        set(value) { field = value; invalidate() }

    private val letters = BitmapFactory.decodeResource(resources, R.drawable.fb_logo_letters)
    private val crown = BitmapFactory.decodeResource(resources, R.drawable.fb_logo_crown)
    private val dp = resources.displayMetrics.density

    private val bg = 0xFF0C5482.toInt()   // matches the icon's teal edge colour
    private val gold = 0xFFFFC426.toInt()

    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val shinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold; strokeCap = Paint.Cap.ROUND }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF4F7FB.toInt(); textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD6EEF7.toInt(); textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Column boundaries of the three letters inside the logo bitmap (fractions of its width).
    private val cuts = floatArrayOf(0f, 0.345f, 0.652f, 1f)
    private val over = OvershootInterpolator(1.6f)
    private val decel = DecelerateInterpolator(2f)

    private fun seg(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)

    private fun bounce(x: Float): Float { // 0..1 with two small rebounds, ends at 1
        val t = x.coerceIn(0f, 1f)
        return when {
            t < 0.60f -> { val k = t / 0.60f; k * k }
            t < 0.82f -> { val k = (t - 0.60f) / 0.22f; 1f - 0.10f * (1f - (2f * k - 1f) * (2f * k - 1f)) }
            else -> { val k = (t - 0.82f) / 0.18f; 1f - 0.03f * (1f - (2f * k - 1f) * (2f * k - 1f)) }
        }
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(bg)
        val w = width.toFloat(); val h = height.toFloat()
        val logoW = minOf(w * 0.54f, 250f * dp)
        val logoH = logoW * letters.height / letters.width
        val left = (w - logoW) / 2f
        val top = h * 0.42f - logoH / 2f
        val dst = RectF(left, top, left + logoW, top + logoH)

        // teal light blooms from the centre (same gradient as the app icon)
        val bloom = seg(progress, 0.0f, 0.45f)
        glowPaint.shader = RadialGradient(
            w / 2f, h * 0.42f, maxOf(w, h) * 0.62f,
            intArrayOf(Color.argb((bloom * 255).toInt(), 0x28, 0xAA, 0xC8), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w, h, glowPaint)

        val layer = c.saveLayer(0f, 0f, w, h, null)

        // letters: staggered rise + fade + overshoot scale
        for (i in 0..2) {
            val p = seg(progress, 0.02f + i * 0.07f, 0.34f + i * 0.07f)
            if (p <= 0f) continue
            val e = over.getInterpolation(p)
            val a = decel.getInterpolation(p)
            val sx0 = (cuts[i] * letters.width).toInt()
            val sx1 = (cuts[i + 1] * letters.width).toInt()
            val dx0 = dst.left + cuts[i] * logoW
            val dx1 = dst.left + cuts[i + 1] * logoW
            val cx = (dx0 + dx1) / 2f
            val cy = dst.bottom
            c.save()
            c.translate(0f, (1f - e) * 40f * dp)
            val s = 0.80f + 0.20f * e
            c.scale(s, s, cx, cy)
            bmpPaint.alpha = (a * 255).toInt()
            c.drawBitmap(letters, Rect(sx0, 0, sx1, letters.height), RectF(dx0, dst.top, dx1, dst.bottom), bmpPaint)
            c.restore()
        }

        // crown: drops from above with a bounce
        val cp = seg(progress, 0.34f, 0.66f)
        if (cp > 0f) {
            val drop = (1f - bounce(cp)) * -(110f * dp)
            c.save()
            c.translate(0f, drop)
            bmpPaint.alpha = (decel.getInterpolation(minOf(1f, cp * 2.2f)) * 255).toInt()
            c.drawBitmap(crown, null, dst, bmpPaint)
            c.restore()
        }

        // shimmer: diagonal highlight sweeping left -> right, only where the logo has pixels (SRC_ATOP)
        val sp = seg(progress, 0.68f, 0.92f)
        if (sp > 0f && sp < 1f) {
            val band = logoW * 0.35f
            val x = dst.left - band + (logoW + band * 2f) * sp
            shinePaint.shader = LinearGradient(
                x - band, dst.top, x + band, dst.bottom,
                intArrayOf(0x00FFFFFF, 0xB3FFF3C4.toInt(), 0x00FFFFFF),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            c.drawRect(dst, shinePaint)
        }
        c.restoreToCount(layer)

        // gold underline grows from the centre
        val lp = decel.getInterpolation(seg(progress, 0.55f, 0.85f))
        if (lp > 0f) {
            val half = logoW * 0.28f * lp
            val y = dst.bottom + 18f * dp
            linePaint.strokeWidth = 3f * dp
            c.drawLine(w / 2f - half, y, w / 2f + half, y, linePaint)
        }

        // bilingual tagline fades in
        val tp = decel.getInterpolation(seg(progress, 0.62f, 0.90f))
        if (tp > 0f) {
            titlePaint.textSize = 19f * dp; subPaint.textSize = 13f * dp
            titlePaint.alpha = (tp * 255).toInt(); subPaint.alpha = (tp * 255).toInt()
            val y = dst.bottom + 52f * dp + (1f - tp) * 10f * dp
            c.drawText("አማርኛ ኪቦርድ", w / 2f, y, titlePaint)
            c.drawText("Amharic Keyboard", w / 2f, y + 26f * dp, subPaint)
        }
    }
}
