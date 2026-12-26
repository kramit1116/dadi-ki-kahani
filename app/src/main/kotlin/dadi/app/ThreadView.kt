package dadi.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import dadi.core.Stitches
import kotlin.math.ceil

/**
 * A voice as running stitch, eight to a second. What has been sewn is in the speaker's thread and what is still to
 * come is in chalk. Touch a stitch to hear from there. While recording, only the newest rows are shown.
 */
class ThreadView(context: Context, private val dye: Int, private val ground: Int = Look.CHALK, private val maxRows: Int = 0) : View(context) {
    var levels: ByteArray = ByteArray(0)
        set(v) { val rows = rows(); field = v; all = Stitches.heights(v); fit(); if (rows() != rows) requestLayout(); invalidate() }
    private var all = FloatArray(0)
    /** What is drawn: everything, or for a long story as much as fits in `maxRows`. */
    private var heights = FloatArray(0)
    private fun fit() { heights = if (maxRows > 0) Stitches.fit(all, per * maxRows) else all }
    /** 0 to 1. */
    var sewn = 1f
        set(v) { field = v; invalidate() }
    var keepRows = 0
    var onTouch: ((Float) -> Unit)? = null

    private val step get() = dp(7).toFloat()
    private val rowHeight get() = dp(38).toFloat()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }

    private var per = 48
    private fun rows(): Int {
        val rows = maxOf(1, ceil(heights.size / per.toFloat()).toInt())
        return if (keepRows > 0) keepRows else rows
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec)
        per = maxOf(8, (w / step).toInt())
        fit()
        setMeasuredDimension(w, (rows() * rowHeight).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        paint.strokeWidth = dp(5) / 2f
        val first = if (keepRows > 0) maxOf(0, ceil(heights.size / per.toFloat()).toInt() - keepRows) * per else 0
        val done = sewn * heights.size
        for (i in first until heights.size) {
            val x = (i % per) * step + step * 0.3f
            val y = ((i - first) / per) * rowHeight + rowHeight / 2
            paint.color = if (i < done) dye else ground
            val h = heights[i] * rowHeight * 0.4f
            if (h < dp(1)) canvas.drawLine(x, y, x + step * 0.55f, y, paint) else canvas.drawLine(x, y + h, x + step * 0.45f, y - h, paint)
        }
    }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val touched = onTouch ?: return false
        if (e.action == MotionEvent.ACTION_UP && heights.isNotEmpty()) {
            val i = (e.y / rowHeight).toInt() * per + e.x / step
            touched((i / heights.size).coerceIn(0f, 1f))
        }
        return true
    }
}

/** The dashed line a generation hangs from. */
class SewnLine(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Look.INDIGO; strokeWidth = dp(2).toFloat(); style = Paint.Style.STROKE
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(dp(8).toFloat(), dp(6).toFloat()), 0f)
    }
    override fun onDraw(canvas: Canvas) = canvas.drawLine(dp(8).toFloat(), 0f, dp(8).toFloat(), height.toFloat(), paint)
}
