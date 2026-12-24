package dadi.core

/**
 * Just enough JSON for our own files, so that the core needs no library and no Android. Objects are
 * [LinkedHashMap], so the same collection is always written as the same bytes.
 */
object Json {
    fun write(value: Any?): String = buildString { put(value, 0) }

    private fun StringBuilder.put(v: Any?, depth: Int) {
        when (v) {
            null -> append("null")
            is Boolean, is Int, is Long -> append(v.toString())
            is String -> text(v)
            is Map<*, *> -> block('{', '}', v.entries.toList(), depth) { e -> text(e.key as String); append(": "); put(e.value, depth + 1) }
            is kotlin.collections.Collection<*> -> block('[', ']', v.toList(), depth) { put(it, depth + 1) }
            else -> error("cannot write ${v::class}")
        }
    }

    private fun <T> StringBuilder.block(open: Char, close: Char, items: List<T>, depth: Int, each: StringBuilder.(T) -> Unit) {
        append(open)
        items.forEachIndexed { i, item ->
            if (i > 0) append(',')
            append('\n'); repeat(depth + 1) { append(' ') }
            each(item)
        }
        if (items.isNotEmpty()) { append('\n'); repeat(depth) { append(' ') } }
        append(close)
    }

    private fun StringBuilder.text(s: String) {
        append('"')
        for (c in s) when (c) {
            '"' -> append("\\\""); '\\' -> append("\\\\"); '\n' -> append("\\n"); '\r' -> append("\\r"); '\t' -> append("\\t")
            else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
        }
        append('"')
    }

    class Bad(message: String) : Exception(message)

    fun read(text: String): Any? {
        val r = Reader(text)
        val v = r.value(0)
        r.space()
        if (r.i != text.length) throw Bad("text after the end")
        return v
    }

    private class Reader(val s: String) {
        var i = 0
        fun space() { while (i < s.length && s[i] in " \t\r\n\uFEFF") i++ }
        fun next(): Char { space(); if (i >= s.length) throw Bad("cut short"); return s[i] }
        fun expect(c: Char) { if (next() != c) throw Bad("expected $c at $i"); i++ }
        fun value(depth: Int): Any? {
            if (depth > 40) throw Bad("too deep")
            return when (next()) {
                '{' -> {
                    i++
                    val map = LinkedHashMap<String, Any?>()
                    if (next() == '}') i++ else while (true) {
                        if (next() != '"') throw Bad("expected a name at $i")
                        val key = string(); expect(':'); map[key] = value(depth + 1)
                        if (next() == ',') { i++; continue }
                        expect('}'); break
                    }
                    map
                }
                '[' -> {
                    i++
                    val list = ArrayList<Any?>()
                    if (next() == ']') i++ else while (true) {
                        list.add(value(depth + 1))
                        if (next() == ',') { i++; continue }
                        expect(']'); break
                    }
                    list
                }
                '"' -> string()
                't' -> word("true", true)
                'f' -> word("false", false)
                'n' -> word("null", null)
                else -> number()
            }
        }
        private fun word(w: String, v: Any?): Any? { if (!s.startsWith(w, i)) throw Bad("unknown word at $i"); i += w.length; return v }
        private fun number(): Long {
            val from = i
            if (i < s.length && s[i] == '-') i++
            while (i < s.length && s[i] in '0'..'9') i++
            return s.substring(from, i).toLongOrNull() ?: throw Bad("not a number at $from")
        }
        fun string(): String {
            i++
            val out = StringBuilder()
            while (true) {
                if (i >= s.length) throw Bad("cut short")
                val c = s[i++]
                if (c == '"') return out.toString()
                if (c != '\\') { out.append(c); continue }
                if (i >= s.length) throw Bad("cut short")
                when (val e = s[i++]) {
                    'n' -> out.append('\n'); 'r' -> out.append('\r'); 't' -> out.append('\t'); 'b' -> out.append('\b'); 'f' -> out.append('\u000c')
                    'u' -> {
                        if (i + 4 > s.length) throw Bad("cut short")
                        out.append((s.substring(i, i + 4).toIntOrNull(16) ?: throw Bad("bad escape")).toChar()); i += 4
                    }
                    else -> out.append(e)
                }
            }
        }
    }
}
