package dadi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File

class PromiseTest {
    @Test fun aRecordedAskingIsNotAYes() {
        val v = Vault(tmp())
        v.change { it.with(Person("sita", "Sita")) }
        val rec = v.record(Story(id = "ask", number = 0, person = "sita", consent = true))
        frames(50).forEach { rec.frame(it) }
        rec.close()
        v.finish("ask")
        v.tell("sita", id = "one")
        assertNull(v.load().consentOf("sita"))
        assertEquals("ask", v.load().unanswered("sita")!!.id)
        assertTrue(v.load().forCopies().stories.isEmpty())
        assertEquals(Held.NO_YES, v.load().held(v.load().story("one")!!))
        v.change { c -> c.with(c.story("ask")!!.copy(agreed = true)) }
        assertEquals(listOf("ask", "one"), v.load().forCopies().stories.map { it.id }.sorted())
    }

    @Test fun withoutTheAskingNothingGoesEvenIfBroughtBackAlone() {
        val v = Vault(tmp())
        family(v, "Sita", "sita", 2)
        v.change { c -> c.copy(stories = c.stories.map { if (it.id == "sita-s0") it else it.copy(out = 5) }) }
        assertTrue(v.load().forCopies().stories.isEmpty())
    }

    @Test fun aSoundThatCannotBeFinishedIsKeptAndCanBeFinishedLater() {
        val v = Vault(tmp())
        val rec = v.record(Story(id = "long", number = 0, person = "sita"))
        frames(500).forEach { rec.frame(it) }
        rec.close()
        // Something in the way of the finished file, as a full disk is.
        File(v.audio, "long.part").mkdirs()
        File(v.audio, "long.part/x").writeText("x")
        assertTrue(runCatching { v.finish("long") }.isFailure)
        assertEquals(listOf("long"), v.unfinished())
        assertTrue(v.unfinishedBytes("long") > 100_000)
        File(v.audio, "long.part/x").delete()
        File(v.audio, "long.part").delete()
        assertTrue(v.finish("long")!!.ms > 10_000)
        assertTrue(v.unfinished().isEmpty())
    }

    @Test fun soundLeftBehindByARemovalIsDeletedAndNothingElse() {
        val v = Vault(tmp())
        family(v, "Sita", "sita", 2)
        v.remove("sita-s0")
        File(v.audio, "sita-s0.m4a").writeBytes(ByteArray(10))
        File(v.audio, "stranger.m4a").writeBytes(ByteArray(10))
        v.tidy()
        assertFalse(File(v.audio, "sita-s0.m4a").exists())
        assertTrue(File(v.audio, "stranger.m4a").exists())
        assertTrue(File(v.audio, "sita-s1.m4a").exists())
    }

    @Test fun aZipIsCheckedWithoutUnpackingIt() {
        val v = Vault(tmp())
        family(v, "Sita", "sita", 2)
        val out = ByteArrayOutputStream()
        val written = ZipSink(out).use { export(v, v.load(), fonts, it) }
        assertEquals(emptyList<String>(), readBackZip(written.sums, out.toByteArray().inputStream()))
        val wrong = written.sums + ("audio/001-sita.m4a" to "0") + ("gone.txt" to "0")
        assertEquals(listOf("audio/001-sita.m4a", "gone.txt"), readBackZip(wrong, out.toByteArray().inputStream()).sorted())
    }

    @Test fun anHourOfTalkIsStillASmallPatch() {
        val v = Vault(tmp())
        family(v, "Sita", "sita", 1)
        fun page(minutes: Int): String {
            val levels = ByteArray(minutes * 60 * 8) { (90 + it % 150).toByte() }
            v.change { c -> c.with(c.story("sita-s0")!!.copy(stitches = Stitches.encode(levels), ms = minutes * 60_000L)) }
            return page(v.load(), fonts)
        }
        val ten = page(10)
        val hour = page(60)
        for (html in listOf(ten, hour)) {
            val n = Regex("data-n=\"(\\d+)\"").findAll(html).map { it.groupValues[1].toInt() }.max()
            assertEquals(288, n)
            assertTrue("the player comes before the thread", html.indexOf("<audio") < html.indexOf("<div class=\"cloth\">"))
        }
        // An hour adds its levels, and nothing more to draw.
        assertTrue(hour.length - ten.length < 40_000)
    }
}
