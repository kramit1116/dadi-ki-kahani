package dadi.app

import android.media.AudioAttributes
import android.media.MediaPlayer
import java.io.File

/** Plays one story, always from the start unless somebody asks for another place. */
interface Player {
    fun play(file: File, fromMs: Long, ended: () -> Unit)
    fun pause()
    fun resume()
    fun seek(ms: Long)
    val position: Long
    val playing: Boolean
    fun stop()
}

class PhonePlayer : Player {
    private var media: MediaPlayer? = null

    override fun play(file: File, fromMs: Long, ended: () -> Unit) {
        stop()
        val m = MediaPlayer()
        val ok = runCatching {
            m.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            m.setDataSource(file.path)
            m.prepare()
            if (fromMs > 0) m.seekTo(fromMs, MediaPlayer.SEEK_CLOSEST)
            m.setOnCompletionListener { ended() }
            m.start()
        }.isSuccess
        if (ok) media = m else { m.release(); ended() }
    }

    override fun pause() { media?.takeIf { it.isPlaying }?.pause() }
    override fun resume() { media?.start() }
    override fun seek(ms: Long) { media?.seekTo(ms, MediaPlayer.SEEK_CLOSEST) }
    override val position get() = media?.currentPosition?.toLong() ?: 0L
    override val playing get() = media?.isPlaying == true
    override fun stop() { media?.release(); media = null }
}
