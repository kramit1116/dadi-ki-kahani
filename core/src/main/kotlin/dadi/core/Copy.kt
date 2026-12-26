package dadi.core

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Where a copy is written: a folder, a zip, or a folder the system's file picker chose. */
fun interface Sink {
    fun write(path: String, body: (OutputStream) -> Unit)
}

fun folderSink(dir: File) = Sink { path, body -> File(dir, path).also { it.parentFile!!.mkdirs() }.outputStream().use(body) }

/** A zip with no dates in it, so that the same collection gives the same bytes. */
class ZipSink(out: OutputStream) : Sink, AutoCloseable {
    private val zip = ZipOutputStream(out)
    override fun write(path: String, body: (OutputStream) -> Unit) {
        zip.putNextEntry(ZipEntry(path).apply { time = 946_684_800_000L })
        body(object : java.io.FilterOutputStream(zip) {
            override fun write(b: ByteArray, off: Int, len: Int) = zip.write(b, off, len)
            override fun close() = flush()
        })
        zip.closeEntry()
    }
    override fun close() = zip.close()
}

private fun hex(d: ByteArray) = d.joinToString("") { "%02x".format(it) }

private class Hashing(private val to: OutputStream) : OutputStream() {
    val digest: MessageDigest = MessageDigest.getInstance("SHA-256")
    override fun write(b: Int) { to.write(b); digest.update(b.toByte()) }
    override fun write(b: ByteArray, off: Int, len: Int) { to.write(b, off, len); digest.update(b, off, len) }
    override fun flush() = to.flush()
}

fun sha256(input: InputStream): String {
    val d = MessageDigest.getInstance("SHA-256")
    val b = ByteArray(65536)
    while (true) { val n = input.read(b); if (n < 0) break; d.update(b, 0, n) }
    return hex(d.digest())
}

private fun slug(c: Quilt, id: String): String {
    val name = latin(c.person(id)?.name.orEmpty()).lowercase()
    val s = name.map { if (it in 'a'..'z' || it in '0'..'9') it else ' ' }.joinToString("").trim().split(Regex(" +")).firstOrNull().orEmpty()
    return s.take(16).ifEmpty { "voice" }
}

/** The asking is 000 and there is one for each person, so it carries a bit of its id as well. */
fun audioName(c: Quilt, s: Story): String =
    if (s.consent) "audio/000-${slug(c, s.person)}-${s.id.take(8)}.m4a" else "audio/%03d-%s.m4a".format(java.util.Locale.ROOT, s.number, slug(c, s.person))

class Written(val stories: Int, val sums: Map<String, String>, val missing: List<Story>, val ids: List<String>)

/**
 * Writes one folder that needs no app: a page, ordinary sound files and pictures, the same for a computer, and the
 * sums to see whether it is whole. `extra` is for files only the phone can make (the book).
 */
fun export(vault: Vault, all: Quilt, fonts: PageFonts, out: Sink, extra: Map<String, (OutputStream) -> Unit> = emptyMap()): Written {
    val kept = all.forCopies()
    val missing = kept.stories.filter { !vault.audio(it).isFile }
    // A story whose sound is gone is not promised to anybody.
    val c = kept.copy(stories = (kept.stories - missing.toSet()).map { it.copy(agreed = true) })
    val sums = sortedMapOf<String, String>()
    fun put(path: String, body: (OutputStream) -> Unit) = out.write(path) { raw ->
        val h = Hashing(raw)
        body(h)
        h.flush()
        sums[path] = hex(h.digest.digest())
    }
    fun copy(path: String, from: File) = put(path) { to -> from.inputStream().use { it.copyTo(to) } }
    for (s in c.stories.sortedWith(compareBy({ it.number }, { it.id }))) copy(audioName(c, s), vault.audio(s))
    for (p in c.photos()) if (vault.photo(p).isFile) copy("photos/$p", vault.photo(p))
    put("stories.json") { it.write(c.json().toByteArray()) }
    put("index.html") { it.write(page(c, fonts).toByteArray()) }
    put("README.txt") { it.write(readme(c).toByteArray()) }
    for ((path, body) in extra) put(path, body)
    out.write("SHA256SUMS.txt") { to -> to.write(sums.entries.joinToString("") { "${it.value}  ${it.key}\n" }.toByteArray()) }
    return Written(c.stories.size, sums, missing, c.stories.map { it.id })
}

/** Reads every file of a written copy back. The paths that are missing or different are returned. */
fun readBack(sums: Map<String, String>, open: (String) -> InputStream?): List<String> =
    sums.filter { (path, sum) -> runCatching { open(path)?.use(::sha256) }.getOrNull() != sum }.keys.toList()

/** The same for a zip, read straight through, so that checking it needs no room on the phone. */
fun readBackZip(sums: Map<String, String>, input: InputStream): List<String> {
    val found = HashMap<String, String>()
    ZipInputStream(input).use { zip ->
        while (true) {
            val e = zip.nextEntry ?: break
            if (e.name in sums) found[e.name] = sha256(zip)
        }
    }
    return sums.filter { (path, sum) -> found[path] != sum }.keys.toList()
}

class BadCopy(message: String) : Exception(message)

private val ALLOWED = Regex("stories\\.json|index\\.html|README\\.txt|SHA256SUMS\\.txt|book\\.pdf|audio/[a-z0-9-]{1,60}\\.m4a|photos/[a-z0-9-]{1,40}\\.jpg")

/**
 * Unpacks a zip somebody sent. Only the names a copy of ours can have are written, so nothing can land outside `into`,
 * and a zip that unpacks to more than `limit` bytes is refused. One folder around everything is all right.
 */
fun unzip(input: InputStream, into: File, limit: Long) {
    var total = 0L
    var entries = 0
    var prefix: String? = null
    try {
        ZipInputStream(input).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (++entries > 20_000) throw BadCopy("too many files")
                if (e.isDirectory) continue
                var name = e.name
                if (!ALLOWED.matches(name)) name = name.substringAfter('/', "")
                if (!ALLOWED.matches(name)) continue
                val top = e.name.removeSuffix(name)
                if (prefix == null) prefix = top else if (prefix != top) continue
                val to = File(into, name)
                to.parentFile!!.mkdirs()
                to.outputStream().use { out ->
                    val b = ByteArray(65536)
                    while (true) {
                        val n = zip.read(b)
                        if (n < 0) break
                        total += n
                        if (total > limit) throw BadCopy("too large")
                        out.write(b, 0, n)
                    }
                }
            }
        }
    } catch (e: java.io.IOException) {
        throw BadCopy("damaged: ${e.message}")
    } catch (e: IllegalArgumentException) {
        throw BadCopy("damaged: ${e.message}")
    }
}

/** What is in a folder that is to be joined in, with the files that are not as their sums say already left out. */
class Opened(val collection: Quilt, val dir: File, val damaged: List<Story>) {
    fun audio(s: Story) = File(dir, audioName(collection, s))
    fun photo(name: String) = File(dir, "photos/$name")
}

fun open(dir: File): Opened {
    val json = File(dir, "stories.json")
    if (!json.isFile) throw BadCopy("no stories here")
    if (json.length() > 30_000_000) throw BadCopy("too large")
    val sums = File(dir, "SHA256SUMS.txt").takeIf { it.isFile && it.length() < 10_000_000 }?.readLines().orEmpty()
        .mapNotNull { line -> line.split("  ", limit = 2).takeIf { it.size == 2 }?.let { it[1].removePrefix("./") to it[0].lowercase() } }.toMap()
    fun whole(path: String): Boolean {
        val f = File(dir, path)
        if (!f.isFile) return false
        val sum = sums[path] ?: return true
        return f.inputStream().use(::sha256) == sum
    }
    if (!whole("stories.json")) throw BadCopy("the list of stories is damaged")
    val c = try { readCollection(json.readText()) } catch (e: Json.Bad) { throw BadCopy(e.message ?: "cannot be read") }
    val damaged = c.stories.filter { !whole(audioName(c, it)) }
    val photos = c.photos().filter { whole("photos/$it") }.toSet()
    val good = c.copy(
        stories = (c.stories - damaged.toSet()).map { s -> s.copy(photo = s.photo?.takeIf { it in photos }, private = false, out = 0, why = "", agreed = true) },
        people = c.people.map { p -> p.copy(photo = p.photo?.takeIf { it in photos }) },
    )
    return Opened(good, dir, damaged)
}

/** Files first, then the words about them: cut off half way, nothing is promised that is not there. */
fun join(vault: Vault, theirs: Opened, now: Long = System.currentTimeMillis()): Join.Report = synchronized(vault) {
    val report = Join.into(vault.load(), theirs.collection, now = now)
    fun take(from: File, to: File) {
        if (to.isFile && to.length() > 0) return
        val part = File(to.path + ".part")
        writeSynced(part) { out -> from.inputStream().use { it.copyTo(out) } }
        check(part.renameTo(to)) { "cannot keep ${to.name}" }
    }
    for (s in theirs.collection.stories) if (report.collection.story(s.id) != null) take(theirs.audio(s), vault.audio(s))
    for (p in theirs.collection.photos()) if (p in report.collection.photos()) take(theirs.photo(p), vault.photo(p))
    vault.save(report.collection)
    report
}
