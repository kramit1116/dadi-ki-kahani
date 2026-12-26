package dadi.app

import android.content.Context
import dadi.core.PageFonts
import dadi.core.Questions
import dadi.core.Vault
import java.io.File

object Store {
    private var vault: Vault? = null
    private var questions: Questions? = null
    var now: () -> Long = { System.currentTimeMillis() }
    var fontBytes: (Context, String) -> ByteArray = { c, name -> c.assets.open("fonts/$name").use { it.readBytes() } }
    var room: (Context) -> Long = { it.filesDir.usableSpace }

    @Synchronized
    fun vault(c: Context): Vault {
        val dir = File(c.filesDir, "quilt")
        return vault?.takeIf { it.dir == dir && dir.isDirectory } ?: Vault(dir).also { vault = it }
    }

    fun questions(): Questions = questions ?: Questions.load().also { questions = it }
    fun fonts(c: Context) = PageFonts(fontBytes(c, "tiro.ttf"), fontBytes(c, "olchiki.ttf"))
    private fun prefs(c: Context) = c.getSharedPreferences("dadi", Context.MODE_PRIVATE)
    fun words(c: Context) = Words(prefs(c).getBoolean("hindi", true))
    fun hindi(c: Context, on: Boolean) = prefs(c).edit().putBoolean("hindi", on).apply()

    /** Which stories are already in a copy somewhere: only what was read back counts. */
    fun given(c: Context): Set<String> = prefs(c).getStringSet("given", emptySet())!!.toSet()
    fun gave(c: Context, ids: kotlin.collections.Collection<String>) = prefs(c).edit().putStringSet("given", given(c) + ids).apply()

    /**
     * Seconds of recording there is still room for. Finishing writes a second copy of the whole story, so what
     * has been recorded already (`recordedMs`) needs its room again, on top of twice the seconds still to come.
     */
    fun roomSeconds(c: Context, recordedMs: Long = 0): Long = maxOf(0, room(c) - 30_000_000L - recordedMs * 13) / 27_000L
}
