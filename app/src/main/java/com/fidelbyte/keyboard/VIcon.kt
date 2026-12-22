package com.fidelbyte.keyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/** Simple line-art vector icons drawn on a 24x24 grid (no image files needed). */
class VIcon(ctx: Context, private val kind: Int, private val tint: Int, private val sw: Float = 1.9f) : View(ctx) {

    companion object {
        const val HOME = 0
        const val PENCIL = 1
        const val PALETTE = 2
        const val GEAR = 3
        const val BOOK = 4
        const val CROWN = 5
        const val SHARE = 6
        const val INFO = 7
        const val GLOBE = 8
        const val SHIELD = 9
        const val STAR = 10
        const val RESET = 11
        const val TRASH = 12
        const val MIC = 13
        const val FONT = 14
        const val KEYBOARD = 15
    }

    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private fun poly(c: Canvas, vararg pts: Float, close: Boolean = false) {
        val p = Path()
        p.moveTo(pts[0], pts[1])
        var i = 2
        while (i + 1 < pts.size) {
            p.lineTo(pts[i], pts[i + 1])
            i += 2
        }
        if (close) p.close()
        c.drawPath(p, stroke)
    }

    override fun onDraw(c: Canvas) {
        val s = minOf(width, height) / 24f
        if (s <= 0f) return
        c.save()
        c.translate((width - 24f * s) / 2f, (height - 24f * s) / 2f)
        c.scale(s, s)
        stroke.color = tint
        stroke.strokeWidth = sw
        fill.color = tint
        when (kind) {
            HOME -> {
                poly(c, 3f, 11f, 12f, 3f, 21f, 11f)
                poly(c, 5f, 9.5f, 5f, 20f, 10f, 20f, 10f, 14f, 14f, 14f, 14f, 20f, 19f, 20f, 19f, 9.5f)
            }
            PENCIL -> {
                poly(c, 4f, 20f, 5f, 15f, 16f, 4f, 20f, 8f, 9f, 19f, close = true)
                poly(c, 13f, 7f, 17f, 11f)
            }
            PALETTE -> {
                c.drawCircle(12f, 12f, 9f, stroke)
                c.drawCircle(8f, 10.5f, 1.3f, fill)
                c.drawCircle(12f, 7.5f, 1.3f, fill)
                c.drawCircle(16f, 10.5f, 1.3f, fill)
                c.drawCircle(14.5f, 15.5f, 2.2f, stroke)
            }
            GEAR -> {
                c.drawCircle(12f, 12f, 3f, stroke)
                c.drawCircle(12f, 12f, 6.5f, stroke)
                stroke.strokeWidth = sw * 1.6f
                for (k in 0 until 8) {
                    val a = Math.toRadians(k * 45.0)
                    val x1 = (12 + 6.5 * Math.cos(a)).toFloat()
                    val y1 = (12 + 6.5 * Math.sin(a)).toFloat()
                    val x2 = (12 + 9.6 * Math.cos(a)).toFloat()
                    val y2 = (12 + 9.6 * Math.sin(a)).toFloat()
                    c.drawLine(x1, y1, x2, y2, stroke)
                }
                stroke.strokeWidth = sw
            }
            BOOK -> {
                poly(c, 4f, 5f, 10.5f, 5f, 12f, 6.5f, 12f, 20f, 10.5f, 18.5f, 4f, 18.5f, close = true)
                poly(c, 20f, 5f, 13.5f, 5f, 12f, 6.5f)
                poly(c, 12f, 20f, 13.5f, 18.5f, 20f, 18.5f, 20f, 5f)
            }
            CROWN -> {
                poly(c, 3f, 17f, 3f, 7f, 8f, 12f, 12f, 5f, 16f, 12f, 21f, 7f, 21f, 17f, close = true)
                poly(c, 3f, 20.5f, 21f, 20.5f)
            }
            SHARE -> {
                c.drawCircle(6f, 12f, 2.6f, stroke)
                c.drawCircle(18f, 5.5f, 2.6f, stroke)
                c.drawCircle(18f, 18.5f, 2.6f, stroke)
                poly(c, 8.3f, 10.8f, 15.7f, 6.8f)
                poly(c, 8.3f, 13.2f, 15.7f, 17.2f)
            }
            INFO -> {
                c.drawCircle(12f, 12f, 9f, stroke)
                poly(c, 12f, 11f, 12f, 17f)
                c.drawCircle(12f, 7.6f, 1.2f, fill)
            }
            GLOBE -> {
                c.drawCircle(12f, 12f, 9f, stroke)
                c.drawOval(RectF(8f, 3f, 16f, 21f), stroke)
                poly(c, 3f, 12f, 21f, 12f)
            }
            SHIELD -> {
                poly(c, 12f, 3f, 20f, 6f, 20f, 12f, 12f, 21f, 4f, 12f, 4f, 6f, close = true)
                poly(c, 8.5f, 12f, 11f, 14.5f, 15.5f, 9.5f)
            }
            STAR -> {
                val p = Path()
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) 9.5 else 4.2
                    val a = Math.toRadians(-90.0 + i * 36.0)
                    val x = (12 + r * Math.cos(a)).toFloat()
                    val y = (12.6 + r * Math.sin(a)).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                c.drawPath(p, stroke)
            }
            RESET -> {
                c.drawArc(RectF(5f, 5f, 19f, 19f), -40f, 300f, false, stroke)
                poly(c, 17.4f, 3.2f, 17.4f, 7.6f, 13f, 7.6f)
            }
            MIC -> {
                c.drawRoundRect(RectF(9f, 3f, 15f, 13.5f), 3f, 3f, stroke)
                c.drawArc(RectF(6f, 8f, 18f, 18f), 0f, 180f, false, stroke)
                poly(c, 12f, 18f, 12f, 21f)
                poly(c, 9f, 21f, 15f, 21f)
            }
            FONT -> {
                val tp = Paint(Paint.ANTI_ALIAS_FLAG)
                tp.color = tint
                tp.textAlign = Paint.Align.CENTER
                tp.typeface = android.graphics.Typeface.DEFAULT_BOLD
                tp.textSize = 22f
                c.drawText("ፎ", 12f, 19.4f, tp)
            }
            KEYBOARD -> {
                c.drawRoundRect(RectF(2f, 6f, 22f, 18f), 2.5f, 2.5f, stroke)
                for (x in floatArrayOf(6f, 10f, 14f, 18f)) c.drawCircle(x, 10f, 0.9f, fill)
                for (x in floatArrayOf(8f, 12f, 16f)) c.drawCircle(x, 13f, 0.9f, fill)
                poly(c, 8f, 15.6f, 16f, 15.6f)
            }
            TRASH -> {
                c.drawRoundRect(RectF(6f, 8f, 18f, 21f), 2f, 2f, stroke)
                poly(c, 4f, 6f, 20f, 6f)
                poly(c, 9f, 6f, 9f, 3.5f, 15f, 3.5f, 15f, 6f)
                poly(c, 10f, 11f, 10f, 18f)
                poly(c, 14f, 11f, 14f, 18f)
            }
        }
        c.restore()
    }
}
