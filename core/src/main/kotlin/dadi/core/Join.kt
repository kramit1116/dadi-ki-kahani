package dadi.core

/**
 * Putting one family's collection into another. What is in the result does not depend on the order things were joined
 * in; only the numbers do, because the ones already on this phone never change.
 */
object Join {
    /** `takenOut` are stories of this phone that their copy had taken out: they wait in the drawer here. */
    data class Report(
        val collection: Quilt, val stories: Int, val fresh: Int, val people: Int, val takenOut: List<Story> = emptyList(),
        /** Had a yes here; a no written in their copy is later than it. */
        val saidNo: List<Person> = emptyList(),
    )

    fun into(mine: Quilt, theirs: Quilt, from: String = theirs.name, now: Long = System.currentTimeMillis()): Report {
        val same = LinkedHashMap<String, String>()
        for ((k, v) in (mine.same.entries + theirs.same.entries)) same[k] = same[k]?.let { minOf(it, v) } ?: v
        fun stands(id: String): String {
            val seen = ArrayList<String>()
            var at = id
            while (at in same && at !in seen) { seen.add(at); at = same.getValue(at) }
            return if (at in seen) seen.subList(seen.indexOf(at), seen.size).min() else at
        }

        val removed = LinkedHashMap<String, Int>()
        removed.putAll(mine.removed)
        // A number that is only theirs means nothing here, but the story must stay out. A story that is on
        // this phone is never destroyed by somebody else's copy: it goes into the drawer, where it can be seen.
        for (id in theirs.removed.keys) if (mine.story(id) == null) removed.putIfAbsent(id, 0)

        // A no is never lost by joining; of two, the later stands.
        val no = LinkedHashMap<String, Long>()
        for ((id, at) in mine.no.entries + theirs.no.entries) no[stands(id)] = maxOf(at, no[stands(id)] ?: 0L)

        val people = LinkedHashMap<String, Person>()
        for (p in mine.people + theirs.people) {
            val id = stands(p.id)
            val q = p.copy(id = id, parents = p.parents.map(::stands).filter { it != id }.distinct().sorted(), partner = p.partner?.let(::stands)?.takeIf { it != id })
            val had = people[id]
            // When two ids were found to be one, the record that was under the standing id wins a tie.
            people[id] = if (had == null) q else person(had, q)
        }

        val stories = LinkedHashMap<String, Story>()
        val takenOut = ArrayList<Story>()
        for (s in mine.stories) {
            var kept = s.copy(person = stands(s.person))
            if (s.id in theirs.removed && s.out == 0L && !s.stays) {
                kept = kept.copy(out = now, why = from.ifBlank { "-" })
                takenOut.add(kept)
            }
            stories[s.id] = kept
        }
        val taken = HashSet<Int>().apply { addAll(stories.values.map { it.number }); addAll(removed.values) }
        var fresh = 0
        for (s in theirs.stories.sortedWith(compareBy({ it.told }, { it.number }, { it.id }))) {
            if (s.id in removed) continue
            val t = s.copy(person = stands(s.person), stays = false)
            val had = stories[s.id]
            if (had != null) {
                stories[s.id] = story(had, t)
                continue
            }
            fresh++
            var number = t.number
            var was = t.was
            if (!t.consent && number in taken) {
                number = (taken.maxOrNull() ?: 0) + 1
                if (was.isEmpty()) was = if (from.isBlank()) "${t.number}" else "${t.number} · $from"
            }
            taken.add(number)
            stories[s.id] = t.copy(number = number, was = was)
        }
        // "These are two" is remembered too; a pair that has since been made one needs no memory.
        val apart = (mine.apart + theirs.apart).map { it.split('|') }.map { (a, b) -> stands(a) to stands(b) }
            .filter { (a, b) -> a != b }.map { (a, b) -> apartKey(a, b) }.toSet()
        val joined = Quilt(mine.name.ifEmpty { theirs.name }, people.values.toList(), stories.values.toList(), removed, same, no, apart)
        val silenced = joined.people.filter { p -> joined.consentOf(p.id) == null && mine.people.any { stands(it.id) == p.id && mine.consentOf(it.id) != null } && p.id in no }
        return Report(joined, theirs.stories.count { it.id !in removed }, fresh, people.size - mine.people.size, takenOut, silenced)
    }

    private fun person(a: Person, b: Person): Person {
        val (win, lose) = if (compareValuesBy(a, b, { it.changed }, { Json.write(it.json()) }) >= 0) a to b else b to a
        return win.copy(
            born = win.born ?: lose.born, gone = win.gone ?: lose.gone, woman = win.woman ?: lose.woman,
            call = win.call.ifEmpty { lose.call }, language = win.language.ifEmpty { lose.language },
            partner = win.partner ?: lose.partner, photo = win.photo ?: lose.photo,
            parents = (win.parents + lose.parents).distinct().sorted(),
        )
    }

    /** For words changed on both sides the later one stands and the other is kept beside it. */
    private fun story(a: Story, b: Story): Story {
        fun key(s: Story) = Json.write(s.copy(number = 0, was = "", also = emptyList(), marks = emptyList(), private = false, out = 0, agreed = false, answered = 0, why = "", stays = false).json())
        val (win, lose) = if (compareValuesBy(a, b, { it.changed }, ::key) >= 0) a to b else b to a
        val words = win.words
        return win.copy(
            number = a.number, was = a.was,
            also = (a.also + b.also + lose.words + a.words + b.words).filter { it.isNotEmpty() && it != words }.distinct().sorted(),
            marks = (a.marks + b.marks).distinct().sortedWith(compareBy({ it.ms }, { it.label })),
            photo = win.photo ?: lose.photo,
            // Keeping it to oneself, and wanting it gone, are this phone's wishes.
            private = a.private, out = a.out, why = a.why, stays = a.stays,
            // A yes to the asking holds wherever it was given; for the rest this phone decides.
            agreed = a.agreed || (a.consent && b.agreed),
            answered = if (a.consent) maxOf(a.answered, if (b.agreed) b.answered else 0L) else a.answered,
        )
    }

    /** "These two are one person." Everything of `drop` becomes `keep`'s, also in copies joined later. */
    fun onePerson(c: Quilt, keep: String, drop: String): Quilt {
        val a = c.person(keep) ?: return c
        val b = c.person(drop) ?: return c
        if (keep == drop) return c
        val merged = person(a.copy(changed = maxOf(a.changed, b.changed) + 1), b.copy(id = keep)).copy(name = a.name)
        val same = c.same.mapValues { if (it.value == drop) keep else it.value } - keep + (drop to keep)
        fun swap(id: String) = if (id == drop) keep else id
        return c.copy(
            people = c.people.filter { it.id != drop }.map { p ->
                if (p.id == keep) merged.copy(parents = merged.parents.map(::swap).filter { it != keep }.distinct().sorted(), partner = merged.partner?.takeIf { it != drop && it != keep })
                else p.copy(parents = p.parents.map(::swap).distinct().sorted(), partner = p.partner?.let(::swap))
            },
            stories = c.stories.map { if (it.person == drop) it.copy(person = keep) else it },
            same = same,
            apart = c.apart.map { it.split('|') }.map { (x, y) -> swap(x) to swap(y) }.filter { (x, y) -> x != y }.map { (x, y) -> apartKey(x, y) }.toSet(),
            // Either of the two names having said no holds for the one person.
            no = c.no[drop]?.let { c.no - drop + (keep to maxOf(it, c.no[keep] ?: 0L)) } ?: c.no,
        )
    }

    /** People who may be one: the same name, or what they are called and the year they were born. */
    fun alike(c: Quilt): List<Pair<Person, Person>> {
        fun plain(s: String) = s.lowercase().filter { it.isLetter() || Character.getType(it).toByte() == Character.NON_SPACING_MARK }
        val out = ArrayList<Pair<Person, Person>>()
        val people = c.people.sortedBy { it.id }
        for (i in people.indices) for (j in i + 1 until people.size) {
            val a = people[i]; val b = people[j]
            if (a.born != null && b.born != null && a.born != b.born) continue
            if (a.woman != null && b.woman != null && a.woman != b.woman) continue
            val name = plain(a.name).isNotEmpty() && plain(a.name) == plain(b.name)
            val call = a.born != null && a.born == b.born && plain(a.call).isNotEmpty() && plain(a.call) == plain(b.call)
            if ((name || call) && apartKey(a.id, b.id) !in c.apart) out.add(a to b)
        }
        return out
    }
}
