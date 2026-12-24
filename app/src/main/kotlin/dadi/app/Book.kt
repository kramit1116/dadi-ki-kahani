package dadi.app

import android.content.Context
import android.graphics.Canvas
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

    /** Draws the pages; `next` ends the page before and gives a new one. */
    fun draw(next: Page) {
        var canvas = next.canvas()
        var y = 200f
        fun paragraph(text: String, size: Float, colour: Int = Look.WORDS, indent: Float = 0f, gap: Float = 6f) {
            if (text.isBlank()) return
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; color = colour; typeface = Look.face(context) }
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, (wide - indent).toInt()).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
            var line = 0
            // A long paragraph goes on over the page.
            while (line < layout.lineCount) {
                if (y + (layout.getLineBottom(line) - layout.getLineTop(line)) > height - 60) { canvas = next.canvas(); y = 60f }
                var last = line
                while (last + 1 < layout.lineCount && y + layout.getLineBottom(last + 1) - layout.getLineTop(line) <= height - 60) last++
                val top = layout.getLineTop(line)
                val bottom = layout.getLineBottom(last)
                canvas.save()
                canvas.translate(left + indent, y - top)
                canvas.clipRect(0, top, (wide - indent).toInt(), bottom)
                layout.draw(canvas)
                canvas.restore()
                y += bottom - top
                line = last + 1
            }
            y += gap
        }
        val (hi, en) = title(quilt)
        paragraph(hi, 38f)
        paragraph(en, 18f, Look.QUIET, gap = 40f)
        paragraph("हर कहानी का एक नंबर है। फ़ोल्डर का पन्ना (index.html) खोलिए और वही नंबर सुनिए।", 15f)
        paragraph("Every story has a number. Open the page in the folder (index.html) and listen to that number.", 13f, Look.QUIET)

        val stories = quilt.stories.sortedWith(compareBy({ it.told }, { it.number }, { it.id }))
        for (person in stories.map { it.person }.distinct()) {
            canvas = next.canvas(); y = 60f
            val p = quilt.person(person)
            paragraph(p?.name.orEmpty(), 28f, gap = 2f)
            paragraph(listOfNotNull(p?.call?.takeIf { it.isNotEmpty() }, p?.born?.toString(), p?.language?.takeIf { it.isNotEmpty() }).joinToString(" · "), 13f, Look.QUIET, gap = 20f)
            p?.photo?.let { y = picture(canvas, it, y, 180f) }
            for (s in stories.filter { it.person == person }) {
                if (y > height - 220) { canvas = next.canvas(); y = 60f }
                story(canvas, s, y)
                paragraph(s.questionHi.ifEmpty { if (s.consent) "पहले पूछा" else "उन्होंने बस बोलना शुरू किया" }, 17f, indent = 62f, gap = 0f)
                paragraph(s.questionEn.ifEmpty { if (s.consent) "First, we asked" else "They just began to talk" }, 12f, Look.QUIET, indent = 62f, gap = 2f)
                paragraph("${s.told} · ${clock(s.ms)}", 11f, Look.QUIET, indent = 62f)
                for (m in s.marks) paragraph("${clock(m.ms)}  ${m.label}", 12f, indent = 62f, gap = 0f)
                paragraph(s.words, 13f, indent = 62f)
                s.photo?.let {
                    if (y > height - 260) { canvas = next.canvas(); y = 60f }
                    y = picture(canvas, it, y, 180f)
                }
                if (y > height - 120) { canvas = next.canvas(); y = 60f }
                y = thread(canvas, s, y + 6) + 26
            }
        }
    }

    private fun story(canvas: Canvas, s: Story, y: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 40f; color = Look.DYES[dyeOf(quilt, s.person)]; typeface = Look.face(context) }
        canvas.drawText(if (s.consent) "0" else "${s.number}", left, y + 32, paint)
    }

    private fun picture(canvas: Canvas, name: String, y: Float, tall: Float): Float {
        val b = bitmap(vault.photo(name), 900) ?: return y
        val scale = minOf(wide / b.width, tall / b.height)
        canvas.drawBitmap(b, null, RectF(left, y, left + b.width * scale, y + b.height * scale), Paint(Paint.FILTER_BITMAP_FLAG))
        return y + b.height * scale + 12
    }

    /** At most three rows, so that a long story does not fill pages: each stitch is then the middle of a few. */
    private fun thread(canvas: Canvas, s: Story, y: Float): Float {
        val all = Stitches.heights(Stitches.decode(s.stitches))
        if (all.isEmpty()) return y
        val per = 120
        val group = maxOf(1, (all.size + per * 3 - 1) / (per * 3))
        val heights = all.toList().chunked(group).map { it.max() }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Look.DYES[dyeOf(quilt, s.person)]; strokeWidth = 1.4f; strokeCap = Paint.Cap.ROUND }
        val step = wide / per
        heights.forEachIndexed { i, v ->
            val x = left + (i % per) * step
            val mid = y + (i / per) * 24 + 12
            val h = v * 9
            if (h < 1) canvas.drawLine(x, mid, x + step * 0.6f, mid, paint) else canvas.drawLine(x, mid + h, x + step * 0.5f, mid - h, paint)
        }
        return y + ((heights.size + per - 1) / per) * 24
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
}
