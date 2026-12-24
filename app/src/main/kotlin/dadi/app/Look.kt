package dadi.app

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.io.File

/** Old cloth and four threads. */
object Look {
    val SHEET = Color.parseColor("#e0d3b8")
    val COTTON = Color.parseColor("#f3e8d6")
    val WORDS = Color.parseColor("#2b2320")
    val QUIET = Color.parseColor("#4a3b32")
    val MADDER = Color.parseColor("#a83a2c")
    val INDIGO = Color.parseColor("#27466b")
    val CHALK = Color.parseColor("#b9a27a")
    val NIGHT = Color.parseColor("#1e1915")
    /** Threads and cloths, one of each for a speaker. Turmeric is darkened so that it can be read. */
    val DYES = intArrayOf(MADDER, INDIGO, Color.parseColor("#8f5a08"), Color.parseColor("#3f6146"))
    val CLOTHS = intArrayOf(Color.parseColor("#f1e4cb"), Color.parseColor("#e9dcc6"), Color.parseColor("#f3e8d6"), Color.parseColor("#e6dfc9"))

    private var face: Typeface? = null

    /** Where the type comes from: the app's assets, or a file in the build that has none. */
    var font: (Context) -> Typeface? = { c -> runCatching { Typeface.createFromAsset(c.assets, "fonts/tiro.ttf") }.getOrNull() }

    fun face(c: Context): Typeface = face ?: (font(c) ?: Typeface.SERIF).also { face = it }

    private var weave: Bitmap? = null

    /** A weave one can hardly see, under everything. */
    fun cloth(c: Context, colour: Int, stitched: Boolean = false, edge: Int = MADDER): android.graphics.drawable.Drawable {
        val tile = weave ?: Bitmap.createBitmap(6, 6, Bitmap.Config.ARGB_8888).also { b ->
            val canvas = Canvas(b)
            val p = Paint().apply { color = 0x10704f28 }
            canvas.drawRect(0f, 0f, 6f, 2f, p)
            canvas.drawRect(0f, 0f, 2f, 6f, p)
            weave = b
        }
        val threads = BitmapDrawable(c.resources, tile).apply { setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) }
        val layers = arrayListOf(GradientDrawable().apply { setColor(colour) }, threads)
        if (!stitched) return LayerDrawable(layers.toTypedArray())
        val sewn = GradientDrawable().apply { setColor(Color.TRANSPARENT); setStroke(c.dp(2), edge, c.dp(8).toFloat(), c.dp(6).toFloat()) }
        return LayerDrawable((layers + sewn).toTypedArray()).apply { setLayerInset(2, c.dp(6), c.dp(6), c.dp(6), c.dp(6)) }
    }
}

fun Context.dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()
fun View.dp(v: Int) = context.dp(v)

fun Context.text(value: CharSequence, sp: Int, colour: Int = Look.WORDS, centre: Boolean = false) = TextView(this).apply {
    text = value
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sp.toFloat())
    setTextColor(colour)
    typeface = Look.face(context)
    setLineSpacing(0f, 1.12f)
    if (centre) gravity = Gravity.CENTER_HORIZONTAL
}

fun <T : TextView> T.heading(): T {
    if (android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
    return this
}

/**
 * A button is words, at least 56 dp high. Filled for the one thing to do, stitched round for the others,
 * plain underlined words for the small ones.
 */
fun Context.button(label: String, fill: Int = 0, colour: Int = if (fill == 0) Look.WORDS else Look.COTTON, sp: Int = 21, plain: Boolean = false, click: () -> Unit) = Button(this).apply {
    text = label
    isAllCaps = false
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sp.toFloat())
    setTextColor(colour)
    typeface = Look.face(context)
    setLineSpacing(0f, 1.18f)
    stateListAnimator = null
    val shape = GradientDrawable().apply {
        cornerRadius = dp(6).toFloat()
        setColor(if (fill == 0) Color.TRANSPARENT else fill)
        if (fill == 0 && !plain) setStroke(dp(2), colour, dp(7).toFloat(), dp(4).toFloat())
    }
    val focus = android.graphics.drawable.StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_focused), GradientDrawable().apply { setColor(Color.TRANSPARENT); setStroke(dp(4), Look.INDIGO) })
        addState(intArrayOf(), GradientDrawable().apply { setColor(Color.TRANSPARENT) })
    }
    background = RippleDrawable(ColorStateList.valueOf(0x33000000), LayerDrawable(arrayOf(shape, focus)), GradientDrawable().apply { setColor(Color.BLACK) })
    if (plain) paintFlags = paintFlags or Paint.UNDERLINE_TEXT_FLAG
    minimumHeight = dp(56); minHeight = dp(56); minimumWidth = 0; minWidth = 0
    setPadding(dp(16), dp(10), dp(16), dp(10))
    setOnClickListener { click() }
}

fun Context.column(vararg children: View?) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    children.forEach { if (it != null) addView(it) }
}

/** Side by side, sharing the width. */
fun Context.row(vararg children: View) = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    isBaselineAligned = false
    children.forEachIndexed { i, v -> addView(v, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply { if (i > 0) leftMargin = dp(8) }) }
}

fun <T : View> T.top(dp: Int): T {
    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = context.dp(dp) }
    return this
}

/** A photo from disk, turned upright, no larger than needed. */
fun bitmap(file: File, maxSide: Int = 1600): Bitmap? {
    if (!file.isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
    return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
}
