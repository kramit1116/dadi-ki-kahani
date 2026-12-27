package dadi.core

import java.util.UUID

/** `woman` chooses the Hindi verb form; null means nobody said. Times are milliseconds since 1970. */
data class Person(
    val id: String,
    val name: String,
    val call: String = "",
    val born: Int? = null,
    val gone: Int? = null,
    val woman: Boolean? = null,
    val language: String = "",
    val parents: List<String> = emptyList(),
    val partner: String? = null,
    val photo: String? = null,
    val changed: Long = 0,
)

data class Mark(val ms: Long, val label: String = "")

/**
 * One patch of the quilt. `number` 0 is the asking at the beginning; other stories are numbered from 1 and a number,
 * once given, never changes. `photo` and Person.photo are names of files in the collection's photos.
 */
data class Story(
    val id: String,
    val number: Int,
    val person: String,
    val consent: Boolean = false,
    val questionId: String = "",
    val questionHi: String = "",
    val questionEn: String = "",
    val told: String = "",
    val ms: Long = 0,
    val stitches: String = "",
    val words: String = "",
    val also: List<String> = emptyList(),
    val marks: List<Mark> = emptyList(),
    val photo: String? = null,
    /** Stays on this phone: never put in a copy. */
    val private: Boolean = false,
    /** When it was put in the drawer to be taken out, or 0. */
    val out: Long = 0,
    val was: String = "",
    /** The one the tree plays for this person. */
    val chosen: Boolean = false,
    val changed: Long = 0,
    /**
     * On the asking: the family has answered "they said yes". Recording the question is not an answer.
     * On any other story: it arrived in a copy, and only stories with a yes are put into one.
     */
    val agreed: Boolean = false,
    /** In the drawer because a joined copy had taken it out: whose copy, or "-". */
    val why: String = "",
    /** On the asking: when "they said yes" was answered. It counts only if no "they said no" came after. */
    val answered: Long = 0,
    /** Brought back after a joined copy had taken it out: joining must not put it away again. */
    val stays: Boolean = false,
)

/** Why a story stays on this phone. */
enum class Held { OUT, NOBODY, NO_YES, PRIVATE }

/** `removed` keeps the number of a story that was taken out, and nothing else about it, so that no old copy brings it back. */
data class Quilt(
    val name: String = "",
    val people: List<Person> = emptyList(),
    val stories: List<Story> = emptyList(),
    val removed: Map<String, Int> = emptyMap(),
    /** Two people found to be one: the dropped id and the one that stands for both. */
    val same: Map<String, String> = emptyMap(),
    /** Who has said no, and when. It is stronger than every yes given before it, also one that arrives in an old copy. */
    val no: Map<String, Long> = emptyMap(),
    /** Pairs the family has said are two different people, so that they are not asked again. See [apartKey]. */
    val apart: Set<String> = emptySet(),
) {
    fun person(id: String) = people.firstOrNull { it.id == id }
    fun story(id: String) = stories.firstOrNull { it.id == id }
    /** A yes to this asking that no later no has taken back. */
    fun yes(asking: Story) = asking.agreed && asking.answered > (no[asking.person] ?: -1L)
    /** The asking to which they said yes. Only this opens the questions. */
    fun consentOf(person: String) = stories.firstOrNull { it.person == person && it.consent && it.out == 0L && yes(it) }
    /** An asking that was recorded and has no answer that counts. */
    fun unanswered(person: String) = stories.filter { it.person == person && it.consent && it.out == 0L && !yes(it) }.maxByOrNull { it.told }

    /** "They said yes", answered here and now. It comes after any no written down here, whatever the clock says. */
    fun saidYes(id: String, now: Long): Quilt {
        val s = story(id) ?: return this
        return with(s.copy(agreed = true, answered = maxOf(now, (no[s.person] ?: -1L) + 1), changed = now))
    }

    /** "They said no", here and now: after every yes of theirs that is known here. */
    fun saidNo(person: String, now: Long): Quilt {
        val last = stories.filter { it.person == person && it.consent }.maxOfOrNull { it.answered } ?: 0L
        return copy(no = no + (person to maxOf(now, last + 1, (no[person] ?: 0L) + 1)))
    }
    fun twoPeople(a: String, b: String) = copy(apart = apart + apartKey(a, b))

    fun nextNumber(): Int = maxOf(stories.maxOfOrNull { it.number } ?: 0, removed.values.maxOrNull() ?: 0) + 1

    fun with(story: Story) = copy(stories = stories.filter { it.id != story.id } + story)
    fun with(person: Person) = copy(people = if (people.any { it.id == person.id }) people.map { if (it.id == person.id) person else it } else people + person)

    /** Gone for good: sound and words. */
    fun remove(id: String): Quilt {
        val s = story(id) ?: return this
        return copy(stories = stories - s, removed = removed + (id to s.number))
    }

    /** What goes into a copy. */
    fun forCopies(): Quilt {
        val yes = stories.filter { it.consent && it.out == 0L && yes(it) }.map { it.person }.toSet()
        return copy(stories = stories.filter { held(it, yes) == null })
    }

    /** Null when the story may go into a copy. */
    fun held(s: Story): Held? = held(s, listOfNotNull(consentOf(s.person)?.person).toSet())

    private fun held(s: Story, yes: Set<String>): Held? = when {
        s.out != 0L -> Held.OUT
        s.person == NOBODY -> Held.NOBODY
        !(if (s.consent) yes(s) else s.person in yes || (s.agreed && s.person !in no)) -> Held.NO_YES
        s.private -> Held.PRIVATE
        else -> null
    }

    /** The story that speaks for a person in the tree: the chosen one, else the asking, else the first they told. */
    fun voiceOf(person: String): Story? {
        val own = stories.filter { it.person == person && it.out == 0L }.sortedWith(compareBy({ it.number }, { it.id }))
        return own.firstOrNull { it.chosen } ?: own.firstOrNull { it.consent } ?: own.firstOrNull()
    }

    /** All the files a copy needs, by story id or photo name. */
    fun photos(): List<String> = (people.mapNotNull { it.photo } + stories.mapNotNull { it.photo }).distinct().sorted()
}

fun apartKey(a: String, b: String) = if (a < b) "$a|$b" else "$b|$a"

/** Later than any clock will say. A time beyond it is damage, and would leave no room for a yes after a no. */
const val FAR = 1_000_000_000_000_000L

/** A story told before anyone said who was telling it. It stays on the phone until somebody does. */
const val NOBODY = "nobody"

fun newId(): String = UUID.randomUUID().toString().replace("-", "").substring(0, 16)

/** Ids and file names from a file we did not write are checked before they go anywhere near a path. */
fun safeId(s: String) = s.length in 1..40 && s.all { it in 'a'..'z' || it in '0'..'9' || it == '-' }
fun safePhoto(s: String) = s.endsWith(".jpg") && safeId(s.removeSuffix(".jpg"))

// ---- To and from JSON ----

private fun map(vararg pairs: Pair<String, Any?>) = LinkedHashMap<String, Any?>().apply {
    for ((k, v) in pairs) if (v != null && v != "" && v != false && v != 0L && !(v is kotlin.collections.Collection<*> && v.isEmpty()) && !(v is Map<*, *> && v.isEmpty())) put(k, v)
}

fun Person.json() = map(
    "id" to id, "name" to name, "call" to call, "born" to born, "gone" to gone, "woman" to woman?.let { if (it) "yes" else "no" },
    "language" to language, "parents" to parents, "partner" to partner, "photo" to photo, "changed" to changed,
)

fun Story.json() = map(
    "id" to id, "number" to number, "person" to person, "consent" to consent, "question" to questionId, "hi" to questionHi, "en" to questionEn,
    "told" to told, "ms" to ms, "words" to words, "also" to also, "marks" to marks.map { map("ms" to it.ms, "label" to it.label).apply { putIfAbsent("ms", 0L) } },
    "photo" to photo, "private" to private, "out" to out, "was" to was, "chosen" to chosen, "changed" to changed, "agreed" to agreed, "answered" to answered, "why" to why, "stays" to stays, "stitches" to stitches,
)

fun Quilt.json(): String = Json.write(
    linkedMapOf(
        "format" to "dadi-ki-kahani 1",
        "name" to name,
        "people" to people.sortedBy { it.id }.map { it.json() },
        "stories" to stories.sortedWith(compareBy({ it.number }, { it.id })).map { it.json() },
        "removed" to removed.toSortedMap().toMap(LinkedHashMap()),
        "same" to same.toSortedMap().toMap(LinkedHashMap()),
        "no" to no.toSortedMap().toMap(LinkedHashMap()),
        "apart" to apart.sorted(),
    ),
) + "\n"

private fun Map<*, *>.text(k: String) = this[k] as? String ?: ""
private fun Map<*, *>.long(k: String) = this[k] as? Long ?: 0L
private fun Map<*, *>.int(k: String) = (this[k] as? Long)?.toInt()
private fun Map<*, *>.objects(k: String) = (this[k] as? List<*>).orEmpty().filterIsInstance<Map<*, *>>()
private fun Map<*, *>.texts(k: String) = (this[k] as? List<*>).orEmpty().filterIsInstance<String>()

/** Throws [Json.Bad] for anything that is not a collection of ours; never takes an id or file name that could leave its folder. */
fun readCollection(text: String): Quilt {
    val root = Json.read(text) as? Map<*, *> ?: throw Json.Bad("not a collection")
    val format = root.text("format")
    if (!format.startsWith("dadi-ki-kahani ")) throw Json.Bad("not a collection")
    if (format != "dadi-ki-kahani 1") throw Json.Bad("made by a newer app")
    fun id(s: String) = s.takeIf(::safeId) ?: throw Json.Bad("bad id")
    fun photo(m: Map<*, *>) = m.text("photo").takeIf { it.isNotEmpty() }?.also { if (!safePhoto(it)) throw Json.Bad("bad photo name") }
    val people = root.objects("people").map { p ->
        Person(
            id(p.text("id")), p.text("name"), p.text("call"), p.int("born"), p.int("gone"),
            when (p.text("woman")) { "yes" -> true; "no" -> false; else -> null },
            p.text("language"), p.texts("parents").map(::id), p.text("partner").takeIf { it.isNotEmpty() }?.let(::id), photo(p), p.long("changed"),
        )
    }
    val stories = root.objects("stories").map { s ->
        Story(
            id(s.text("id")), s.int("number") ?: 0, id(s.text("person")), s["consent"] == true, s.text("question"), s.text("hi"), s.text("en"),
            s.text("told"), s.long("ms"), s.text("stitches"), s.text("words"), s.texts("also"),
            s.objects("marks").map { Mark(it.long("ms").coerceAtLeast(0), it.text("label")) }, photo(s),
            s["private"] == true, s.long("out"), s.text("was"), s["chosen"] == true, s.long("changed"), s["agreed"] == true, s.text("why"), s.long("answered"), s["stays"] == true,
        ).also {
            if (it.number < 0 || it.number > 100_000 || (it.number == 0) != it.consent) throw Json.Bad("bad number")
            if (it.answered > FAR) throw Json.Bad("bad time")
        }
    }
    if (people.map { it.id }.toSet().size != people.size || stories.map { it.id }.toSet().size != stories.size) throw Json.Bad("an id twice")
    val removed = (root["removed"] as? Map<*, *>).orEmpty().entries.associate { id(it.key as String) to ((it.value as? Long)?.toInt() ?: 0).coerceIn(0, 100_000) }
    val same = (root["same"] as? Map<*, *>).orEmpty().entries.associate { id(it.key as String) to id(it.value as? String ?: "") }
    val no = (root["no"] as? Map<*, *>).orEmpty().entries.associate { id(it.key as String) to ((it.value as? Long) ?: 0L).coerceAtLeast(0) }
    if (no.values.any { it > FAR }) throw Json.Bad("bad time")
    val apart = root.texts("apart").map { pair -> pair.split('|').also { if (it.size != 2) throw Json.Bad("bad pair") }.let { apartKey(id(it[0]), id(it[1])) } }
    return Quilt(root.text("name"), people, stories, removed, same, no, apart.toSet())
}
