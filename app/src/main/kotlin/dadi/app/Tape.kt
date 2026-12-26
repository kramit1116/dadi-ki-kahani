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

    private val handler by lazy { Handler(Looper.getMainLooper()) }
    /** Stories being finished now. */
    private val finishing = java.util.Collections.synchronizedSet(HashSet<String>())
    /** True while what was cut off earlier is being kept, away from the screen's thread. */
    var recovering = false
    /** Cut-off stories that have been kept and not yet told about. */
    val cutOff = ArrayList<String>()
    /** Told, on the screen's thread, when the recovery is over. */
    var recovered: (() -> Unit)? = null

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
        val app = context.applicationContext
        var count = 0
        val started = source.start(
            frame = { data ->
                if (!interrupted) {
                    runCatching { rec.frame(data) }.onFailure { full(app, story.id) }
                    // The page watches the room too, but the page can be swiped away while this goes on.
                    if (++count % 200 == 0 && Store.roomSeconds(app, rec.ms) < 60) full(app, story.id)
                }
            },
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
            failed = { stopped = "mic"; endIfNobodyDoes(app, story.id) },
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

    private fun full(app: Context, id: String) {
        if (stopped != null) return
        stopped = "full"
        endIfNobodyDoes(app, id)
    }

    /** The recording page stops at once when it is there. If it is gone, stop here and say so in the bar. */
    private fun endIfNobodyDoes(app: Context, id: String) {
        handler.postDelayed({
            if (story?.id != id) return@postDelayed
            val why = stopped
            RecordService.stop(app)
            stop(app) { kept, safe ->
                val words = Store.words(app)
                RecordService.say(app, when {
                    !safe -> unfinishedNote(app) ?: words.notFinished
                    kept == null -> words.nothingHeard
                    why == "mic" -> words.endedMic
                    else -> words.endedFull
                })
            }
        }, 2000)
    }

    /** What to say while there is sound that could not be finished, or null. */
    fun unfinishedNote(context: Context): String? {
        val vault = Store.vault(context)
        val left = vault.unfinished().filter { it != story?.id && it !in finishing }
        if (left.isEmpty() || recovering) return null
        val need = left.sumOf { vault.unfinishedBytes(it) } + 30_000_000L
        val words = Store.words(context)
        return if (Store.room(context) < need) words.noRoomToFinish((need - Store.room(context)) / 1_000_000 + 10) else words.notFinished
    }

    fun mark(context: Context) {
        val s = story ?: return
        Store.vault(context).mark(s.id, ms)
    }

    /**
     * Ends and saves; `done` comes back on the screen's thread with the story, or null if there was no sound.
     * `safe` is false when the sound is on the phone and could not be finished.
     */
    fun stop(context: Context, keep: Boolean = true, done: (story: Story?, safe: Boolean) -> Unit) {
        val s = story ?: return done(null, true)
        val app = context.applicationContext
        val rec = recording
        live?.stop()
        live = null
        recording = null
        story = null
        finishing.add(s.id)
        background {
            runCatching { rec?.close() }
            val vault = Store.vault(app)
            val result = runCatching { if (keep) vault.finish(s.id) else { vault.discard(s.id); null } }
            finishing.remove(s.id)
            handler.post { done(result.getOrNull(), result.isSuccess) }
        }
    }

    /**
     * Recordings that did not end, after a dead battery or a kill, become stories now, away from the screen's
     * thread: an hour of talk takes a while. True if there is something to do.
     */
    fun recover(context: Context) {
        val vault = Store.vault(context)
        // Listed here and now, so that a recording started a moment later is never taken for a dead one.
        val left = vault.unfinished().filter { it != story?.id && it !in finishing }
        if (recovering || left.isEmpty()) return
        recovering = true
        background {
            val got = left.mapNotNull { runCatching { vault.finish(it) }.getOrNull()?.id }
            handler.post {
                recovering = false
                cutOff.addAll(got)
                recovered?.invoke()
            }
        }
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
