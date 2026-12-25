package dadi.app

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import dadi.core.Recording
import dadi.core.Stitcher
import dadi.core.Story
import java.io.ByteArrayOutputStream
import kotlin.concurrent.thread

/** Where sound comes from. `frame` gets AAC as the encoder gives it, `sound` the same moment as plain samples. */
interface Mic {
    fun start(frame: (ByteArray) -> Unit, sound: (ShortArray, Int) -> Unit, interrupted: (Boolean) -> Unit, failed: () -> Unit): Boolean
    fun stop()
}

/**
 * The one recording that can be going on. Every frame is on disk as it arrives; nothing is trimmed, levelled
 * or judged.
 */
object Tape {
    var mic: (Context) -> Mic = { PhoneMic(it) }
    /** Finishing hours of sound takes a while: off the screen's thread. */
    var background: (() -> Unit) -> Unit = { thread(name = "dadi-finish", block = it) }

    private var recording: Recording? = null
    private var live: Mic? = null
    private var stitcher = Stitcher()
    private val levels = ByteArrayOutputStream()

    @Volatile var story: Story? = null
        private set
    @Volatile var interrupted = false
        private set
    /** Set when the microphone stopped working or the room ran out, so that the screen can say so. */
    @Volatile var stopped: String? = null
    private var lastVoice = 0L

    val on get() = story != null
    val ms get() = recording?.ms ?: 0L
    fun levels(): ByteArray = synchronized(levels) { levels.toByteArray() }
    /** How long nobody has said anything, for the small "and then?". */
    val silentMs get() = ms - lastVoice

    fun start(context: Context, story: Story): Boolean {
        if (on) return false
        val vault = Store.vault(context)
        val rec = vault.record(story)
        val source = mic(context.applicationContext)
        synchronized(levels) { levels.reset() }
        stitcher = Stitcher(); interrupted = false; stopped = null; lastVoice = 0
        recording = rec
        this.story = story
        val started = source.start(
            frame = { data -> if (!interrupted) runCatching { rec.frame(data) }.onFailure { stopped = "full" } },
            sound = { samples, n ->
                if (!interrupted) stitcher.add(samples, n) { level ->
                    runCatching { rec.stitch(level) }
                    synchronized(levels) { levels.write(level) }
                    if (level > VOICE) lastVoice = rec.ms
                }
            },
            interrupted = { now ->
                // A call: nothing of it is kept, and a mark shows where the story was broken off.
                if (interrupted && !now) vault.mark(story.id, rec.ms)
                interrupted = now
            },
            failed = { stopped = "mic" },
        )
        if (!started) {
            this.story = null
            recording = null
            rec.close()
            vault.discard(story.id)
            return false
        }
        live = source
        return true
    }

    fun mark(context: Context) {
        val s = story ?: return
        Store.vault(context).mark(s.id, ms)
    }

    /** Ends and saves; `done` comes back on the screen's thread with the story, or null if there was no sound. */
    fun stop(context: Context, keep: Boolean = true, done: (Story?) -> Unit) {
        val s = story ?: return done(null)
        val app = context.applicationContext
        val rec = recording
        live?.stop()
        live = null
        recording = null
        story = null
        background {
            rec?.close()
            val vault = Store.vault(app)
            val result = if (keep) runCatching { vault.finish(s.id) }.getOrNull() else { vault.discard(s.id); null }
            Handler(Looper.getMainLooper()).post { done(result) }
        }
    }

    /** Recordings that did not end, after a dead battery or a kill, become stories now. */
    fun recover(context: Context): List<Story> {
        val vault = Store.vault(context)
        return vault.unfinished().filter { it != story?.id }.mapNotNull { runCatching { vault.finish(it) }.getOrNull() }
    }

    private const val VOICE = 100
}

/** The phone's microphone and its own AAC encoder: one voice, 44.1 kHz, 96 kbit a second. */
class PhoneMic(private val context: Context) : Mic {
    @Volatile private var going = false
    private var worker: Thread? = null

    @SuppressLint("MissingPermission")
    override fun start(frame: (ByteArray) -> Unit, sound: (ShortArray, Int) -> Unit, interrupted: (Boolean) -> Unit, failed: () -> Unit): Boolean {
        val rate = 44_100
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val record = runCatching {
            AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min * 4, rate * 2 * 4) /* room for four seconds, so that a busy phone loses nothing */)
        }.onFailure { Log.w(TAG, "no recorder", it) }.getOrNull() ?: return false
        if (record.state != AudioRecord.STATE_INITIALIZED) { Log.w(TAG, "recorder not ready, buffer $min"); record.release(); return false }
        val codec = runCatching {
            val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, rate, 1).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 96_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            }
            MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply { configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE); start() }
        }.onFailure { Log.w(TAG, "no AAC encoder", it) }.getOrNull() ?: run { record.release(); return false }
        runCatching { record.startRecording() }.onFailure { Log.w(TAG, "startRecording refused", it) }
        if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) { Log.w(TAG, "the microphone did not start"); record.release(); codec.release(); return false }
        going = true
        val audio = context.getSystemService(AudioManager::class.java)
        worker = thread(name = "dadi-record", priority = Thread.MAX_PRIORITY) {
            val samples = ShortArray(2048)
            val info = MediaCodec.BufferInfo()
            var fed = 0L
            var silenced = false
            var ok = true
            fun drain(wait: Long): Boolean {
                while (true) {
                    val o = codec.dequeueOutputBuffer(info, wait)
                    if (o == MediaCodec.INFO_TRY_AGAIN_LATER) return false
                    if (o < 0) continue
                    if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                        val data = ByteArray(info.size)
                        codec.getOutputBuffer(o)!!.apply { position(info.offset); get(data) }
                        frame(data)
                    }
                    codec.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return true
                }
            }
            try {
                while (going) {
                    val n = record.read(samples, 0, samples.size)
                    if (n <= 0) { ok = false; break }
                    val call = audio.mode == AudioManager.MODE_IN_CALL || audio.mode == AudioManager.MODE_IN_COMMUNICATION ||
                        (Build.VERSION.SDK_INT >= 29 && record.activeRecordingConfiguration?.isClientSilenced == true)
                    if (call != silenced) { silenced = call; interrupted(call) }
                    if (call) continue
                    sound(samples, n)
                    var i = -1
                    while (i < 0) { i = codec.dequeueInputBuffer(10_000); if (i < 0) drain(0) }
                    val input = codec.getInputBuffer(i)!!
                    input.clear()
                    input.order(java.nio.ByteOrder.nativeOrder()).asShortBuffer().put(samples, 0, n)
                    codec.queueInputBuffer(i, 0, n * 2, fed * 1_000_000 / rate, 0)
                    fed += n
                    drain(0)
                }
                val i = codec.dequeueInputBuffer(100_000)
                if (i >= 0) {
                    codec.queueInputBuffer(i, 0, 0, fed * 1_000_000 / rate, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    var tries = 0
                    while (!drain(10_000) && ++tries < 100) Unit
                }
            } catch (e: Exception) {
                ok = false
            } finally {
                runCatching { record.stop() }
                record.release()
                runCatching { codec.stop() }
                codec.release()
                if (!ok && going) failed()
            }
        }
        return true
    }

    private companion object {
        const val TAG = "dadi"
    }

    /** Waits until the last frame has been handed over. */
    override fun stop() {
        going = false
        worker?.join(3000)
    }
}
