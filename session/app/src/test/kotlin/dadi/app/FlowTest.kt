package dadi.app

import android.net.Uri
import android.widget.EditText
import dadi.core.NOBODY
import dadi.core.Person
import dadi.core.Story
import dadi.core.Vault
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FlowTest {
    @Before fun fresh() = phone()

    private val vault: Vault get() = Store.vault(app)
    private val stories get() = vault.load().stories.sortedBy { it.number }

    private fun MainActivity.type(tag: String, text: String) = (find(tag) as EditText).setText(text)

    private fun addDadi(a: MainActivity) {
        a.tap("add-person")
        a.type("name", "सीता देवी")
        a.type("born", "1941")
        a.tap("woman-true")
        a.tap("language-मगही")
        assertEquals("सीता देवी", (a.find("name") as EditText).text.toString())
        a.tap("save-person")
    }

    @Test fun aWholeFirstEvening() {
        val a = open()
        addDadi(a)
        val dadi = vault.load().people.single()
        assertEquals(Person(dadi.id, "सीता देवी", born = 1941, woman = true, language = "मगही", changed = Store.now()), dadi)
        // Asking comes first: there is no way to a question yet.
        assertEquals("ask", a.page)
        assertNull(a.find("record"))
        a.tap("start-asking")
        assertEquals("record", a.page)
        assertTrue(mic.going)
        assertNotNull(shadowOf(app).nextStartedService)
        mic.hear(8.0)
        a.tap("that-was-it"); a.tap("yes-done")
        assertFalse(mic.going)
        assertEquals("agreed", a.page)
        a.tap("said-yes")
        assertEquals("question", a.page)

        val asked = ArrayList<String>()
        repeat(6) {
            a.tap("record")
            // The thread runs first; the question comes up after it, so the asking is in the recording.
            assertTrue(Tape.on)
            mic.hear(5.0)
            a.tap("that-was-it")
            a.tap("keep-on")
            assertTrue("a second thought keeps it going", Tape.on)
            mic.hear(3.0)
            a.tap("mark")
            a.tap("that-was-it"); a.tap("yes-done")
            assertEquals("after", a.page)
            asked.add(stories.last().questionId)
            a.tap("next")
        }
        assertEquals(asked.toString(), 6, asked.toSet().size)
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6), stories.map { it.number })
        assertEquals(1, stories[1].marks.size)
        assertEquals(8.0, stories[1].ms / 1000.0, 0.1)
        assertTrue(stories[1].questionHi.isNotEmpty())
        a.goBack()
        assertEquals("home", a.page)
    }

    @Test fun whenSheSaysNoNothingOfHerIsKept() {
        val a = open()
        addDadi(a)
        a.tap("start-asking"); mic.hear(4.0); a.tap("that-was-it"); a.tap("yes-done")
        a.tap("said-no")
        assertEquals("home", a.page)
        assertTrue(stories.isEmpty())
        assertEquals(0, vault.audio.list()!!.size)
        assertTrue(a.words().contains("उनके पास बैठिए"))
    }

    @Test fun oneTouchToRecordAndTheNameAfterwards() {
        val a = open()
        a.tap("just-talking")
        assertTrue(Tape.on)
        mic.hear(6.0)
        a.tap("that-was-it"); a.tap("yes-done")
        assertEquals("who", a.page)
        assertEquals(NOBODY, stories.single().person)
        assertTrue("not in any copy until somebody says who", vault.load().forCopies().stories.isEmpty())
        a.tap("who-new")
        a.type("name", "नानी")
        a.tap("save-person")
        assertEquals("ask", a.page)
        a.tap("said-no")
        assertTrue(stories.isEmpty())
        assertEquals(0, vault.audio.list()!!.size)
    }

    @Test fun aCutOffStoryIsFoundAtTheNextStart() {
        family()
        val rec = vault.record(Story(id = "cut", number = 0, person = "sita", questionHi = "क?"))
        val other = FakeMic()
        other.start({ rec.frame(it) }, { _, _ -> }, {}, {})
        other.hear(30.0)
        // The process dies here: nothing is closed.
        val a = open()
        assertTrue(a.words(), a.words().contains("वह सुरक्षित है"))
        assertEquals(30.0, vault.load().story("cut")!!.ms / 1000.0, 0.1)
        a.tap("hear-cut")
        assertEquals("story", a.page)
    }

    @Test fun aPhoneCallIsNotRecordedAndLeavesAMark() {
        family()
        val a = open()
        a.go("question", "sita"); a.tap("record")
        mic.hear(5.0)
        mic.interrupted(true); idle(300)
        assertTrue(a.words().contains("कॉल"))
        mic.hear(20.0)
        mic.interrupted(false)
        mic.hear(5.0)
        a.tap("that-was-it"); a.tap("yes-done")
        val s = stories.last()
        assertEquals(10.0, s.ms / 1000.0, 0.2)
        assertEquals(5.0, s.marks.single().ms / 1000.0, 0.1)
    }

    @Test fun aDeadMicrophoneAndAFullPhoneSaveWhatWasSaid() {
        family()
        var a = open()
        a.go("question", "sita"); a.tap("record")
        mic.hear(4.0)
        mic.failed(); idle(300)
        assertEquals("story", a.page)
        assertFalse(Tape.on)
        a = open()
        a.go("question", "sita"); a.tap("record")
        mic.hear(4.0)
        Store.room = { 30_000_000L }
        idle(300)
        assertFalse(Tape.on)
        assertEquals(2, stories.count { it.ms in 3900..4100 })
        // And with no room, the question says so and offers no button.
        a.go("question", "sita")
        assertNull(a.find("record"))
    }

    @Test fun silenceBringsOneSmallLineAndOnlyAfterTwelveSeconds() {
        family()
        val a = open()
        a.go("question", "sita"); a.tap("record")
        mic.hear(5.0); mic.hear(10.0, 0.0005); idle(300)
        assertEquals("", (a.find("prompt") as android.widget.TextView).text.toString())
        mic.hear(4.0, 0.0005); idle(300)
        assertEquals("और फिर?", (a.find("prompt") as android.widget.TextView).text.toString())
        mic.hear(2.0); idle(300)
        assertEquals("", (a.find("prompt") as android.widget.TextView).text.toString())
    }

    @Test fun listeningBeginsAtTheFirstSecondAndAMarkLeadsToItsMoment() {
        family()
        val a = open()
        val player = a.player as FakePlayer
        a.tap("patch-rain")
        a.tap("play")
        assertEquals(0, player.position)
        assertEquals("rain.m4a", player.file!!.name)
        a.unfold()
        a.tap("goto-0")
        assertEquals(9000, player.position)
        a.tap("play")
        assertFalse(player.playing)
        a.goBack()
        assertEquals("home", a.page)
    }

    @Test fun wordsBeingTypedSurvivePlayingAndTurningThePhone() {
        family()
        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = c.get().also { it.player = FakePlayer() }
        a.tap("patch-rain")
        a.unfold()
        a.type("words", "आधा लिखा")
        a.tap("play")
        assertEquals("आधा लिखा", (a.find("words") as EditText).text.toString())
        a.type("words", "पूरा लिखा")
        c.recreate()
        assertEquals("story", c.get().page)
        assertEquals("पूरा लिखा", vault.load().story("rain")!!.words)
    }

    @Test fun takingOutWaitsSevenDaysAndTheAskingTakesEverything() {
        family()
        val a = open()
        fun yes() {
            a.unfold()
            a.tap("take-out")
            org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick()
            idle()
        }
        a.tap("patch-rain"); yes()
        assertNull(a.find("patch-rain"))
        a.tap("drawer"); a.tap("back-rain")
        assertEquals(0, vault.load().story("rain")!!.out)
        a.goBack(); a.tap("patch-yes"); yes()
        assertEquals(listOf("yes", "rain", "train").sorted(), stories.filter { it.out != 0L }.map { it.id }.sorted())
        Store.now = { 1_800_000_000_000L + Vault.DRAWER }
        open()
        assertEquals(listOf("usha-yes", "laughed").sorted(), stories.map { it.id }.sorted())
        assertEquals(2, vault.audio.list()!!.size)
    }

    @Test fun theTreeSpeaksAndTwoWhoAreOneBecomeOne() {
        family()
        vault.change { it.with(Person("dadi", "सीता देवी")) }
        val a = open()
        val player = a.player as FakePlayer
        a.tap("tree")
        a.tap("tree-sita")
        assertEquals("yes.m4a", player.file!!.name)
        assertEquals(0, player.position)
        a.tap("tree-ram")
        a.tap("same-dadi-sita")
        assertEquals(5, vault.load().people.size)
    }

    @Test fun aCopyGoesOutAndComesBackOnAnotherPhone() {
        family()
        val a = open()
        assertTrue(a.words().contains("5 कहानियाँ सिर्फ़ इसी फ़ोन में हैं"))
        val uri = Uri.parse("content://test/copy.zip")
        val out = ByteArrayOutputStream()
        shadowOf(app.contentResolver).registerOutputStream(uri, out)
        shadowOf(app.contentResolver).registerInputStreamSupplier(uri) { ByteArrayInputStream(out.toByteArray()) }
        assertEquals(Give.Copied(5, 0), Give.zip(app, uri))
        assertTrue(out.size() > 100_000)
        a.go("home")
        assertFalse(a.words().contains("सिर्फ़ इसी फ़ोन"))

        app.filesDir.resolve("quilt").deleteRecursively()
        val theirs = Give.fromZip(app, ByteArrayInputStream(out.toByteArray()))
        assertEquals(5, dadi.core.join(vault, theirs).fresh)
        assertEquals(5, stories.size)
        assertTrue(stories.all { vault.audio(it).isFile })
        assertTrue(vault.photo("p-old.jpg").isFile)
    }

    @Test fun aZipThatIsNotACopyIsSaidSo() {
        family()
        val before = vault.load()
        assertTrue(runCatching { Give.fromZip(app, ByteArrayInputStream("not a zip".toByteArray())) }.exceptionOrNull() is dadi.core.BadCopy)
        assertEquals(before, vault.load())
    }

    @Test fun theLanguageStays() {
        val a = open()
        a.tap("language")
        assertTrue(a.words().contains("Sit together"))
        assertTrue(open().words().contains("Sit together"))
    }
}
