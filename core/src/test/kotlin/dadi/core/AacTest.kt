package dadi.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.random.Random

class AacTest {
    private val voice = frames(1500)
    private val file = ByteArrayOutputStream().also { out -> voice.forEach { out.write(adtsHeader(it.size)); out.write(it) } }.toByteArray()
    private val ends = voice.runningFold(0) { at, f -> at + f.size + 7 }.drop(1)

    @Test fun cutAnywhereEveryWholeFrameIsKept() {
        val r = Random(2)
        repeat(3000) {
            val cut = r.nextInt(file.size + 1)
            val got = scan(file.copyOf(cut)).frames
            assertEquals("cut at $cut", ends.count { it <= cut }, got.size)
        }
    }

    @Test fun aHoleCostsItsOwnFramesAndAtMostOneMore() {
        val r = Random(3)
        repeat(300) { n ->
            val from = r.nextInt(file.size - 4096)
            val broken = file.copyOf()
            for (i in from until from + 4096) broken[i] = if (n % 2 == 0) 0 else r.nextInt().toByte()
            val touched = voice.indices.count { val start = ends[it] - voice[it].size - 7; start < from + 4096 && ends[it] > from }
            val adts = scan(broken)
            val good = adts.frames.filter { f -> f.at + f.size <= from || f.at - 7 >= from + 4096 }
            assertTrue("lost ${voice.size - good.size} for $touched", good.size >= voice.size - touched - 1)
            // Nothing false is let in: every frame kept starts where a real one did.
            val starts = voice.indices.map { ends[it] - voice[it].size }.toSet()
            assertTrue(adts.frames.filter { it.at < from || it.at > from + 4096 + 7 }.all { it.at in starts })
        }
    }

    @Test fun theFinishedFileHoldsTheSameBytesAndTheSameAlways() {
        val a = scan(file)
        val one = m4a(file, a)
        assertArrayEquals(one, m4a(file, a))
        val sound = voice.fold(ByteArrayOutputStream()) { o, f -> o.apply { write(f) } }.toByteArray()
        assertArrayEquals(sound, one.copyOfRange(one.size - sound.size, one.size))
    }

    @Test fun aRecordingNeverClosedIsAStoryAfterwards() {
        val vault = Vault(tmp())
        vault.change { it.with(Person("sita", "Sita Devi")) }
        val rec = vault.record(Story(id = "s1", number = 0, person = "sita", questionHi = "क?", told = "2027-01-01"))
        frames(200).forEach { rec.frame(it) }
        rec.stitch(200)
        vault.mark("s1", 2000)
        // No close: the process was killed. The next start finds it.
        val again = Vault(vault.dir)
        assertEquals(listOf("s1"), again.unfinished())
        val story = again.finish("s1")!!
        assertEquals(1, story.number)
        assertEquals("क?", story.questionHi)
        assertEquals(200 * 1024L * 1000 / 44100, story.ms)
        assertEquals(listOf(Mark(2000)), story.marks)
        assertTrue(again.audio(story).length() > 40_000)
        assertEquals(emptyList<String>(), again.unfinished())
        assertEquals(story, again.finish("s1"))
        assertEquals(1, again.load().stories.size)
    }

    @Test fun cutInTheMiddleOfAFrameAndWithoutItsWords() {
        val vault = Vault(tmp())
        val rec = vault.record(Story(id = "s1", number = 0, person = "sita"))
        frames(100).forEach { rec.frame(it) }
        rec.close()
        val aac = File(vault.dir, "rec/s1.aac")
        aac.writeBytes(aac.readBytes().let { it.copyOf(it.size - 50) })
        File(vault.dir, "rec/s1.meta").writeText("{ half")
        val story = vault.finish("s1")!!
        assertEquals(99 * 1024L * 1000 / 44100, story.ms)
        assertNotNull(vault.load().story("s1"))
    }

    @Test fun nothingRecordedIsNoStory() {
        val vault = Vault(tmp())
        vault.record(Story(id = "s1", number = 0, person = "sita")).close()
        assertNull(vault.finish("s1"))
        assertEquals(Quilt(), vault.load())
        assertEquals(emptyList<String>(), vault.unfinished())
    }

    @Test fun whenTheListAndItsCopyAreBothGoneTheVoicesAreNot() {
        val vault = Vault(tmp())
        vault.tell("sita", id = "a1")
        vault.tell("sita", id = "a2")
        assertEquals(false, vault.repair())
        File(vault.dir, "collection.json").writeText("x")
        File(vault.dir, "collection.bak").writeText("x")
        assertEquals(true, vault.repair())
        assertEquals(listOf("a1", "a2"), vault.load().stories.map { it.id }.sorted())
        assertEquals(2, File(vault.dir, ".").listFiles()!!.count { ".broken-" in it.name })
    }

    @Test fun aDamagedListFallsBackToTheCopyAndIsNeverWrittenOverWithNothing() {
        val vault = Vault(tmp())
        vault.change { it.copy(name = "one") }
        vault.change { it.copy(name = "two") }
        File(vault.dir, "collection.json").writeText("{\"format\": \"dadi")
        assertEquals("one", vault.load().name)
        vault.change { it.copy(name = "three") }
        assertEquals("three", vault.load().name)
        File(vault.dir, "collection.json").writeText("x")
        File(vault.dir, "collection.bak").writeText("x")
        assertTrue(runCatching { vault.load() }.isFailure)
    }

    /** Real AAC from ffmpeg, where there is one: the file we make must decode to the same sound. */
    @Test fun ffmpegReadsOurFile() {
        val has = runCatching { ProcessBuilder("ffmpeg", "-version").start().waitFor() == 0 }.getOrDefault(false)
        if (!has) return
        val d = tmp()
        fun run(vararg a: String) = ProcessBuilder(listOf("ffmpeg", "-loglevel", "error", "-y") + a).directory(d).inheritIO().start().waitFor().also { assertEquals(0, it) }
        run("-f", "lavfi", "-i", "sine=frequency=330:duration=20", "-ar", "44100", "-ac", "1", "-c:a", "aac", "-b:a", "96k", "in.aac")
        val bytes = File(d, "in.aac").readBytes()
        File(d, "out.m4a").writeBytes(m4a(bytes, scan(bytes)))
        run("-i", "in.aac", "-f", "s16le", "a.raw")
        run("-i", "out.m4a", "-f", "s16le", "b.raw")
        assertArrayEquals(File(d, "a.raw").readBytes(), File(d, "b.raw").readBytes())
    }
}
