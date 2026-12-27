package dadi.core

import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

/** Her voice drawn as running stitch: eight stitches to a second, one byte of loudness each. Nothing is left out. */
object Stitches {
    const val PER_SECOND = 8

    /** Loudness on a fixed scale of 60 dB, so that the number means the same in every recording. */
    fun level(rms: Double): Int = if (rms <= 0.0) 0 else ((20 * log10(rms) + 60) / 60 * 255).toInt().coerceIn(0, 255)

    /** Heights from 0 to 1 for drawing: the loud moments of this story are tall, silence stays flat. */
    fun heights(levels: ByteArray): FloatArray {
        if (levels.isEmpty()) return FloatArray(0)
        val all = IntArray(levels.size) { levels[it].toInt() and 0xff }
        val sorted = all.sorted()
        // Never stretch a silent room into a shout: the top is at least -30 dB.
        val top = maxOf(sorted[(sorted.size - 1) * 97 / 100], 128)
        val floor = maxOf(top - 128, 0)
        return FloatArray(all.size) { ((all[it] - floor).toFloat() / (top - floor)).coerceIn(0f, 1f).pow(1.2f) }
    }

    /**
     * At most `most` stitches, so that an hour of talk is still a patch and not a wall: each is then the middle of
     * a few, stretched again so that talk and quiet stay apart.
     */
    fun fit(heights: FloatArray, most: Int): FloatArray {
        if (heights.size <= most || most <= 0) return heights
        val out = FloatArray(most) { i ->
            val from = (i.toLong() * heights.size / most).toInt()
            val to = ((i + 1L) * heights.size / most).toInt()
            var sum = 0f
            for (k in from until to) sum += heights[k]
            sum / (to - from)
        }
        val top = out.max()
        if (top > 0) for (i in out.indices) out[i] /= top
        return out
    }

    /** Which of `stitches` drawn stitches the knot for a moment at `ms` of `length` sits on. */
    fun knot(ms: Long, length: Long, stitches: Int): Int =
        if (length <= 0 || stitches <= 0) 0 else (ms.toDouble() / length * stitches).toInt().coerceIn(0, stitches - 1)

    fun encode(levels: ByteArray): String = java.util.Base64.getEncoder().encodeToString(levels)
    fun decode(text: String): ByteArray = runCatching { java.util.Base64.getDecoder().decode(text) }.getOrDefault(ByteArray(0))
}

/** Takes sound as it comes and hands out a stitch for every eighth of a second. */
class Stitcher(private val rate: Int = 44100) {
    private var sum = 0.0
    private var count = 0
    private var made = 0L
    private var seen = 0L

    fun add(samples: ShortArray, n: Int = samples.size, out: (Int) -> Unit) {
        for (k in 0 until n) {
            val v = samples[k] / 32768.0
            sum += v * v; count++; seen++
            if (seen * Stitches.PER_SECOND >= (made + 1) * rate) finish(out)
        }
    }

    fun finish(out: (Int) -> Unit) {
        if (count == 0) return
        out(Stitches.level(sqrt(sum / count)))
        made++; sum = 0.0; count = 0
    }
}
