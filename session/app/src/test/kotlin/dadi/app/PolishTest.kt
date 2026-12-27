package dadi.app

import dadi.core.Person
import dadi.core.Vault
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h720dp-xhdpi")
class PolishTest {
    @Before fun fresh() = phone()

    private val vault: Vault get() = Store.vault(app)

    @Test fun aStoryHasTheScreenToItselfUntilItHasBeenHeard() {
        family()
        val a = open()
        a.tap("patch-rain")
        for (tag in listOf("mark", "words", "story-photo", "private", "in-tree", "take-out", "goto-0")) assertNull(tag, a.find(tag))
        assertNotNull(a.find("play")); assertNotNull(a.find("thread"))
        a.shot("polish-story-first")
        a.tap("play")
        (a.player as FakePlayer).ended!!(); idle()
        assertNotNull("heard to the end, the rest is there", a.find("take-out"))
        a.shot("polish-story-heard")
        // Another story starts quiet again.
        a.goBack(); a.tap("patch-train")
        assertNull(a.find("take-out"))
    }

    @Test fun anEmptyPhoneShowsSittingTogetherFirstAndOneQuestion() {
        val a = open()
        val words = a.words()
        assertTrue(words, words.indexOf("साथ बैठिए") < words.indexOf("वे बोलने लगी हैं"))
        assertTrue(words, "बारिश में घर की महक कैसी होती थी?" in words)
        a.shot("polish-empty")
        Store.hindi(app, false)
        open().shot("polish-empty-en")
    }

    @Test fun whatStaysOnThisPhoneSaysWhy() {
        family()
        vault.change { c -> c.with(c.story("train")!!.copy(private = true)) }
        val a = open()
        assertTrue(a.words(), "1 कहानी आपने अपने तक रखी है" in a.words())
    }

    @Test fun keptLaysThePatchIntoTheQuiltAndThenAsksOn() {
        family()
        val a = open()
        a.tap("sit-sita"); a.tap("record"); mic.hear(8.0); a.tap("that-was-it"); a.tap("yes-done")
        assertEquals("after", a.page)
        assertNotNull(a.find("quilt"))
        idle(2000)
        assertEquals(1f, a.find("next")!!.alpha)
        a.shot("polish-kept")
    }

    @Test fun twoPeopleWithOneNameCanBeSaidToBeTwo() {
        family()
        vault.change { it.with(Person("sita2", "सीता देवी")) }
        val a = open()
        a.go("tree")
        a.shot("polish-two")
        a.tap("two-sita-sita2")
        assertNull(a.find("same-sita-sita2"))
        assertNull(open().also { it.go("tree") }.find("same-sita-sita2"))
    }

    @Test fun aStoryBroughtBackFromAJoinStays() {
        family()
        vault.change { c -> c.with(c.story("rain")!!.copy(out = Store.now(), why = "-")) }
        val a = open()
        a.tap("drawer"); a.tap("back-rain")
        assertTrue(vault.load().story("rain")!!.stays)
    }

    @Test fun theBooksCoverIsFilledByOneStoryOrMany() {
        family()
        val vault = vault
        val all = vault.load()
        java.io.File(System.getProperty("shots.dir")!!).apply { mkdirs() }.resolve("polish-page.html").writeText(dadi.core.page(all.forCopies(), Store.fonts(app)))
        for (n in listOf(1, 2, 5, 14)) {
            val stories = (0 until n).map { all.story("rain")!!.copy(id = "c$it", number = it + 1) }
            val bitmaps = ArrayList<android.graphics.Bitmap>()
            Book(app, vault, all.copy(stories = stories)).draw {
                val b = android.graphics.Bitmap.createBitmap(595, 842, android.graphics.Bitmap.Config.ARGB_8888)
                bitmaps.add(b)
                android.graphics.Canvas(b).apply { drawColor(android.graphics.Color.WHITE) }
            }
            val dir = java.io.File(System.getProperty("shots.dir")!!).apply { mkdirs() }
            for (i in 0..minOf(1, bitmaps.lastIndex)) java.io.File(dir, "polish-book-$n-$i.png").outputStream().use { bitmaps[i].compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun theQuestionPageSaysWhoItIsAbout() {
        family()
        val a = open()
        a.tap("sit-sita")
        assertTrue(a.words(), "सीता देवी के बारे में" in a.words())
    }
}
