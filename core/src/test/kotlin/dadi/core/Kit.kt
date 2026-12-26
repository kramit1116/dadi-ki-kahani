package dadi.core

import java.io.File
import kotlin.random.Random

val tmpRoot: File = File("build/tmp-tests").apply { deleteRecursively(); mkdirs() }
private var n = 0
@Synchronized fun tmp(name: String = "t"): File = File(tmpRoot, "$name-${n++}").apply { deleteRecursively(); mkdirs() }

val fonts by lazy { PageFonts(File("../app/src/main/assets/fonts/tiro.ttf").readBytes(), File("../app/src/main/assets/fonts/olchiki.ttf").readBytes()) }

/** Frames of noise: the file format does not care what is inside one. */
fun frames(count: Int, seed: Int = 1): List<ByteArray> {
    val r = Random(seed)
    return List(count) { ByteArray(200 + r.nextInt(150)).also { r.nextBytes(it) } }
}

fun Vault.tell(person: String, id: String = newId(), consent: Boolean = false, q: String = "", count: Int = 90, seed: Int = id.hashCode(), told: String = "2027-01-02"): Story {
    val rec = record(Story(id = id, number = 0, person = person, consent = consent, questionHi = q, questionEn = q, told = told))
    frames(count, seed).forEachIndexed { i, f -> rec.frame(f); if (i % 5 == 0) rec.stitch(100 + i % 100) }
    rec.close()
    val story = finish(id)!!
    // The family's answer to the asking.
    if (consent) change { c -> c.with(c.story(id)!!.copy(agreed = true)) }
    return load().story(story.id)!!
}

fun family(vault: Vault, name: String, id: String, stories: Int): Quilt {
    vault.change { c -> c.copy(name = if (c.name.isEmpty()) name else c.name).with(Person(id, name, born = 1941, woman = true, language = "मगही")) }
    vault.tell(id, id = "$id-yes", consent = true)
    repeat(stories) { vault.tell(id, id = "$id-s$it", q = "बारिश में घर की महक कैसी होती थी? $it", told = "2027-01-%02d".format(2 + it % 20)) }
    return vault.load()
}
