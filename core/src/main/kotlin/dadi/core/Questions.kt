package dadi.core

/** One question. `number` is its place in the theme; the id stays the same when the words are mended. */
data class Question(val id: String, val theme: String, private val hiRaw: String, val en: String, private val nextRaw: String, val nextEn: String) {
    /** "{चढ़ते थे|चढ़ती थीं}" becomes the form for this person; when nobody said, the first. */
    fun hi(woman: Boolean?) = gendered(hiRaw, woman)
    fun nextHi(woman: Boolean?) = gendered(nextRaw, woman)
}

class Theme(val id: String, val hi: String, val en: String, val hard: Boolean, val after: Int, val questions: List<Question>)

// Android's regular expressions, unlike Java's on a computer, refuse a closing brace that is not escaped.
private val FORMS = Regex("\\{([^|}]*)\\|([^}]*)\\}")
fun gendered(s: String, woman: Boolean?) = FORMS.replace(s) { it.groupValues[if (woman == true) 2 else 1] }

/** What to say into a long silence. Read by the grandchild, never aloud by the phone. */
val SILENCE = listOf(
    "और फिर?" to "And then?",
    "और कौन था वहाँ?" to "Who else was there?",
    "उसकी महक कैसी थी?" to "What did it smell of?",
    "तब आपको कैसा लगा?" to "How did that feel?",
    "उसके बाद क्या हुआ?" to "What happened after that?",
)

class Questions(val themes: List<Theme>) {
    private val byId = themes.flatMap { it.questions }.associateBy { it.id }
    val all get() = byId.values.toList()
    operator fun get(id: String) = byId[id]

    /**
     * The next one to offer. `asked` is what this person has had, in order; `told` how many stories they have told.
     * It stays near the last one for three questions and then moves on; the first of a theme are the easy ones;
     * hard days and words for those to come wait until the two of you are used to each other.
     */
    fun next(asked: List<String>, told: Int, language: String = "", skipped: Set<String> = emptySet()): Question? {
        val done = asked.toHashSet()
        val open = themes.filter { told >= it.after }
        fun freshIn(t: Theme) = t.questions.firstOrNull { it.id !in done && it.id !in skipped }
        val lastTheme = byId[asked.lastOrNull()]?.theme
        val run = asked.asReversed().takeWhile { byId[it]?.theme == lastTheme }.size
        if (lastTheme != null && run < 3) open.firstOrNull { it.id == lastTheme }?.let { t -> freshIn(t)?.let { return it } }
        // The theme least visited; our own words come early for a tongue that is seldom written down.
        val spoken = listOf("मगही", "मैथिली", "भोजपुरी", "संथाली", "Magahi", "Maithili", "Bhojpuri", "Santali").any { language.contains(it, ignoreCase = true) }
        fun weight(t: Theme) = done.count { byId[it]?.theme == t.id } * 2 - if (spoken && t.id == "words") 1 else 0
        val t = open.filter { it.id != lastTheme && freshIn(it) != null }.minByOrNull(::weight)
        t?.let { return freshIn(it) }
        return open.firstNotNullOfOrNull(::freshIn) ?: themes.flatMap { it.questions }.firstOrNull { it.id !in done }
    }

    companion object {
        fun load(): Questions = parse(Questions::class.java.getResourceAsStream("/questions.json")!!.readBytes().decodeToString())

        fun parse(text: String): Questions = Questions(
            (Json.read(text) as List<*>).map { it as Map<*, *> }.map { t ->
                val id = t["id"] as String
                Theme(
                    id, t["hi"] as String, t["en"] as String, t["hard"] == true, (t["after"] as? Long)?.toInt() ?: 0,
                    (t["q"] as List<*>).mapIndexed { i, q -> (q as List<*>).map { it as String }.let { Question("$id-${i + 1}", id, it[0], it[1], it[2], it[3]) } },
                )
            },
        )
    }
}
