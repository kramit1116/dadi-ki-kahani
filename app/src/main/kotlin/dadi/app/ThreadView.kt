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
    /** Where the marks are, 0 to 1: a knot in the thread. */
    var knots: List<Float> = emptyList()
        set(v) { field = v; invalidate() }
    var onTouch: ((Float) -> Unit)? = null

    private val step get() = dp(7).toFloat()
    private val rowHeight get() = dp(38).toFloat()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }

    private var per = 48
    private val knot = Paint(Paint.ANTI_ALIAS_FLAG)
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
        for (at in knots) {
            if (heights.isEmpty()) break
            val i = Stitches.knot((at * 1_000_000).toLong(), 1_000_000, heights.size)
            if (i < first) continue
            val x = (i % per) * step + step * 0.5f
            val y = ((i - first) / per) * rowHeight + rowHeight / 2
            knot.color = Look.COTTON
            canvas.drawCircle(x, y, dp(7).toFloat(), knot)
            knot.color = if (i < done) dye else Look.QUIET
            canvas.drawCircle(x, y, dp(5).toFloat(), knot)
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

/**
 * The quilt as far as it has been sewn, the newest patch last. When `lay` is true that patch comes down into its
 * place, once. A patch is the speaker's thread, the story's number and the first moments of the voice.
 */
class QuiltView(context: Context, private val patches: List<Triple<Int, Int, ByteArray>>, private val lay: Boolean) : View(context) {
    private val across = 4
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var at = if (lay) 0f else 1f
    private val animator = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 900; startDelay = 200
        interpolator = android.view.animation.DecelerateInterpolator()
        addUpdateListener { at = it.animatedValue as Float; invalidate() }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (lay) animator.start() }
    override fun onDetachedFromWindow() { animator.cancel(); super.onDetachedFromWindow() }

    private val side get() = (width - dp(8) * (across - 1)) / across.toFloat()
    private val headroom get() = dp(20).toFloat()

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec)
        val rows = (patches.size + across - 1) / across
        val tall = (w - dp(8) * (across - 1)) / across.toFloat()
        setMeasuredDimension(w, (headroom + rows * tall + (rows - 1) * dp(8)).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        patches.forEachIndexed { i, (dye, number, levels) ->
            val x = (i % across) * (side + dp(8))
            val y = headroom + (i / across) * (side + dp(8))
            canvas.save()
            var alpha = 255
            if (i == patches.lastIndex && at < 1f) {
                val left = 1f - at
                canvas.translate(0f, -headroom * left)
                canvas.scale(1f + 0.18f * left, 1f + 0.18f * left, x + side / 2, y + side / 2)
                canvas.rotate(-7f * left, x + side / 2, y + side / 2)
                alpha = (255 * minOf(1f, at * 2)).toInt()
            }
            paint.style = Paint.Style.FILL; paint.pathEffect = null
            paint.color = Look.CLOTHS[dye]; paint.alpha = alpha
            canvas.drawRect(x, y, x + side, y + side, paint)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = dp(2).toFloat()
            paint.color = Look.DYES[dye]; paint.alpha = alpha
            paint.pathEffect = android.graphics.DashPathEffect(floatArrayOf(dp(6).toFloat(), dp(4).toFloat()), 0f)
            canvas.drawRect(x + dp(4), y + dp(4), x + side - dp(4), y + side - dp(4), paint)
            paint.pathEffect = null
            paint.style = Paint.Style.FILL; paint.typeface = Look.face(context); paint.textSize = side * 0.3f
            canvas.drawText("$number", x + dp(10), y + side * 0.38f, paint)
            paint.strokeCap = Paint.Cap.ROUND
            val step = (side - dp(20)) / 12
            Stitches.heights(levels).toList().take(24).chunked(12).forEachIndexed { r, row ->
                val mid = y + side * (0.57f + 0.22f * r)
                row.forEachIndexed { k, v ->
                    val sx = x + dp(10) + k * step
                    val h = v * side * 0.09f
                    if (h < 1f) canvas.drawLine(sx, mid, sx + step * 0.6f, mid, paint) else canvas.drawLine(sx, mid + h, sx + step * 0.5f, mid - h, paint)
                }
            }
            canvas.restore()
        }
    }

    companion object {
        /** How long the laying takes, in milliseconds. */
        const val LAYING = 1100L
    }
}
