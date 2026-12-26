package dadi.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import dadi.core.Quilt
import dadi.core.Stitches
import dadi.core.Story
import dadi.core.Vault
import dadi.core.clock
import dadi.core.dyeOf
import dadi.core.title
import java.io.OutputStream

/** The book: A4, one person after another, each story with its number in large figures and her voice as stitches. */
class Book(private val context: Context, private val vault: Vault, private val quilt: Quilt) {
    fun interface Page {
        fun canvas(): Canvas
    }

    private val width = 595
    private val height = 842
    private val left = 54f
    private val wide = width - 108f

    /** A thing that is never cut in two: a line of words, a row of stitches, a photo. */
    private class Piece(val height: Float, val draw: (Canvas, Float) -> Unit)

    private val top = 60f
    private val bottom = height - 62f
    private val inset = 16f

    /**
     * Draws the pages; `next` ends the page before and gives a new one. The cover is a quilt of every voice. After it,
     * each person begins a page, and each story is one patch of cloth that is not broken over two pages unless it is
     * longer than a page.
     */
    fun draw(next: Page) {
        val stories = quilt.stories.sortedWith(compareBy({ it.told }, { it.number }, { it.id }))
        var number = 1
        var canvas = next.canvas()
        cover(canvas, stories)
        var y = top
        fun turn() {
            canvas = next.canvas()
            y = top
            val paint = paint(10f, Look.QUIET).apply { textAlign = Paint.Align.CENTER }
            canvas.drawText("${++number}", width / 2f, height - 30f, paint)
        }

        for (person in stories.map { it.person }.distinct()) {
            turn()
            val p = quilt.person(person)
            val head = ArrayList<Piece>()
            head += words(p?.name.orEmpty(), 28f, gap = 2f)
            head += words(listOfNotNull(p?.call?.takeIf { it.isNotEmpty() }, p?.born?.toString(), p?.language?.takeIf { it.isNotEmpty() }).joinToString(" · "), 13f, Look.QUIET, gap = 10f)
            p?.photo?.let { name -> picture(name, 0f, wide, 180f)?.let { head += it } }
            for (piece in head) { piece.draw(canvas, y); y += piece.height }
            y += 10f

            for (s in stories.filter { it.person == person }) {
                val dye = dyeOf(quilt, person)
                val pieces = patch(s, dye)
                var from = 0
                val whole = pieces.sumOf { it.height.toDouble() }.toFloat() + inset * 2
                if (y + whole > bottom && whole <= bottom - top) turn()
                while (from < pieces.size) {
                    var to = from
                    var tall = inset * 2
                    while (to < pieces.size && y + tall + pieces[to].height <= bottom) tall += pieces[to++].height
                    if (to == from) {
                        // Nothing fits here: go on over the page. A piece is never taller than an empty one.
                        if (y > top) { turn(); continue }
                        tall += pieces[to++].height
                    }
                    cloth(canvas, RectF(left - 8, y, left + wide + 8, y + tall), dye)
                    var at = y + inset
                    for (piece in pieces.subList(from, to)) { piece.draw(canvas, at); at += piece.height }
                    y += tall + 14f
                    from = to
                    if (from < pieces.size) turn()
                }
            }
        }
    }

    private fun paint(size: Float, colour: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; color = colour; typeface = Look.face(context) }

    /** A patch of old cloth with running stitch round it. */
    private fun cloth(canvas: Canvas, r: RectF, dye: Int) {
        canvas.drawRect(r, Paint().apply { color = Look.CLOTHS[dye] })
        val thread = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Look.DYES[dye]; style = Paint.Style.STROKE; strokeWidth = 1.2f; pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
        }
        canvas.drawRect(r.left + 5, r.top + 5, r.right - 5, r.bottom - 5, thread)
    }

    /** One piece for every line, so that a long paragraph can go on over the page. */
    private fun words(text: String, size: Float, colour: Int = Look.WORDS, indent: Float = 0f, gap: Float = 6f, wide: Float = this.wide): List<Piece> {
        if (text.isBlank()) return emptyList()
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint(size, colour), (wide - indent).toInt()).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(1f, 1.12f).build()
        return (0 until layout.lineCount).map { line ->
            val from = layout.getLineTop(line)
            val to = layout.getLineBottom(line)
            Piece(to - from + if (line == layout.lineCount - 1) gap else 0f) { canvas, y ->
                canvas.save()
                canvas.translate(left + indent, y - from)
                canvas.clipRect(0, from, (wide - indent).toInt(), to)
                layout.draw(canvas)
                canvas.restore()
            }
        }
    }

    private fun patch(s: Story, dye: Int): List<Piece> {
        val inside = wide - inset
        val told = ArrayList<Piece>()
        fun add(text: String, size: Float, colour: Int = Look.WORDS, gap: Float = 4f) { told += words(text, size, colour, NUMBER, gap, inside) }
        add(s.questionHi.ifEmpty { if (s.consent) "पहले पूछा" else "उन्होंने बस बोलना शुरू किया" }, 17f, gap = 0f)
        add(s.questionEn.ifEmpty { if (s.consent) "First, we asked" else "They just began to talk" }, 12f, Look.QUIET, gap = 2f)
        add("${s.told} · ${clock(s.ms)}", 11f, Look.QUIET)
        for (m in s.marks) add("${clock(m.ms)}  ${m.label}", 12f, gap = 0f)
        add(s.words, 13f)

        // The number sits beside the question, as large as the two languages together.
        val first = told.first()
        told[0] = Piece(first.height) { canvas, y ->
            canvas.drawText(if (s.consent) "0" else "${s.number}", left + inset / 2, y + 32, paint(40f, Look.DYES[dye]))
            first.draw(canvas, y)
        }
        s.photo?.let { name -> picture(name, inset / 2, inside, 180f)?.let { told += it } }
        told += thread(s, dye)
        return told
    }

    private fun picture(name: String, indent: Float, wide: Float, tall: Float): Piece? {
        val b = bitmap(vault.photo(name), 900) ?: return null
        val scale = minOf(wide / b.width, tall / b.height)
        return Piece(b.height * scale + 12) { canvas, y ->
            canvas.drawBitmap(b, null, RectF(left + indent, y + 4, left + indent + b.width * scale, y + 4 + b.height * scale), Paint(Paint.FILTER_BITMAP_FLAG))
        }
    }

    /** At most three rows, so that a long story does not fill pages: each stitch is then the middle of a few. */
    private fun thread(s: Story, dye: Int): List<Piece> {
        val all = Stitches.heights(Stitches.decode(s.stitches))
        if (all.isEmpty()) return emptyList()
        val per = 96
        val group = maxOf(1, (all.size + per * 3 - 1) / (per * 3))
        return all.toList().chunked(group).map { it.max() }.chunked(per).map { row ->
            Piece(28f) { canvas, y -> stitches(canvas, row, left + inset / 2, y + 14, (wide - inset) / per, 11f, dye, 1.5f) }
        }
    }

    private fun stitches(canvas: Canvas, heights: List<Float>, from: Float, mid: Float, step: Float, tall: Float, dye: Int, thick: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Look.DYES[dye]; strokeWidth = thick; strokeCap = Paint.Cap.ROUND }
        heights.forEachIndexed { i, v ->
            val x = from + i * step
            val h = v * tall
            if (h < 1) canvas.drawLine(x, mid, x + step * 0.6f, mid, paint) else canvas.drawLine(x, mid + h, x + step * 0.5f, mid - h, paint)
        }
    }

    /** The name, then a small patch of every story in its speaker's thread: the quilt as far as it has been sewn. */
    private fun cover(canvas: Canvas, stories: List<Story>) {
        var y = 90f
        val (hi, en) = title(quilt)
        for (piece in words(hi, 38f) + words(en, 18f, Look.QUIET, gap = 30f)) { piece.draw(canvas, y); y += piece.height }

        val across = 4
        val gap = 8f
        val side = (wide - gap * (across - 1)) / across
        val tall = 74f
        stories.take(across * 6).forEachIndexed { i, s ->
            val dye = dyeOf(quilt, s.person)
            val x = left + (i % across) * (side + gap)
            val at = y + (i / across) * (tall + gap)
            cloth(canvas, RectF(x, at, x + side, at + tall), dye)
            canvas.drawText(if (s.consent) "0" else "${s.number}", x + 12, at + 30, paint(22f, Look.DYES[dye]))
            // The first moments of this voice, two rows of them.
            Stitches.heights(Stitches.decode(s.stitches)).toList().take(56).chunked(28).forEachIndexed { r, row ->
                stitches(canvas, row, x + 12, at + 44 + r * 17, (side - 24) / 28, 7f, dye, 1.1f)
            }
        }

        val note = words("हर कहानी का एक नंबर है। फ़ोल्डर का पन्ना (index.html) खोलिए और वही नंबर सुनिए।", 15f) +
            words("Every story has a number. Open the page in the folder (index.html) and listen to that number.", 13f, Look.QUIET)
        var foot = bottom - note.sumOf { it.height.toDouble() }.toFloat()
        for (piece in note) { piece.draw(canvas, foot); foot += piece.height }
    }

    fun pdf(out: OutputStream) {
        val doc = PdfDocument()
        var page: PdfDocument.Page? = null
        var n = 0
        try {
            draw {
                page?.let(doc::finishPage)
                doc.startPage(PdfDocument.PageInfo.Builder(width, height, ++n).create()).also { page = it }.canvas
            }
            page?.let(doc::finishPage)
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    private companion object {
        /** Room for a story's number beside its words. */
        const val NUMBER = 62f
    }
}
