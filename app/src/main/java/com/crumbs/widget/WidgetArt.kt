package com.crumbs.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.crumbs.R
import com.crumbs.payments.Ledger
import com.crumbs.payments.Money
import com.crumbs.shelf.Shelf
import java.util.Locale
import kotlin.math.min

/**
 * Draws the widget as a picture, because a widget's own text views cannot use the app's fonts.
 *
 * The layout is designed on a 300 by 150 grid and scaled to whatever size the launcher gives.
 */
object WidgetArt {
    private const val PAPER = 0xFFFAF8F1.toInt()
    private const val INK = 0xFF171614.toInt()
    private const val INK_FADED = 0xFF6B675E.toInt()
    private const val RULE = 0xFFB4AFA3.toInt()
    private const val HIGHLIGHTER = 0xFFFFE04A.toInt()
    private const val STAMP = 0xFFD4402B.toInt()

    private const val GRID_WIDTH = 300f
    private const val GRID_HEIGHT = 150f

    fun draw(context: Context, width: Int, height: Int, ledger: Ledger): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val display = ResourcesCompat.getFont(context, R.font.caprasimo_regular) ?: Typeface.SERIF
        val mono = ResourcesCompat.getFont(context, R.font.ibm_plex_mono_regular) ?: Typeface.MONOSPACE
        val monoStrong = ResourcesCompat.getFont(context, R.font.ibm_plex_mono_semibold) ?: Typeface.MONOSPACE

        paper(canvas, width.toFloat(), height.toFloat(), context.resources.displayMetrics.density)

        // Everything below is in grid units.
        val scale = min(width / GRID_WIDTH, height / GRID_HEIGHT)
        canvas.save()
        canvas.translate((width - GRID_WIDTH * scale) / 2f, (height - GRID_HEIGHT * scale) / 2f)
        canvas.scale(scale, scale)
        val left = 16f
        val right = GRID_WIDTH - 16f

        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK }
        canvas.drawText("Crumbs", left, 38f, ink.font(display, 27f))
        stamp(canvas, right, 20f, monoStrong)

        val waiting = ledger.crumbs.filter { it.sweptIn == null }.sumOf { it.cents.toLong() }
        row(canvas, 68f, "CRUMBS WAITING", Money.dollars(waiting), mono, monoStrong, highlight = waiting > 0)
        val shelf = ledger.shelf
        row(canvas, 92f, "SHELF WORTH", shelf?.let { worth(it.valueUsd) } ?: "$0.00", mono, monoStrong, highlight = false)

        val rows = shelf?.rows.orEmpty()
        if (rows.isEmpty()) {
            canvas.drawText("Sweep your crumbs to fill the shelf.", left, 124f, Paint(ink).font(mono, 10.5f).tint(INK_FADED))
        } else {
            var x = left
            rows.take(5).forEach { monogram(canvas, x, 108f, Shelf.monogram(it.company), display); x += 30f }
            if (rows.size > 5) canvas.drawText("+${rows.size - 5}", x + 2f, 127f, Paint(ink).font(monoStrong, 12f))
            val count = if (rows.size == 1) "1 COMPANY" else "${rows.size} COMPANIES"
            val note = Paint(ink).font(mono, 10.5f).tint(INK_FADED).apply { textAlign = Paint.Align.RIGHT }
            if (rows.size <= 4) canvas.drawText(count, right, 127f, note)
        }
        canvas.restore()
        return bitmap
    }

    /** The slip of paper, with the torn edge along the bottom. */
    private fun paper(canvas: Canvas, width: Float, height: Float, density: Float) {
        val tooth = 9f * density
        val depth = 5f * density
        val teeth = (width / tooth).toInt().coerceAtLeast(1)
        val step = width / teeth
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(width, 0f)
            lineTo(width, height - depth)
            for (i in teeth downTo 1) {
                lineTo((i - 0.5f) * step, height)
                lineTo((i - 1f) * step, height - depth)
            }
            close()
        }
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PAPER })
    }

    /** A label, a dotted leader and a value, like a line on the receipt. */
    private fun row(canvas: Canvas, baseline: Float, label: String, value: String, mono: Typeface, strong: Typeface, highlight: Boolean) {
        val left = 16f
        val right = GRID_WIDTH - 16f
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK }.font(mono, 13f)
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; textAlign = Paint.Align.RIGHT }.font(strong, 15f)
        val valueWidth = valuePaint.measureText(value)
        if (highlight) {
            canvas.drawRect(right - valueWidth - 3f, baseline - 13.5f, right + 3f, baseline + 3.5f, Paint().apply { color = HIGHLIGHTER })
        }
        canvas.drawText(label, left, baseline, labelPaint)
        canvas.drawText(value, right, baseline, valuePaint)
        val dots = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = RULE }
        var x = left + labelPaint.measureText(label) + 7f
        while (x < right - valueWidth - 8f) {
            canvas.drawCircle(x, baseline - 1f, 0.75f, dots)
            x += 4.5f
        }
    }

    private fun monogram(canvas: Canvas, x: Float, top: Float, letter: String, display: Typeface) {
        val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; style = Paint.Style.STROKE; strokeWidth = 1.3f }
        canvas.drawRoundRect(x, top, x + 25f, top + 25f, 2f, 2f, box)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; textAlign = Paint.Align.CENTER }.font(display, 15f)
        canvas.drawText(letter, x + 12.5f, top + 18f, text)
    }

    /** The red rubber stamp that says these are practice tokens, tilted like the one in the app. */
    private fun stamp(canvas: Canvas, right: Float, top: Float, strong: Typeface) {
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = STAMP; textAlign = Paint.Align.CENTER; letterSpacing = 0.06f }.font(strong, 8.5f)
        val label = "PRACTICE TOKENS"
        val width = text.measureText(label) + 12f
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = STAMP; style = Paint.Style.STROKE; strokeWidth = 1.4f }
        canvas.save()
        canvas.rotate(-5f, right - width / 2f, top + 9f)
        canvas.drawRoundRect(right - width, top, right, top + 18f, 2f, 2f, border)
        canvas.drawText(label, right - width / 2f, top + 12.2f, text)
        canvas.restore()
    }

    private fun worth(usd: Double): String = "$" + String.format(Locale.US, if (usd > 0 && usd < 1) "%.4f" else "%,.2f", usd)

    private fun Paint.font(typeface: Typeface, size: Float): Paint = apply { this.typeface = typeface; textSize = size }

    private fun Paint.tint(color: Int): Paint = apply { this.color = color }
}
