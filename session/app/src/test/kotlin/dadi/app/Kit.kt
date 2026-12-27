package dadi.app

import android.Manifest
import android.app.Activity
import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import dadi.core.Mark
import dadi.core.Person
import dadi.core.Story
import dadi.core.scan
import org.junit.Assert.assertNotNull
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.io.FileOutputStream
import java.time.Duration
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

val app: Application get() = RuntimeEnvironment.getApplication()

/** A microphone that says what the test tells it to. */
class FakeMic : Mic {
    lateinit var frame: (ByteArray) -> Unit
    private lateinit var sound: (ShortArray, Int) -> Unit
    lateinit var interrupted: (Boolean) -> Unit
    lateinit var failed: () -> Unit
    var going = false
    override fun start(frame: (ByteArray) -> Unit, sound: (ShortArray, Int) -> Unit, interrupted: (Boolean) -> Unit, failed: () -> Unit): Boolean {
        this.frame = frame; this.sound = sound; this.interrupted = interrupted; this.failed = failed
        going = true
        return true
    }
    override fun stop() { going = false }

    private val random = Random(4)

    /** Sound for this long, loud or quiet, as frames and as samples. */
    fun hear(seconds: Double, loud: Double = 0.3) {
        val frames = (seconds * 44100 / 1024).toInt()
        repeat(frames) { k ->
            frame(ByteArray(250).also { random.nextBytes(it) })
            val swell = loud * (0.15 + abs(sin(k / 9.0) * sin(k / 23.0)))
            sound(ShortArray(1024) { ((random.nextDouble() - 0.5) * 2 * swell * 32767).toInt().toShort() }, 1024)
        }
    }
}

/** What the system does when a picker comes back. */
fun MainActivity.onActivityResultForTest(code: Int, uri: android.net.Uri) {
    val m = MainActivity::class.java.getDeclaredMethod("onActivityResult", Int::class.java, Int::class.java, android.content.Intent::class.java)
    m.isAccessible = true
    m.invoke(this, code, Activity.RESULT_OK, android.content.Intent().setData(uri))
    idle()
}

class FakePlayer : Player {
    var file: File? = null
    var ended: (() -> Unit)? = null
    override var position = 0L
    override var playing = false
    override fun play(file: File, fromMs: Long, ended: () -> Unit) { this.file = file; position = fromMs; playing = true; this.ended = ended }
    override fun pause() { playing = false }
    override fun resume() { playing = true }
    override fun seek(ms: Long) { position = ms }
    override fun stop() { playing = false }
}

val mic = FakeMic()

/** A fresh phone, with the packaged things taken from the source tree. */
fun phone(hindi: Boolean = true) {
    val assets = File("../../app/src/main/assets/fonts")
    check(assets.isDirectory)
    Look.font = { Typeface.createFromFile(File(assets, "tiro.ttf")) }
    Store.fontBytes = { _, name -> File(assets, name).readBytes() }
    Store.room = { 8_000_000_000L }
    Store.now = { 1_800_000_000_000L }
    Store.hindi(app, hindi)
    Tape.mic = { mic }
    Tape.background = { it() }
    Tape.cutOff.clear()
    Tape.recovering = false
    Give.book = false
    shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
}

fun idle(ms: Long = 0) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

fun open(): MainActivity {
    val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
    a.player = FakePlayer()
    idle()
    return a
}

fun Activity.root(): ViewGroup = window.decorView as ViewGroup
fun View.all(): List<View> = listOf(this) + if (this is ViewGroup) (0 until childCount).flatMap { getChildAt(it).all() } else emptyList()
fun Activity.words(): String = root().all().filterIsInstance<TextView>().filter { it.visibility == View.VISIBLE }.joinToString("\n") { it.text }
fun Activity.find(tag: String): View? = root().all().firstOrNull { it.tag == tag }
fun Activity.tap(tag: String) {
    val v = find(tag)
    assertNotNull("no $tag on this screen:\n${words()}", v)
    v!!.performClick()
    idle()
}

/** Open what waits under the quiet line on a story's page. */
fun Activity.unfold() = tap("more")

/** Lay the screen out and draw it, the whole length of it, to a file. */
fun Activity.shot(name: String) {
    val d = resources.displayMetrics
    val scroll = root().all().filterIsInstance<android.widget.ScrollView>().first()
    scroll.measure(View.MeasureSpec.makeMeasureSpec(d.widthPixels, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(d.heightPixels, View.MeasureSpec.EXACTLY))
    val tall = maxOf(d.heightPixels, scroll.getChildAt(0).measuredHeight)
    scroll.measure(View.MeasureSpec.makeMeasureSpec(d.widthPixels, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(tall, View.MeasureSpec.EXACTLY))
    scroll.layout(0, 0, d.widthPixels, tall)
    val b = Bitmap.createBitmap(d.widthPixels, tall, Bitmap.Config.ARGB_8888)
    scroll.draw(Canvas(b))
    File(System.getProperty("shots.dir")!!).mkdirs()
    FileOutputStream(File(System.getProperty("shots.dir"), "$name.png")).use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    b.recycle()
}

/** A made-up old photograph, so that pictures show what one would do in the layout. */
fun photograph(file: File) {
    file.parentFile!!.mkdirs()
    val b = Bitmap.createBitmap(640, 440, Bitmap.Config.ARGB_8888)
    val c = Canvas(b)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    c.drawColor(Color.parseColor("#e9e2d2"))
    p.color = Color.parseColor("#8b8374"); c.drawRect(24f, 24f, 616f, 416f, p)
    p.color = Color.parseColor("#5d574c"); c.drawRect(24f, 300f, 616f, 416f, p)
    p.color = Color.parseColor("#d9d2c1")
    for ((x, h) in listOf(200f to 190f, 330f to 160f, 440f to 110f)) {
        c.drawCircle(x, 310f - h, h / 6, p)
        c.drawRoundRect(RectF(x - h / 4, 310f - h * 0.8f, x + h / 4, 340f), 30f, 30f, p)
    }
    FileOutputStream(file).use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }
}

/** A family who have sat together twice. */
fun family() {
    val vault = Store.vault(app)
    fun person(p: Person) = vault.change { it.copy(name = "सीता देवी").with(p) }
    person(Person("sita", "सीता देवी", "दादी", 1941, woman = true, language = "मगही"))
    person(Person("ram", "रामेश्वर", "दादा", 1936, gone = 2004, woman = false, partner = "sita"))
    person(Person("usha", "उषा", "बुआ", 1966, woman = true, language = "हिन्दी", parents = listOf("ram", "sita")))
    person(Person("anil", "अनिल", "पापा", 1963, woman = false, parents = listOf("ram", "sita")))
    person(Person("pihu", "पीहू", "", 1998, woman = true, parents = listOf("anil")))
    val fake = FakeMic()
    fun tell(id: String, who: String, seconds: Double, q: String = "", consent: Boolean = false, told: String = "2026-11-14", words: String = "", marks: List<Mark> = emptyList(), photo: String? = null) {
        val question = Store.questions()[q]
        val rec = vault.record(Story(id = id, number = 0, person = who, consent = consent, questionId = q, questionHi = question?.hi(true).orEmpty(), questionEn = question?.en.orEmpty(), told = told))
        val stitcher = dadi.core.Stitcher()
        fake.start({ rec.frame(it) }, { s, n -> stitcher.add(s, n) { rec.stitch(it) } }, {}, {})
        var left = seconds
        while (left > 0) { fake.hear(2.4, 0.4); fake.hear(0.7, 0.002); left -= 3.1 }
        rec.close()
        vault.finish(id)
        vault.change { c -> c.with(c.story(id)!!.copy(words = words, marks = marks, photo = photo, agreed = consent)) }
    }
    photograph(vault.photo("p-old.jpg"))
    tell("yes", "sita", 6.0, consent = true)
    tell("rain", "sita", 27.0, "house-1", words = "छत टपकती थी, और माँ हर जगह बर्तन रख देती थीं।", marks = listOf(Mark(9000, "बर्तनों की आवाज़")))
    tell("train", "sita", 18.0, "roads-2", words = "गया से पटना। खिड़की वाली जगह के लिए झगड़ा हुआ।", photo = "p-old.jpg")
    tell("usha-yes", "usha", 5.0, consent = true, told = "2026-11-15")
    tell("laughed", "usha", 12.0, "people-1", told = "2026-11-15")
}
