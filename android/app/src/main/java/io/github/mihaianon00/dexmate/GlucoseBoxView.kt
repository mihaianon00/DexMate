package io.github.mihaianon00.dexmate

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import io.github.mihaianon00.dexmate.core.Colors

/**
 * The desktop widget's layout (dexmate_view.CompactView), drawn in a 250x90 unit grid scaled to
 * the view: age + clock on top, big value with trend arrow and delta, a separator, then the
 * 15-minute prediction and the reading time.
 */
class GlucoseBoxView(context: Context) : View(context) {
    var age = "--"
    var ageWarn = false
    var clock = ""
    var value = "--"
    var valueColor = Colors.FG
    var arrow = ""
    var arrowColor = Colors.FG
    var delta = ""
    var prediction = ""
    var readingTime = ""

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()

    override fun onDraw(canvas: Canvas) {
        val u = height / 90f
        canvas.save()
        canvas.scale(u, u)

        box.set(1f, 1f, 249f, 89f)
        paint.style = Paint.Style.FILL
        paint.color = Colors.BG
        canvas.drawRoundRect(box, 12f, 12f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = Colors.OUTLINE
        canvas.drawRoundRect(box, 12f, 12f, paint)
        paint.style = Paint.Style.FILL

        drawText(canvas, age, 12f, 8f, SMALL, true, if (ageWarn) Colors.HIGH else Colors.FG, Anchor.TOP, false)
        drawText(canvas, clock, 238f, 8f, SMALL, true, Colors.FG, Anchor.TOP, true)

        val valueRight = 12f + drawText(canvas, value, 12f, 57f, VALUE, true, valueColor, Anchor.MIDDLE, false)
        drawText(canvas, arrow, valueRight + 6f, 57f, ARROW, true, arrowColor, Anchor.BOTTOM, false)
        drawText(canvas, delta, valueRight + 6f, 57f, DELTA, true, arrowColor, Anchor.TOP, false)

        paint.color = Colors.MUTED
        canvas.drawLine(SEPARATOR, 36f, SEPARATOR, 80f, paint)
        drawText(canvas, prediction, SEPARATOR + 10f, 47f, SMALL, true, Colors.FG, Anchor.MIDDLE, false)
        drawText(canvas, readingTime, SEPARATOR + 10f, 69f, SMALL, false, Colors.MUTED, Anchor.MIDDLE, false)

        canvas.restore()
    }

    private enum class Anchor { TOP, MIDDLE, BOTTOM }

    /** Draws [s] anchored at (x, y) in grid units; returns its width. */
    private fun drawText(
        canvas: Canvas, s: String, x: Float, y: Float, size: Float, bold: Boolean, color: Int,
        anchor: Anchor, rightAligned: Boolean,
    ): Float {
        paint.textSize = size
        paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        paint.color = color
        paint.textAlign = if (rightAligned) Paint.Align.RIGHT else Paint.Align.LEFT
        val fm = paint.fontMetrics
        val baseline = when (anchor) {
            Anchor.TOP -> y - fm.ascent
            Anchor.MIDDLE -> y - (fm.ascent + fm.descent) / 2
            Anchor.BOTTOM -> y - fm.descent
        }
        canvas.drawText(s, x, baseline, paint)
        return paint.measureText(s)
    }

    private companion object {
        // Desktop font sizes (Tk points at 96 dpi) in grid units
        const val SMALL = 13.3f
        const val VALUE = 40f
        const val ARROW = 18.7f
        const val DELTA = 14.7f
        const val SEPARATOR = 142f
    }
}
