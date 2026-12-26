package dadi.core

import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.channels.FileChannel

/**
 * Everything on the phone, in one folder of plain files. The collection is replaced whole, with the copy before it
 * kept; a recording is only ever added to, and is deleted only after the finished file has been read back.
 */
class Vault(val dir: File) {
    val audio = File(dir, "audio")
    val photos = File(dir, "photos")
    private val rec = File(dir, "rec")
    private val file = File(dir, "collection.json")
    private val backup = File(dir, "collection.bak")

    init { listOf(dir, audio, photos, rec).forEach { it.mkdirs() } }

    fun audio(story: Story) = File(audio, "${story.id}.m4a")
    fun photo(name: String) = File(photos, name)

    /** Never answers with an empty collection when there is one that it cannot read: that would be written over it. */
    @Synchronized
    fun load(): Quilt {
        for (f in listOf(file, backup)) {
            if (!f.exists()) continue
            runCatching { return readCollection(f.readText()) }
        }
        check(!file.exists() && !backup.exists()) { "the collection cannot be read" }
        return Quilt()
    }

    @Synchronized
    fun save(c: Quilt) {
        val tmp = File(dir, "collection.tmp")
        writeSynced(tmp) { it.write(c.json().toByteArray()) }
        if (file.exists() && runCatching { readCollection(file.readText()) }.isSuccess) check(file.renameTo(backup)) { "cannot keep the old copy" }
        check(tmp.renameTo(file)) { "cannot save" }
    }

    /**
     * If neither the list nor its copy can be read, they are set aside and a new list is made from the sound files,
     * so that every voice can still be heard and copied. True when that had to be done.
     */
    @Synchronized
    fun repair(): Boolean {
        if (runCatching { load() }.isSuccess) return false
        for (f in listOf(file, backup)) if (f.exists()) check(f.renameTo(File(dir, "${f.name}.broken-${System.nanoTime()}"))) { "cannot set aside" }
        val found = audio.listFiles().orEmpty().filter { it.name.endsWith(".m4a") && safeId(it.name.removeSuffix(".m4a")) }.sortedBy { it.lastModified() }
        save(Quilt(stories = found.mapIndexed { i, f -> Story(f.name.removeSuffix(".m4a"), i + 1, NOBODY) }))
        return true
    }

    @Synchronized
    fun change(how: (Quilt) -> Quilt): Quilt = how(load()).also { save(it) }

    /** Starts a recording. `story` says who and what; its number, length and stitches are filled in at the end. */
    fun record(story: Story): Recording {
        require(safeId(story.id))
        writeSynced(File(rec, "${story.id}.meta")) { it.write(Quilt(stories = listOf(story.copy(number = if (story.consent) 0 else 1))).json().toByteArray()) }
        return Recording(File(rec, "${story.id}.aac"), File(rec, "${story.id}.stitch"), story.id)
    }

    fun unfinished(): List<String> = rec.listFiles().orEmpty().filter { it.name.endsWith(".meta") }.map { it.name.removeSuffix(".meta") }.sorted()

    /** Marks made while recording; they are written beside the sound at once. */
    fun mark(id: String, ms: Long) = File(rec, "$id.marks").appendText("$ms\n")

    /**
     * Turns what was written while recording into a story, after an ordinary end and after a dead battery alike.
     * Returns null if not one frame of sound was saved. Safe to run again if it is cut off itself; throws, and keeps
     * everything, when it cannot be done now. It can take long, so it holds up nobody who only reads the list.
     */
    fun finish(id: String): Story? = synchronized(finishing) { finishNow(id) }

    private val finishing = Any()

    private fun finishNow(id: String): Story? {
        val aac = File(rec, "$id.aac")
        val meta = File(rec, "$id.meta")
        val had = load().story(id)
        if (had != null) { discard(id); return had }
        val wanted = runCatching { readCollection(meta.readText()).stories.single() }.getOrNull()
            // The words about it were lost; the voice was not.
            ?: Story(id = id, number = 1, person = NOBODY)
        if (!aac.exists() || aac.length() == 0L) { discard(id); return null }
        val part = File(audio, "$id.part")
        val frames = try { RandomAccessFile(aac, "r").use { raf ->
            val bytes = raf.channel.map(FileChannel.MapMode.READ_ONLY, 0, raf.length())
            val adts = scan(bytes)
            if (adts.frames.isNotEmpty()) {
                writeSynced(part) { m4a(bytes, adts, it.buffered()) }
                check(sameSound(part, bytes, adts)) { "the finished file does not read back" }
            }
            adts.frames.size
        } } catch (e: Exception) {
            // Half a file only takes the room that is needed to try again.
            part.delete()
            throw e
        }
        if (frames == 0) { discard(id); return null }
        check(part.renameTo(File(audio, "$id.m4a"))) { "cannot keep the recording" }
        val stitches = File(rec, "$id.stitch").takeIf { it.exists() }?.readBytes() ?: ByteArray(0)
        val marks = File(rec, "$id.marks").takeIf { it.exists() }?.readLines().orEmpty().mapNotNull { it.toLongOrNull() }.map { Mark(it) }
        var story: Story? = null
        change { c ->
            val s = wanted.copy(
                number = if (wanted.consent) 0 else c.nextNumber(),
                ms = frames * 1024L * 1000 / 44100, stitches = Stitches.encode(stitches), marks = marks,
            )
            story = s
            c.with(s)
        }
        discard(id)
        return story
    }

    /** How much sound is waiting to be finished; finishing needs about as much room again. */
    fun unfinishedBytes(id: String) = File(rec, "$id.aac").length()

    /** Sound left behind when the app died between writing a removal down and deleting the file. */
    @Synchronized
    fun tidy() {
        val c = load()
        for (id in c.removed.keys) if (c.story(id) == null) File(audio, "$id.m4a").delete()
    }

    private fun sameSound(m4a: File, aac: java.nio.ByteBuffer, adts: Adts): Boolean {
        val total = adts.frames.sumOf { it.size.toLong() }
        if (m4a.length() < total) return false
        RandomAccessFile(m4a, "r").use { raf ->
            var at = raf.length() - total
            val view = aac.duplicate()
            val a = ByteArray(8192); val b = ByteArray(8192)
            for (f in adts.frames) {
                raf.seek(at); raf.readFully(a, 0, f.size)
                view.position(f.at); view.get(b, 0, f.size)
                for (i in 0 until f.size) if (a[i] != b[i]) return false
                at += f.size
            }
        }
        return true
    }

    /** She said no, or nothing was recorded. */
    @Synchronized
    fun discard(id: String) {
        listOf("aac", "stitch", "marks", "meta").forEach { File(rec, "$id.$it").delete() }
        File(audio, "$id.part").delete()
    }

    /** Sound and words are gone; only the number stays. */
    @Synchronized
    fun remove(id: String) {
        val before = load()
        val story = before.story(id) ?: return
        val after = before.remove(id)
        save(after)
        // The copy kept from before still holds the words: write over it too.
        save(after)
        audio(story).delete()
        story.photo?.takeIf { it !in after.photos() }?.let { photo(it).delete() }
    }

    /** Empties the drawer of what has waited long enough. */
    fun sweep(now: Long) {
        for (s in load().stories) if (s.out != 0L && now - s.out >= DRAWER) remove(s.id)
    }

    companion object { const val DRAWER = 7 * 24 * 3600 * 1000L }
}

/** A recording being made. Each frame is a whole thing on its own, so the file is good wherever it stops. */
class Recording(aac: File, stitches: File, val id: String) {
    private val sound = FileOutputStream(aac, true)
    private val levels = FileOutputStream(stitches, true)
    private val syncing = java.util.concurrent.atomic.AtomicBoolean()
    private var sinceSync = 0
    var frames = 0L
        private set
    val ms get() = frames * 1024 * 1000 / 44100

    /** One frame as the encoder gives it, without a header. */
    @Synchronized
    fun frame(data: ByteArray, length: Int = data.size) {
        val all = adtsHeader(length).copyOf(length + 7)
        System.arraycopy(data, 0, all, 7, length)
        sound.write(all)
        frames++
        // About once a second: a dead battery costs no more than that.
        if (++sinceSync >= 43) syncAside()
    }

    @Synchronized
    fun stitch(level: Int) = levels.write(level)

    /** Forcing to disk can take a while on an old phone, and the microphone must not be kept waiting for it. */
    private fun syncAside() {
        sinceSync = 0
        if (!syncing.compareAndSet(false, true)) return
        kotlin.concurrent.thread(name = "dadi-sync") {
            runCatching { sound.fd.sync(); levels.fd.sync() }
            syncing.set(false)
        }
    }

    @Synchronized
    fun sync() {
        sinceSync = 0
        sound.fd.sync()
        levels.fd.sync()
    }

    @Synchronized
    fun close() {
        runCatching { sync() }
        sound.close()
        levels.close()
    }
}

fun writeSynced(file: File, write: (java.io.OutputStream) -> Unit) {
    FileOutputStream(file).use { out ->
        write(out)
        out.flush()
        out.fd.sync()
    }
}
