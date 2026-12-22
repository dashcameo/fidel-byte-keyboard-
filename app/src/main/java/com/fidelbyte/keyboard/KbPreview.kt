package com.fidelbyte.keyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View

/** A realistic keyboard picture drawn with a theme's colours (suggestion strip, key rows, space bar, enter key). */
class KbPreview(
    ctx: Context,
    private val bg: Int,
    private val key: Int,
    private val tx: Int,
    private val acc: Int,
    private val strip: Boolean = true
) : View(ctx) {

    private class Cell(val label: String, val w: Float, val kind: Int)

    // kinds: 0 letter, 1 special, 2 accent, 3 spacer, 4 space bar, 5 shift, 6 backspace, 7 enter
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val ln = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private fun mix(a: Int, b: Int, f: Float): Int {
        val r = Color.red(a) + ((Color.red(b) - Color.red(a)) * f).toInt()
        val g = Color.green(a) + ((Color.green(b) - Color.green(a)) * f).toInt()
        val bl = Color.blue(a) + ((Color.blue(b) - Color.blue(a)) * f).toInt()
        return Color.rgb(r, g, bl)
    }

    private fun isLight(c: Int): Boolean =
        (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) > 150

    private fun letters(s: String): List<Cell> = s.map { Cell(it.toString(), 1f, 0) }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val u = h / (if (strip) 132f else 113f)   // design unit
        val pad = 5f * u
        val gap = 2.6f * u

        p.style = Paint.Style.FILL
        p.color = bg
        c.drawRoundRect(RectF(0f, 0f, w, h), 11f * u, 11f * u, p)

        // suggestion strip
        val stripH = if (strip) 19f * u else 0f
        if (strip) {
            val words = arrayOf("ሰላም", "እንዴት", "ደህና")
            t.textSize = stripH * 0.50f
            for (i in 0..2) {
                val cx = pad + (w - 2 * pad) * (i + 0.5f) / 3f
                t.color = tx
                t.alpha = if (i == 1) 255 else 150
                c.drawText(words[i], cx, pad + stripH * 0.70f, t)
            }
            ln.color = mix(bg, tx, 0.28f)
            ln.strokeWidth = 0.9f * u
            for (i in 1..2) {
                val x = pad + (w - 2 * pad) * i / 3f
                c.drawLine(x, pad + stripH * 0.22f, x, pad + stripH * 0.82f, ln)
            }
        }

        val gaps = if (strip) 4 else 3
        val rowH = (h - pad * 2 - stripH - gap * gaps) / 4f
        var y = pad + stripH + (if (strip) gap else 0f)
        val left = pad
        val right = w - pad

        drawRow(c, y, rowH, letters("ሀለመረሰሸቀበተ"), left, right, gap, u)
        y += rowH + gap
        val r2 = ArrayList<Cell>()
        r2.add(Cell("", 0.5f, 3))
        r2.addAll(letters("ነአከወዘየደጀ"))
        r2.add(Cell("", 0.5f, 3))
        drawRow(c, y, rowH, r2, left, right, gap, u)
        y += rowH + gap
        val r3 = ArrayList<Cell>()
        r3.add(Cell("", 1.5f, 5))
        r3.addAll(letters("ገጠፈፐጸ"))
        r3.add(Cell("", 1.5f, 6))
        drawRow(c, y, rowH, r3, left, right, gap, u)
        y += rowH + gap
        val r4 = listOf(
            Cell("?123", 1.6f, 1),
            Cell(",", 1f, 0),
            Cell("ፊደል", 4.6f, 4),
            Cell("።", 1f, 0),
            Cell("", 1.8f, 7)
        )
        drawRow(c, y, rowH, r4, left, right, gap, u)
    }

    private fun drawRow(c: Canvas, y: Float, rowH: Float, cells: List<Cell>, left: Float, right: Float, gap: Float, u: Float) {
        var total = 0f
        for (cell in cells) total += cell.w
        val unitW = (right - left - gap * (cells.size - 1)) / total
        var x = left
        for (cell in cells) {
            val kw = unitW * cell.w
            if (cell.kind != 3) {
                val fill = when (cell.kind) {
                    2, 7 -> acc
                    1, 5, 6 -> mix(key, tx, 0.14f)
                    else -> key
                }
                val r = RectF(x, y, x + kw, y + rowH)
                p.style = Paint.Style.FILL
                p.color = mix(fill, Color.BLACK, 0.28f)
                c.drawRoundRect(RectF(r.left, r.top + 1.3f * u, r.right, r.bottom + 1.3f * u), 3.6f * u, 3.6f * u, p)
                p.color = fill
                c.drawRoundRect(r, 3.6f * u, 3.6f * u, p)

                val ink = if (cell.kind == 7 || cell.kind == 2) (if (isLight(acc)) 0xFF111111.toInt() else Color.WHITE) else tx
                val cx = (r.left + r.right) / 2f
                val cy = (r.top + r.bottom) / 2f
                when (cell.kind) {
                    5, 6, 7 -> drawIcon(c, cell.kind, cx, cy, rowH * 0.2f, ink, u)
                    else -> {
                        t.color = ink
                        t.alpha = if (cell.kind == 4) 150 else 255
                        t.textSize = minOf(rowH * 0.5f, kw * 0.62f)
                        if (cell.kind == 4) t.textSize = rowH * 0.36f
                        if (cell.label == "?123") t.textSize = rowH * 0.30f
                        c.drawText(cell.label, cx, cy + t.textSize * 0.34f, t)
                    }
                }
            }
            x += kw + gap
        }
    }

    private fun drawIcon(c: Canvas, kind: Int, cx: Float, cy: Float, s: Float, color: Int, u: Float) {
        ln.color = color
        ln.strokeWidth = 1.6f * u
        when (kind) {
            5 -> {   // shift: arrow up
                c.drawLine(cx - s, cy, cx, cy - s, ln)
                c.drawLine(cx, cy - s, cx + s, cy, ln)
                c.drawLine(cx, cy - s, cx, cy + s, ln)
            }
            6 -> {   // backspace: arrow left
                c.drawLine(cx + s, cy, cx - s, cy, ln)
                c.drawLine(cx - s + s * 0.7f, cy - s * 0.7f, cx - s, cy, ln)
                c.drawLine(cx - s, cy, cx - s + s * 0.7f, cy + s * 0.7f, ln)
            }
            else -> { // enter: corner arrow
                c.drawLine(cx + s, cy - s * 0.7f, cx + s, cy + s * 0.3f, ln)
                c.drawLine(cx + s, cy + s * 0.3f, cx - s, cy + s * 0.3f, ln)
                c.drawLine(cx - s + s * 0.7f, cy - s * 0.4f, cx - s, cy + s * 0.3f, ln)
                c.drawLine(cx - s, cy + s * 0.3f, cx - s + s * 0.7f, cy + s, ln)
            }
        }
    }
}
