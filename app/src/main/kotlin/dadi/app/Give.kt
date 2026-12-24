package dadi.app

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import dadi.core.BadCopy
import dadi.core.Opened
import dadi.core.Sink
import dadi.core.ZipSink
import dadi.core.export
import dadi.core.open
import dadi.core.readBack
import dadi.core.unzip
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/** Making copies and taking them in. A copy counts only after every file of it has been read back and compared. */
object Give {
    /** Set false only where Android cannot make a PDF (the session's tests). */
    var book = true

    private fun extra(c: Context): Map<String, (OutputStream) -> Unit> {
        if (!book) return emptyMap()
        val vault = Store.vault(c)
        val quilt = vault.load().forCopies()
        return mapOf("book.pdf" to { out -> Book(c, vault, quilt).pdf(out) })
    }

    private fun write(c: Context, sink: Sink) = export(Store.vault(c), Store.vault(c).load(), Store.fonts(c), sink, extra(c))

    /** The number of stories, or null when what was written is not what was meant. */
    fun zip(c: Context, uri: Uri): Int? {
        val kept = Store.vault(c).load().forCopies().stories.map { it.id }
        val written = c.contentResolver.openOutputStream(uri, "wt")!!.use { out -> ZipSink(out).use { write(c, it) } }
        val check = File(c.cacheDir, "check").apply { deleteRecursively(); mkdirs() }
        try {
            c.contentResolver.openInputStream(uri)!!.use { unzip(it, check, LIMIT) }
            if (readBack(written.sums) { File(check, it).takeIf(File::isFile)?.inputStream() }.isNotEmpty()) return null
        } finally {
            check.deleteRecursively()
        }
        Store.gave(c, kept)
        return written.stories
    }

    /** Into a new folder inside the one the family chose. */
    fun folder(c: Context, tree: Uri, name: String): Int? {
        val kept = Store.vault(c).load().forCopies().stories.map { it.id }
        val resolver = c.contentResolver
        val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        fun create(parent: Uri, display: String, mime: String) = DocumentsContract.createDocument(resolver, parent, mime, display) ?: error("cannot make $display")
        val top = create(root, name, Document.MIME_TYPE_DIR)
        val dirs = HashMap<String, Uri>()
        val made = HashMap<String, Uri>()
        val written = write(c) { path, body ->
            val parent = if ('/' in path) dirs.getOrPut(path.substringBefore('/')) { create(top, path.substringBefore('/'), Document.MIME_TYPE_DIR) } else top
            val file = path.substringAfter('/')
            // A plain type, so that the provider keeps the name as it is.
            val uri = create(parent, file, "application/octet-stream")
            resolver.openOutputStream(uri, "wt")!!.use(body)
            made[path] = uri
        }
        if (readBack(written.sums) { made[it]?.let(resolver::openInputStream) }.isNotEmpty()) return null
        Store.gave(c, kept)
        return written.stories
    }

    private const val LIMIT = 8L * 1024 * 1024 * 1024

    private fun staging(c: Context) = File(c.cacheDir, "incoming").apply { deleteRecursively(); mkdirs() }

    fun fromZip(c: Context, input: InputStream): Opened {
        val dir = staging(c)
        input.use { unzip(it, dir, minOf(LIMIT, maxOf(0, Store.room(c) / 2))) }
        return open(dir)
    }

    /** Copies only the files a copy of ours has, by name, out of the chosen folder. */
    fun fromFolder(c: Context, tree: Uri): Opened {
        val dir = staging(c)
        val resolver = c.contentResolver
        fun children(id: String): List<Triple<String, String, Boolean>> {
            val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id)
            val out = ArrayList<Triple<String, String, Boolean>>()
            resolver.query(uri, arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE), null, null, null)?.use {
                while (it.moveToNext()) out.add(Triple(it.getString(0), it.getString(1).orEmpty(), it.getString(2) == Document.MIME_TYPE_DIR))
            }
            return out
        }
        fun take(id: String, path: String) {
            val to = File(dir, path).apply { parentFile!!.mkdirs() }
            resolver.openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, id))!!.use { from -> to.outputStream().use { from.copyTo(it) } }
        }
        var id = DocumentsContract.getTreeDocumentId(tree)
        var here = children(id)
        // The folder around the copy may have been chosen.
        if (here.none { it.second == "stories.json" }) {
            val inside = here.filter { it.third }.map { it.first to children(it.first) }.filter { (_, l) -> l.any { it.second == "stories.json" } }
            if (inside.size != 1) throw BadCopy("no stories here")
            id = inside[0].first; here = inside[0].second
        }
        val plain = Regex("[a-z0-9-]{1,60}\\.(m4a|jpg)")
        for ((child, name, isDir) in here) {
            if (!isDir && (name == "stories.json" || name == "SHA256SUMS.txt")) take(child, name)
            if (isDir && (name == "audio" || name == "photos")) for ((f, n, d) in children(child)) if (!d && plain.matches(n)) take(f, "$name/$n")
        }
        return open(dir)
    }
}
