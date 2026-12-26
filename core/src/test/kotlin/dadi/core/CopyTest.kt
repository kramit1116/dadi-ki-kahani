package dadi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.random.Random

class CopyTest {
    private fun tree(dir: File) = dir.walk().filter { it.isFile }.associate { it.relativeTo(dir).path to sha256(it.inputStream()) }

    private fun written(v: Vault): File = tmp("copy").also { export(v, v.load(), fonts, folderSink(it)) }

    private fun sita(): Vault {
        val v = Vault(tmp("vault"))
        family(v, "Sita Devi", "sita", 3)
        v.photo("p1.jpg").writeBytes(ByteArray(500) { it.toByte() })
        v.change { c -> c.with(c.story("sita-s0")!!.copy(words = "छत टपकती थी।", photo = "p1.jpg", marks = listOf(Mark(1500, "बर्तन")), chosen = true)) }
        return v
    }

    @Test fun exportImportExportIsTheSameByteForByte() {
        val first = written(sita())
        val other = Vault(tmp("new-phone"))
        join(other, open(first))
        assertEquals(tree(first), tree(written(other)))
    }

    @Test fun theZipIsTheSameEveryTimeAndOpensAgain() {
        val v = sita()
        fun zip() = ByteArrayOutputStream().also { o -> ZipSink(o).use { export(v, v.load(), fonts, it) } }.toByteArray()
        val bytes = zip()
        assertTrue(bytes.contentEquals(zip()))
        val dir = tmp("unzipped")
        unzip(ByteArrayInputStream(bytes), dir, 100_000_000)
        assertEquals(tree(written(v)), tree(dir))
    }

    @Test fun whatWasWrittenIsReadBackAndADamagedFileIsNoticed() {
        val v = sita()
        val dir = tmp("copy")
        val w = export(v, v.load(), fonts, folderSink(dir))
        assertEquals(4, w.stories)
        fun check() = readBack(w.sums) { File(dir, it).takeIf(File::isFile)?.inputStream() }
        assertEquals(emptyList<String>(), check())
        File(dir, "audio/001-sita.m4a").appendBytes(byteArrayOf(1))
        File(dir, "README.txt").delete()
        assertEquals(listOf("README.txt", "audio/001-sita.m4a"), check().sorted())
    }

    @Test fun aDamagedSoundFileIsLeftOutAndTheRestComeIn() {
        val dir = written(sita())
        File(dir, "audio/002-sita.m4a").writeBytes(ByteArray(10))
        val opened = open(dir)
        assertEquals(listOf("sita-s1"), opened.damaged.map { it.id })
        val v = Vault(tmp())
        assertEquals(3, join(v, opened).fresh)
    }

    @Test fun aDamagedListIsRefused() {
        val dir = written(sita())
        File(dir, "stories.json").appendText(" ")
        assertTrue(runCatching { open(dir) }.exceptionOrNull() is BadCopy)
    }

    @Test fun hostileZipsStayInTheirFolder() {
        fun zip(vararg names: String) = ByteArrayOutputStream().also { o -> ZipOutputStream(o).use { z -> names.forEach { z.putNextEntry(ZipEntry(it)); z.write(ByteArray(2000)); z.closeEntry() } } }.toByteArray()
        val outer = tmp("outer")
        val into = File(outer, "in").apply { mkdirs() }
        unzip(ByteArrayInputStream(zip("../evil.json", "../../stories.json", "/etc/passwd", "audio/../../x.m4a", "a/b/stories.json", "audio/..m4a", "x/audio\\..\\y.m4a", "run.sh")), into, 1_000_000)
        assertEquals(listOf("in"), outer.list()!!.toList())
        assertTrue(into.walk().filter { it.isFile }.all { it.canonicalPath.startsWith(into.canonicalPath) })
        assertTrue(runCatching { unzip(ByteArrayInputStream(zip("stories.json", "audio/a.m4a")), tmp(), 3000) }.exceptionOrNull() is BadCopy)
        // Half a file: refused or short, never anything worse.
        val good = ByteArrayOutputStream().also { o -> val v = sita(); ZipSink(o).use { export(v, v.load(), fonts, it) } }.toByteArray()
        val half = tmp()
        val result = runCatching { unzip(ByteArrayInputStream(good.copyOf(good.size / 3)), half, 100_000_000); open(half) }
        assertTrue(result.isFailure && result.exceptionOrNull() is BadCopy || result.getOrThrow().damaged.isNotEmpty())
    }

    @Test fun aListWeDidNotWriteCannotNameAPath() {
        for (bad in listOf("\"id\": \"../x\", \"number\": 1, \"person\": \"a\"", "\"id\": \"a\", \"number\": 1, \"person\": \"a\", \"photo\": \"../a.jpg\"", "\"id\": \"a\", \"number\": 1, \"person\": \"A/..\"")) {
            val r = runCatching { readCollection("{\"format\": \"dadi-ki-kahani 1\", \"stories\": [{$bad}]}") }
            assertTrue(bad, r.exceptionOrNull() is Json.Bad)
        }
        val r = Random(5)
        val text = sita().load().json()
        repeat(3000) {
            val s = StringBuilder(text)
            repeat(1 + r.nextInt(4)) { val i = r.nextInt(s.length); if (r.nextBoolean()) s.setCharAt(i, "{}[]\",:x9 ".random(r)) else s.delete(i, minOf(s.length, i + r.nextInt(30))) }
            val result = runCatching { readCollection(s.toString()) }
            assertTrue(s.toString(), result.isSuccess || result.exceptionOrNull() is Json.Bad)
        }
    }

    /** What is in a collection, without the numbers: those belong to each phone. */
    private fun content(c: Quilt) = c.copy(stories = c.stories.map { it.copy(number = if (it.consent) 0 else 1, was = "") }).json()

    @Test fun threeCollectionsInAnyOrderGiveTheSame() {
        val a = sita()
        val b = Vault(tmp()).also { family(it, "Sita Devi", "dadi", 2) }
        val c = Vault(tmp()).also { family(it, "Usha", "usha", 4) }
        // Two of them have changed the same story since they last shared it.
        join(c, open(written(a)))
        a.change { x -> x.with(x.story("sita-s1")!!.copy(words = "a's words", changed = 10)) }
        c.change { x -> x.with(x.story("sita-s1")!!.copy(words = "c's words", changed = 20, marks = listOf(Mark(9)))) }
        val copies = listOf(a, b, c).map { written(it) }
        val results = listOf(listOf(0, 1, 2), listOf(0, 2, 1), listOf(1, 0, 2), listOf(1, 2, 0), listOf(2, 0, 1), listOf(2, 1, 0)).map { order ->
            val v = Vault(tmp())
            for (i in order + order) join(v, open(copies[i]))
            v.load()
        }
        assertEquals(1, results.map { content(it.copy(name = "")) }.distinct().size)
        val s = results[0].story("sita-s1")!!
        assertEquals("c's words", s.words)
        assertEquals(listOf("a's words"), s.also)
        assertEquals(12, results[0].stories.size)
        val numbers = results[0].stories.filter { !it.consent }.map { it.number }
        assertEquals(numbers.size, numbers.toSet().size)
    }

    @Test fun numbersOnThisPhoneNeverChange() {
        val mine = sita()
        val theirs = Vault(tmp()).also { family(it, "Usha", "usha", 2) }
        val before = mine.load().stories.associate { it.id to it.number }
        join(mine, open(written(theirs)))
        val after = mine.load()
        before.forEach { (id, n) -> assertEquals(n, after.story(id)!!.number) }
        assertEquals(4, after.story("usha-s0")!!.number)
        assertEquals("1 · Usha", after.story("usha-s0")!!.was)
    }

    @Test fun takenOutStaysOutWhenAnOldCopyComesBack() {
        val v = sita()
        val old = written(v)
        v.remove("sita-s2")
        assertFalse(v.dir.walk().any { it.name == "sita-s2.m4a" })
        assertFalse(File(v.dir, "collection.bak").readText().contains("sita-s2\",\n   \"number"))
        join(v, open(old))
        assertNull(v.load().story("sita-s2"))
        // On the other phone the newer copy puts it in the drawer, says so, and lets it go after seven days.
        val other = Vault(tmp()).also { join(it, open(old)) }
        val report = join(other, open(written(v)), now = 1000)
        assertEquals(listOf("sita-s2"), report.takenOut.map { it.id })
        assertEquals(1000L, other.load().story("sita-s2")!!.out)
        assertEquals("Sita Devi", other.load().story("sita-s2")!!.why)
        assertFalse(other.load().forCopies().stories.any { it.id == "sita-s2" })
        assertTrue(other.audio(other.load().story("sita-s2")!!).isFile)
        other.sweep(1000 + Vault.DRAWER)
        assertNull(other.load().story("sita-s2"))
        assertFalse(other.dir.walk().any { it.name == "sita-s2.m4a" })
        join(other, open(old))
        assertNull(other.load().story("sita-s2"))
        assertEquals(4, v.load().nextNumber())
    }

    @Test fun theDrawerEmptiesAfterSevenDaysAndKeptAtHomeNeverLeaves() {
        val v = sita()
        v.change { c -> c.with(c.story("sita-s1")!!.copy(out = 1000)).with(c.story("sita-s2")!!.copy(private = true)) }
        val dir = written(v)
        assertEquals(listOf("sita-s0", "sita-yes"), open(dir).collection.stories.map { it.id }.sorted())
        assertFalse(File(dir, "stories.json").readText().contains("sita-s1"))
        v.sweep(1000 + Vault.DRAWER - 1)
        assertTrue(v.load().story("sita-s1") != null)
        v.sweep(1000 + Vault.DRAWER)
        assertNull(v.load().story("sita-s1"))
    }

    @Test fun twoWhoAreOneStayOne() {
        val mine = sita()
        val theirs = Vault(tmp()).also { family(it, "Sita Devi", "dadi", 1) }
        val old = written(theirs)
        join(mine, open(old))
        assertEquals(listOf("dadi" to "sita"), Join.alike(mine.load()).map { it.first.id to it.second.id })
        mine.change { Join.onePerson(it, "sita", "dadi") }
        join(mine, open(old))
        assertEquals(listOf("sita"), mine.load().people.map { it.id })
        assertTrue(mine.load().stories.all { it.person == "sita" })
    }

    @Test fun threeHundredStories() {
        val v = Vault(tmp())
        v.change { it.copy(name = "Sita Devi").with(Person("sita", "Sita Devi")) }
        v.tell("sita", id = "yes", consent = true)
        repeat(300) { v.tell("sita", id = "s$it", count = 20) }
        val dir = written(v)
        assertEquals(301, open(dir).collection.stories.size)
        assertTrue(File(dir, "audio/300-sita.m4a").isFile)
    }

    @Test fun wordsFromPeopleCannotBecomePartOfThePage() {
        val v = sita()
        v.change { c -> c.copy(name = "<script>alert(1)</script>").with(c.person("sita")!!.copy(name = "\"><img src=x onerror=alert(1)>")).with(c.story("sita-s1")!!.copy(words = "</script><b>", marks = listOf(Mark(1, "<i>")))) }
        val html = page(v.load(), fonts)
        for (bad in listOf("<script>alert", "<img src=x", "</script><b>", "<i>")) assertFalse(bad, html.contains(bad))
    }
}
