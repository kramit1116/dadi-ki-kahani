package dadi.app

import android.Manifest
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dadi.core.Person
import dadi.core.Story
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

/** What the session cannot do: the real microphone and encoder, Android's own player, a zip, and the book as a PDF. */
@RunWith(AndroidJUnit4::class)
class RealPhoneTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test fun recordPlayCopyAndPrint() {
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.RECORD_AUDIO)
        val out = File(context.getExternalFilesDir(null), "out").apply { deleteRecursively(); mkdirs() }
        val vault = Store.vault(context)
        vault.change { it.copy(name = "सीता देवी").with(Person("sita", "सीता देवी", "दादी", 1941, woman = true, language = "मगही")) }
        // The microphone is only ours while we are on the screen.
        ActivityScenario.launch(MainActivity::class.java).use {
            // An emulator's microphone need not keep real time: what it hands over is what we can be held to.
            val pace = microphonePace(5000)
            android.util.Log.i("dadi-test", "microphone pace $pace")
            File(out, "microphone.txt").writeText("samples per real second, as a share of 44100, over 5 s: $pace\n")
            record(Story(id = "yes", number = 0, person = "sita", consent = true, told = "2027-01-05"), 4000)
            val q = Store.questions()["house-1"]!!
            val story = record(Story(id = "rain", number = 0, person = "sita", questionId = q.id, questionHi = q.hi(true), questionEn = q.en, told = "2027-01-05"), 8000)
            assertTrue("8 seconds gave ${story.ms} ms with the microphone at $pace of real time", story.ms > 8000 * minOf(pace, 1.0) - 1500 && story.ms < 9500)
            assertNotNull(story.stitches)

            val player = MediaPlayer()
            player.setDataSource(vault.audio(story).path)
            player.prepare()
            assertTrue("player says ${player.duration}, we say ${story.ms}", abs(player.duration - story.ms) < 200)
            player.seekTo(4000)
            player.start()
            SystemClock.sleep(1500)
            assertTrue(player.currentPosition > 4500)
            player.release()
        }

        val zip = File(out, "copy.zip")
        vault.change { c -> c.with(c.story("yes")!!.copy(agreed = true)) }
        assertEquals(Give.Copied(2, 0), Give.zip(context, Uri.fromFile(zip)))
        val opened = Give.fromZip(context, zip.inputStream())
        assertEquals(2, opened.collection.stories.size)
        assertTrue(opened.damaged.isEmpty())

        val pdf = File(opened.dir, "book.pdf")
        PdfRenderer(ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY)).use { book ->
            assertTrue(book.pageCount >= 2)
            for (i in 0 until book.pageCount) book.openPage(i).use { page ->
                val picture = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                picture.eraseColor(Color.WHITE)
                page.render(picture, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                File(out, "book-${i + 1}.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
                val pixels = IntArray(picture.width * picture.height)
                picture.getPixels(pixels, 0, picture.width, 0, 0, picture.width, picture.height)
                assertTrue("page ${i + 1} is blank", pixels.count { it != Color.WHITE } > 1000)
            }
        }
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun microphonePace(ms: Long): Double {
        SystemClock.sleep(1000)
        val rate = 44_100
        val record = android.media.AudioRecord(android.media.MediaRecorder.AudioSource.MIC, rate, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT, rate * 8)
        val samples = ShortArray(2048)
        record.startRecording()
        val from = SystemClock.uptimeMillis()
        var got = 0L
        while (SystemClock.uptimeMillis() - from < ms) got += maxOf(0, record.read(samples, 0, samples.size))
        val took = SystemClock.uptimeMillis() - from
        record.stop()
        record.release()
        return got * 1000.0 / rate / took
    }

    private fun record(story: Story, ms: Long): Story {
        var result: Story? = null
        var done = false
        SystemClock.sleep(1000)
        instrumentation.runOnMainSync {
            assertTrue(Tape.start(context, story))
            RecordService.start(context)
        }
        SystemClock.sleep(ms)
        instrumentation.runOnMainSync {
            RecordService.stop(context)
            Tape.stop(context) { story, _ -> result = story; done = true }
        }
        val until = SystemClock.uptimeMillis() + 30_000
        while (!done && SystemClock.uptimeMillis() < until) SystemClock.sleep(100)
        return result!!
    }
}
