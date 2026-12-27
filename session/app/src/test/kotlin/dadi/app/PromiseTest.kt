package dadi.app

import android.app.NotificationManager
import android.net.Uri
import android.os.Bundle
import dadi.core.Person
import dadi.core.Stitches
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
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.sin
import kotlin.random.Random

/** The two promises: only a yes opens anything, and a long story, the one worth having, ends well. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h720dp-xhdpi")
class PromiseTest {
    @Before fun fresh() = phone()

    private val vault: Vault get() = Store.vault(app)

    private fun sita() = vault.change { it.with(Person("sita", "सीता देवी", "दादी", 1941, woman = true)) }

    private fun MainActivity.askAndStop() {
        go("ask", "sita"); tap("start-asking"); mic.hear(4.0); tap("that-was-it"); tap("yes-done")
        assertEquals("agreed", page)
    }

    @Test fun leavingTheQuestionUnansweredIsNotAYes() {
        sita()
        val a = open()
        a.askAndStop()
        a.goBack()
        a.go("home")
        a.tap("sit-sita")
        assertEquals("agreed", a.page)
        assertNull(a.find("record"))
        assertTrue(vault.load().forCopies().stories.isEmpty())
        a.shot("promise-did-they-say-yes")
        a.tap("hear-asking")
        assertTrue((a.player as FakePlayer).playing)
        a.tap("said-yes")
        assertEquals("question", a.page)
        assertFalse((a.player as FakePlayer).playing)
        assertEquals(1, vault.load().forCopies().stories.size)
    }

    @Test fun aPhoneThatDiedDuringTheAskingAsksAgain() {
        sita()
        val rec = vault.record(Story(id = "cut", number = 0, person = "sita", consent = true))
        FakeMic().also { m -> m.start({ rec.frame(it) }, { _, _ -> }, {}, {}); m.hear(1.0) }
        val a = open()
        a.tap("sit-sita")
        assertEquals("agreed", a.page)
        a.tap("ask-again")
        assertEquals("ask", a.page)
        assertNull(vault.load().story("cut"))
    }

    @Test fun storiesWithoutAYesStayAndTheFirstPageSaysWhy() {
        sita()
        val a = open()
        a.tap("just-talking"); mic.hear(5.0); a.tap("that-was-it"); a.tap("yes-done")
        a.tap("who-sita")
        assertEquals("ask", a.page)
        a.goBack(); a.go("home")
        assertTrue(vault.load().forCopies().stories.isEmpty())
        assertTrue(a.words(), a.words().contains("‘हाँ’ नहीं मिली"))
        a.shot("promise-home-no-yes")
        a.tap("yes-sita")
        assertEquals("ask", a.page)
    }

    @Test fun theDrawerSaysThatNothingGoesWithoutTheAsking() {
        family()
        val a = open()
        a.tap("patch-yes"); a.unfold(); a.tap("take-out")
        org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle()
        a.tap("drawer"); a.tap("back-rain")
        assertTrue(a.words(), a.words().contains("पूछने वाली कहानी निकाली हुई है"))
        assertFalse(vault.load().forCopies().stories.any { it.id == "rain" })
        a.go("story", "rain"); a.unfold()
        assertTrue(a.words().contains("प्रति में नहीं जाती"))
    }

    private fun dialog() = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()

    /** The asking is taken out and two of their stories are brought back: a no is now one touch from them. */
    private fun MainActivity.storiesWaitingForAYes() {
        go("story", "yes"); unfold(); tap("take-out")
        dialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle()
        tap("drawer"); tap("back-rain"); tap("back-train")
        go("home")
    }

    @Test fun aNoNeverDestroysStoriesWithOneTouch() {
        family()
        val a = open()
        a.storiesWaitingForAYes()
        a.tap("yes-sita")
        assertEquals("ask", a.page)
        a.tap("said-no")
        val asked = shadowOf(dialog()).message.toString()
        assertTrue(asked, asked.contains("सीता देवी की 2 कहानियाँ"))
        dialog().getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick(); idle()
        assertEquals("ask", a.page)
        assertEquals(0L, vault.load().story("rain")!!.out)
        a.tap("said-no")
        dialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle()
        assertEquals("home", a.page)
        val after = vault.load()
        for (id in listOf("yes", "rain", "train")) {
            assertTrue(id, after.story(id)!!.out != 0L)
            assertTrue(id, vault.audio(after.story(id)!!).exists())
        }
        assertTrue(after.forCopies().stories.none { it.person == "sita" })
        a.tap("drawer")
        assertNotNull(a.find("delete-rain"))
        a.tap("back-rain")
        assertTrue(vault.load().forCopies().stories.none { it.person == "sita" })
    }

    @Test fun aNoToTheAskingAndWhatWasJustSaidGoesAtOnce() {
        sita()
        val a = open()
        a.tap("just-talking"); mic.hear(5.0); a.tap("that-was-it"); a.tap("yes-done")
        a.tap("who-sita")
        a.tap("start-asking"); mic.hear(4.0); a.tap("that-was-it"); a.tap("yes-done")
        assertEquals("agreed", a.page)
        a.tap("said-no")
        assertEquals("home", a.page)
        assertTrue(vault.load().stories.isEmpty())
        assertTrue(vault.audio.listFiles().orEmpty().isEmpty())
    }

    @Test fun joiningACopyFromBeforeTheNoBringsNoYesBack() {
        family()
        val old = File(app.cacheDir, "old").apply { deleteRecursively() }
        dadi.core.export(vault, vault.load(), Store.fonts(app), dadi.core.folderSink(old))
        val a = open()
        a.storiesWaitingForAYes()
        a.tap("yes-sita"); a.tap("said-no")
        dialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle()
        dadi.core.join(vault, dadi.core.open(old))
        a.go("home")
        a.tap("drawer"); a.tap("back-yes"); a.tap("back-rain")
        assertTrue(vault.load().forCopies().stories.none { it.person == "sita" })
        a.go("home")
        a.tap("sit-sita")
        assertEquals("agreed", a.page)
        assertTrue(a.words(), a.words().contains("इन्होंने मना किया था"))
        a.shot("promise-said-no-before")
        a.tap("said-yes")
        assertTrue(vault.load().forCopies().stories.any { it.id == "rain" })
    }

    @Test fun aRefusedAskingGoesAtOnceAlsoTheNextDay() {
        sita()
        val a = open()
        a.askAndStop()
        a.go("home")
        val day = System.currentTimeMillis() + 2 * 86_400_000
        Store.now = { day }
        a.tap("yes-sita")
        a.tap("said-no")
        assertEquals("home", a.page)
        assertTrue(vault.load().stories.isEmpty())
        assertTrue(vault.audio.listFiles().orEmpty().isEmpty())
        assertTrue("sita" in vault.load().no)
    }

    @Test fun theNumberSaidDoesNotCountWhatIsAlreadyInTheDrawer() {
        family()
        val a = open()
        a.go("story", "train"); a.unfold(); a.tap("take-out")
        dialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle()
        a.go("ask", "sita")
        a.tap("said-no")
        val asked = shadowOf(dialog()).message.toString()
        assertTrue(asked, asked.contains("सीता देवी की 1 कहानी"))
    }

    @Test fun anAnswerThatIsMissingIsAskedForAndIsNotCountedAsAStory() {
        sita()
        val a = open()
        a.askAndStop()
        a.go("home")
        assertTrue(a.words(), a.words().contains("जवाब दर्ज नहीं हुआ"))
        assertFalse(a.words(), a.words().contains("1 कहानी"))
        a.tap("yes-sita")
        assertEquals("agreed", a.page)
        a.shot("promise-said-no-apart")
    }

    /** A disk of a given size, with what the vault holds on it taken off. */
    private fun disk(size: Long) {
        Store.room = { size - File(app.filesDir, "quilt").walk().filter { it.isFile }.sumOf { it.length() } }
    }

    @Test fun aStoryOnANearlyFullPhoneStopsWhileItCanStillBeFinished() {
        sita()
        disk(60_000_000)
        val a = open()
        a.tap("just-talking")
        var minutes = 0
        while (Tape.on && minutes < 200) { mic.hear(60.0); minutes++; idle(200) }
        assertFalse(Tape.on)
        assertTrue("$minutes minutes", minutes in 10..40)
        val story = vault.load().stories.single()
        assertEquals(minutes * 60.0, story.ms / 1000.0, 1.0)
        assertTrue(vault.unfinished().isEmpty())
        assertTrue("there was still room after finishing", Store.room(app) > 0)
    }

    @Test fun aStoryThatCannotBeFinishedIsSaidToBeSafeAtEveryStart() {
        family()
        val rec = vault.record(Story(id = "cut", number = 0, person = "sita"))
        FakeMic().also { m -> m.start({ rec.frame(it) }, { _, _ -> }, {}, {}); m.hear(60.0) }
        rec.close()
        // Something in the way of the finished file, as a full disk is.
        File(vault.audio, "cut.part/x").apply { parentFile!!.mkdirs(); writeText("x") }
        Store.room = { 5_000_000L }
        repeat(2) {
            val a = open()
            assertTrue(a.words(), a.words().contains("कहानी सुरक्षित है, पर उसे पूरा करने की जगह नहीं है"))
            a.shot("promise-no-room-to-finish")
        }
        assertEquals(listOf("cut"), vault.unfinished())
        File(vault.audio, "cut.part").deleteRecursively()
        val a = open()
        assertTrue(a.words().contains("वह सुरक्षित है"))
        assertEquals(60.0, vault.load().story("cut")!!.ms / 1000.0, 0.1)
    }

    @Test fun stoppingWhenItCannotBeFinishedDoesNotSayNothingWasRecorded() {
        sita()
        val a = open()
        a.tap("just-talking"); mic.hear(5.0)
        File(vault.audio, "${Tape.story!!.id}.part/x").apply { parentFile!!.mkdirs(); writeText("x") }
        a.tap("that-was-it"); a.tap("yes-done")
        assertEquals("home", a.page)
        assertFalse(a.words(), a.words().contains("कुछ रिकॉर्ड नहीं हुआ"))
        assertTrue(a.words().contains("कहानी सुरक्षित है"))
    }

    @Test fun aFullPhoneEndsTheStoryEvenWithThePageGone() {
        sita()
        assertTrue(Tape.start(app, Story(id = "gone", number = 0, person = "sita")))
        mic.hear(5.0)
        Store.room = { 20_000_000L }
        mic.hear(10.0)
        idle(3000)
        assertFalse(Tape.on)
        assertNotNull(vault.load().story("gone"))
        val note = shadowOf(app.getSystemService(NotificationManager::class.java)).getNotification(2)
        assertTrue(note.extras.getString(android.app.Notification.EXTRA_TEXT)!!.contains("जगह"))
    }

    /** A story of so many minutes, talk and pauses, without making an hour of samples. */
    private fun long(id: String, minutes: Int, number: Int) {
        val rec = vault.record(Story(id = id, number = 0, person = "sita", questionHi = "पहली बार रेल में कब बैठीं?", questionEn = "When were you first on a train?", told = "2026-11-14"))
        val r = Random(number)
        val frame = ByteArray(24)
        repeat(minutes * 60 * 43) { rec.frame(frame) }
        repeat(minutes * 60 * 8) { k -> rec.stitch(if (sin(k / 97.0) + sin(k / 411.0) < -0.4) 30 + r.nextInt(20) else 120 + (r.nextInt(90) * (1.2 + sin(k / 700.0))).toInt().coerceAtMost(130)) }
        rec.close()
        vault.finish(id)
    }

    @Test fun aStoryOfTenOrSixtyMinutesKeepsPlayOnTheFirstScreen() {
        family()
        long("ten", 10, 1)
        long("hour", 60, 2)
        val a = open()
        for (id in listOf("ten", "hour")) {
            a.go("story", id)
            a.shot("promise-story-$id")
            val scroll = a.root().all().filterIsInstance<android.widget.ScrollView>().first()
            val play = a.find("play")!!
            var bottom = 0
            var v: android.view.View = play
            while (v !== scroll) { bottom += v.top; v = v.parent as android.view.View }
            bottom += play.height
            assertTrue("play ends at $bottom", bottom <= a.resources.displayMetrics.heightPixels)
            val thread = a.find("thread")!!
            assertTrue("thread is ${thread.height} px", thread.height <= 6 * 38 * a.resources.displayMetrics.density)
        }
        val page = dadi.core.page(vault.load().forCopies(), Store.fonts(app))
        File(System.getProperty("shots.dir"), "long.html").writeText(page)
    }

    @Test fun joiningNeverDestroysAStoryOfThisPhoneAndSaysWhatItMoves() {
        family()
        val uri = Uri.parse("content://test/aunt.zip")
        // The aunt's phone: the same stories, one of them removed there.
        vault.save(vault.load())
        val mine = vault.load()
        vault.save(mine.copy(stories = mine.stories.filter { it.id != "train" }, removed = mapOf("train" to 2)))
        val out = ByteArrayOutputStream()
        shadowOf(app.contentResolver).registerOutputStream(uri, out)
        shadowOf(app.contentResolver).registerInputStreamSupplier(uri) { ByteArrayInputStream(out.toByteArray()) }
        assertNotNull(Give.zip(app, uri))
        vault.save(mine)

        val a = open()
        a.go("give")
        a.onActivityResultForTest(12, uri)
        assertEquals("join", a.page)
        assertTrue(a.words(), a.words().contains("निकाल दी गई हैं") && a.words().contains("पहली बार रेल"))
        a.shot("promise-join")
        a.tap("join-now")
        val train = vault.load().story("train")!!
        assertEquals(Store.now(), train.out)
        assertTrue(vault.audio(train).isFile)
        a.go("drawer")
        assertTrue(a.words(), a.words().contains("प्रति में यह निकाली गई थी"))
        a.shot("promise-drawer")
        a.tap("back-train")
        assertEquals("", vault.load().story("train")!!.why)
    }

    @Test fun aMissingSoundIsNotCountedAsGiven() {
        family()
        File(vault.audio, "train.m4a").delete()
        val uri = Uri.parse("content://test/copy.zip")
        val out = ByteArrayOutputStream()
        shadowOf(app.contentResolver).registerOutputStream(uri, out)
        shadowOf(app.contentResolver).registerInputStreamSupplier(uri) { ByteArrayInputStream(out.toByteArray()) }
        assertEquals(Give.Copied(4, 1), Give.zip(app, uri))
        assertFalse("train" in Store.given(app))
    }

    @Test fun anOldPhotoSurvivesTheAppBeingThrownAwayBehindTheCamera() {
        family()
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = controller.get()
        idle()
        a.go("story", "rain"); a.unfold(); a.tap("story-photo")
        val dialog = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()
        shadowOf(dialog).clickOnItem(1); idle()
        val state = Bundle()
        controller.saveInstanceState(state).pause().stop().destroy()
        val next = Robolectric.buildActivity(MainActivity::class.java).create(state).start().resume().get()
        val uri = Uri.parse("content://test/photo.jpg")
        shadowOf(app.contentResolver).registerInputStreamSupplier(uri) { vault.photo("p-old.jpg").readBytes().inputStream() }
        next.onActivityResultForTest(21, uri)
        assertTrue(vault.load().story("rain")!!.photo != null)
    }
}
