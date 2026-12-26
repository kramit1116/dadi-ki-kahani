package dadi.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The printed book, drawn page by page. PdfDocument itself only runs on a real Android. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class BookTest {
    @Before fun fresh() = phone()

    private fun book(name: String): List<Bitmap> {
        val vault = Store.vault(app)
        val pages = ArrayList<Bitmap>()
        Book(app, vault, vault.load().forCopies()).draw {
            val b = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888)
            pages.add(b)
            Canvas(b).also { it.drawColor(Color.WHITE) }
        }
        val dir = File(System.getProperty("shots.dir"), "book").apply { mkdirs() }
        pages.forEachIndexed { i, b -> File(dir, "$name-${i + 1}.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        return pages
    }

    /** Between the last line a page may hold and its number there is only paper. */
    private fun assertMarginKept(pages: List<Bitmap>) = pages.forEachIndexed { i, page ->
        for (y in 782..800) for (x in 0 until 595) assertEquals("page ${i + 1} at $x,$y", Color.WHITE, page.getPixel(x, y))
    }

    @Test fun eachPersonBeginsAPageAfterTheCover() {
        family()
        val pages = book("family")
        // The cover, then सीता देवी on two pages, because the photo's story does not fit under the first two, then उषा.
        assertEquals(4, pages.size)
        assertMarginKept(pages)
    }

    @Test fun veryLongWordsGoOnOverThePages() {
        family()
        val vault = Store.vault(app)
        val long = vault.load().stories.first { it.number == 1 }
        val before = book("short").size
        vault.change { q -> q.copy(stories = q.stories.map { if (it.id == long.id) it.copy(words = "छत टपकती थी, और माँ हर जगह बर्तन रख देती थीं। ".repeat(300)) else it }) }
        val pages = book("long")
        assertTrue("${pages.size} pages", pages.size >= before + 2)
        assertMarginKept(pages)
    }
}
