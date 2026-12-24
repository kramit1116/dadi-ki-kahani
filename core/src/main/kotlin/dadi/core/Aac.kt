package dadi.core

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.OutputStream
import java.nio.ByteBuffer

/** One frame of AAC as it was written to disk while recording: `at` and `size` are the frame without its header. */
class Frame(val at: Int, val size: Int)
class Adts(val frames: List<Frame>, val rateIndex: Int, val channels: Int, val whole: Int)

val RATES = intArrayOf(96000, 88200, 64000, 48000, 44100, 32000, 24000, 22050, 16000, 12000, 11025, 8000)

/**
 * Reads a file that may have been cut anywhere, or have rubbish or a hole of zeros in it (a battery that dies
 * while the file system is writing). Every frame that is whole is kept; a frame counts only if another one, or
 * the end of the file, follows it.
 */
fun scan(bytes: ByteArray): Adts = scan(ByteBuffer.wrap(bytes))

/** The same for a file mapped into memory, so that hours of sound need no room of their own. */
fun scan(b: ByteBuffer): Adts {
    val size = b.limit()
    fun head(i: Int): Int { // the length of the frame that starts here, or 0
        if (i + 7 > size || b[i] != 0xff.toByte() || (b[i + 1].toInt() and 0xf6) != 0xf0) return 0
        val rate = (b[i + 2].toInt() shr 2) and 15
        val n = ((b[i + 3].toInt() and 3) shl 11) or ((b[i + 4].toInt() and 0xff) shl 3) or ((b[i + 5].toInt() and 0xff) shr 5)
        return if (rate < RATES.size && n > 7) n else 0
    }
    val out = ArrayList<Frame>()
    var i = 0; var rate = 4; var ch = 1; var end = 0
    while (i + 7 <= size) {
        val n = head(i)
        if (n == 0 || i + n > size || (i + n + 7 <= size && head(i + n) == 0)) { i++; continue }
        if (out.isEmpty()) { rate = (b[i + 2].toInt() shr 2) and 15; ch = ((b[i + 2].toInt() and 1) shl 2) or ((b[i + 3].toInt() shr 6) and 3) }
        val skip = if (b[i + 1].toInt() and 1 == 1) 7 else 9
        out += Frame(i + skip, n - skip); i += n; end = i
    }
    return Adts(out, rate, ch, end)
}

private fun box(type: String, fill: DataOutputStream.() -> Unit): ByteArray {
    val body = ByteArrayOutputStream().also { DataOutputStream(it).fill() }.toByteArray()
    return ByteArrayOutputStream().also { DataOutputStream(it).run { writeInt(8 + body.size); writeBytes(type); write(body) } }.toByteArray()
}
private fun DataOutputStream.zeros(n: Int) = write(ByteArray(n))
private fun DataOutputStream.matrix() { for (v in intArrayOf(0x10000, 0, 0, 0, 0x10000, 0, 0, 0, 0x40000000)) writeInt(v) }

/** The same frames, not one bit changed, in an ordinary .m4a that any player opens and can seek in. No dates in it: the same recording gives the same bytes. */
fun m4a(b: ByteArray, a: Adts): ByteArray = ByteArrayOutputStream().also { m4a(ByteBuffer.wrap(b), a, it) }.toByteArray()

fun m4a(b: ByteBuffer, a: Adts, out: OutputStream) {
    val rate = RATES[a.rateIndex]; val length = a.frames.size * 1024
    val ftyp = box("ftyp") { writeBytes("M4A "); writeInt(0); writeBytes("M4A mp42isom") }
    val config = (2 shl 11) or (a.rateIndex shl 7) or (a.channels shl 3)
    fun moov(offset: Int) = box("moov") {
        write(box("mvhd") { zeros(12); writeInt(rate); writeInt(length); writeInt(0x10000); writeShort(0x100); zeros(10); matrix(); zeros(24); writeInt(2) })
        write(box("trak") {
            write(box("tkhd") { writeInt(7); zeros(8); writeInt(1); zeros(4); writeInt(length); zeros(12); writeShort(0x100); zeros(2); matrix(); zeros(8) })
            write(box("mdia") {
                write(box("mdhd") { zeros(12); writeInt(rate); writeInt(length); writeShort(0x55c4); zeros(2) })
                write(box("hdlr") { zeros(8); writeBytes("soun"); zeros(12); writeBytes("voice"); zeros(1) })
                write(box("minf") {
                    write(box("smhd") { zeros(8) })
                    write(box("dinf") { write(box("dref") { zeros(4); writeInt(1); write(box("url ") { writeInt(1) }) }) })
                    write(box("stbl") {
                        write(box("stsd") { zeros(4); writeInt(1); write(box("mp4a") {
                            zeros(6); writeShort(1); zeros(8); writeShort(a.channels); writeShort(16); zeros(4); writeInt(rate shl 16)
                            write(box("esds") { zeros(4)
                                writeByte(3); writeByte(25); writeShort(0); writeByte(0)
                                writeByte(4); writeByte(17); writeByte(0x40); writeByte(0x15); zeros(3); writeInt(0); writeInt(0)
                                writeByte(5); writeByte(2); writeShort(config)
                                writeByte(6); writeByte(1); writeByte(2) })
                        }) })
                        write(box("stts") { zeros(4); writeInt(1); writeInt(a.frames.size); writeInt(1024) })
                        write(box("stsc") { zeros(4); writeInt(1); writeInt(1); writeInt(a.frames.size); writeInt(1) })
                        write(box("stsz") { zeros(4); writeInt(0); writeInt(a.frames.size); a.frames.forEach { writeInt(it.size) } })
                        write(box("stco") { zeros(4); writeInt(1); writeInt(offset) })
                    })
                })
            })
        })
    }
    val head = ftyp.size + moov(0).size + 8
    out.write(ftyp); out.write(moov(head))
    DataOutputStream(out).run { writeInt(8 + a.frames.sumOf { it.size }); writeBytes("mdat"); flush() }
    val chunk = ByteArray(8192)
    val view = b.duplicate()
    for (f in a.frames) { view.position(f.at); view.get(chunk, 0, f.size); out.write(chunk, 0, f.size) }
    out.flush()
}

/** The seven bytes that go in front of a raw AAC-LC frame from the encoder, so that the file needs no ending. */
fun adtsHeader(payload: Int, rateIndex: Int = 4, channels: Int = 1): ByteArray {
    val n = payload + 7
    require(n < 8192) { "frame too large: $payload" }
    return byteArrayOf(
        0xff.toByte(), 0xf1.toByte(),
        ((1 shl 6) or (rateIndex shl 2) or (channels shr 2)).toByte(),
        (((channels and 3) shl 6) or (n shr 11)).toByte(),
        (n shr 3).toByte(),
        (((n and 7) shl 5) or 0x1f).toByte(),
        0xfc.toByte(),
    )
}
