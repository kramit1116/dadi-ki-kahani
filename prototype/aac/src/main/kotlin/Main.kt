import java.io.File
import kotlin.random.Random

/** Cuts, holes and rubbish at random places; then one repaired file of each kind is written for ffmpeg to judge. */
fun main(args: Array<String>) {
    val b = File(args[0]).readBytes(); val dir = File(args[1]).apply { mkdirs() }; val r = Random(1)
    val all = scan(b); val starts = all.frames.map { it.at to it.at + it.size }
    println("whole recording: ${all.frames.size} frames, ${"%.1f".format(all.frames.size * 1024.0 / RATES[all.rateIndex])} s")
    File(dir, "whole.m4a").writeBytes(m4a(b, all))
    var worst = 0; val n = 5000
    repeat(n) { val cut = r.nextInt(b.size); val got = scan(b.copyOf(cut)).frames.size; val could = starts.count { it.second <= cut }; worst = maxOf(worst, could - got); check(got <= could) }
    println("cut at $n random bytes: at most $worst whole frame lost, never one made up")
    var lost = 0; var extra = 0
    repeat(300) {
        val c = b.copyOf(); val from = r.nextInt(c.size - 4096); if (it % 2 == 0) c.fill(0, from, from + 4096) else r.nextBytes(c, from, from + 4096)
        val got = scan(c).frames.map { f -> f.at to f.at + f.size }.toSet(); val good = starts.filter { s -> s.second <= from || s.first - 7 >= from + 4096 }
        lost = maxOf(lost, good.count { s -> s !in got }); extra = maxOf(extra, got.count { g -> g !in starts })
        if (it < 2) File(dir, "hole$it.m4a").writeBytes(m4a(c, scan(c)))
    }
    println("a 4 KB block of zeros or rubbish, 300 times: at most $lost good frames lost beside it, $extra false ones let in")
    File(dir, "cut.m4a").writeBytes(b.copyOf(b.size * 2 / 3 + 5).let { m4a(it, scan(it)) })
}
