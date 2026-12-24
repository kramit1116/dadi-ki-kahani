package dadi.app

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every screen, drawn, to be looked at: small and ordinary phones, both languages, and large letters. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h720dp-xhdpi")
class ShotsTest {
    @Before fun fresh() = phone()

    private fun tour(prefix: String) {
        family()
        val a = open()
        a.shot("$prefix-home")
        a.go("question", "sita"); a.shot("$prefix-question")
        a.tap("record"); mic.hear(7.0); idle(1800); a.shot("$prefix-recording")
        mic.hear(13.0, 0.001); idle(400); a.shot("$prefix-silence")
        a.tap("that-was-it"); a.shot("$prefix-that-was-it")
        a.tap("yes-done"); a.shot("$prefix-after")
        a.go("story", "rain"); a.shot("$prefix-story")
        a.tap("play"); (a.player as FakePlayer).position = 11_000; idle(300); a.shot("$prefix-playing")
        a.go("story", "train"); a.shot("$prefix-story-photo")
        a.go("tree"); a.shot("$prefix-tree")
        a.go("person", "sita"); a.shot("$prefix-person")
        a.go("ask", "anil"); a.shot("$prefix-ask")
        a.go("give"); a.shot("$prefix-give")
    }

    @Test fun hindi() = tour("hi")

    @Test fun english() { Store.hindi(app, false); tour("en") }

    @Test @Config(qualifiers = "w320dp-h568dp-xhdpi") fun smallPhoneLargeLetters() {
        RuntimeEnvironment.setFontScale(2f)
        tour("large")
    }

    @Test fun anEmptyPhone() { open().shot("empty") }
}
