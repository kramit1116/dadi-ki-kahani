package dadi.core

/** One place in the tree: a person, the one beside them if any, and their children below. */
data class Branch(val people: List<Person>, val children: List<Branch>)

/**
 * The family as nested lists, eldest first. Everyone appears exactly once, whatever the links say: unknown parents,
 * two marriages, or a mistake that makes somebody their own grandmother.
 */
fun tree(people: List<Person>): List<Branch> {
    val byId = people.associateBy { it.id }
    val order = compareBy<Person>({ it.born ?: Int.MAX_VALUE }, { it.name }, { it.id })
    val partners = HashMap<String, MutableSet<String>>()
    fun pair(a: String, b: String) {
        if (a == b || a !in byId || b !in byId) return
        partners.getOrPut(a) { sortedSetOf() }.add(b); partners.getOrPut(b) { sortedSetOf() }.add(a)
    }
    for (p in people) {
        p.partner?.let { pair(p.id, it) }
        val parents = p.parents.filter { it in byId }
        if (parents.size == 2) pair(parents[0], parents[1])
    }
    val children = HashMap<String, MutableList<Person>>()
    for (p in people) for (parent in p.parents) if (parent in byId) children.getOrPut(parent) { ArrayList() }.add(p)
    val placed = HashSet<String>()
    fun branch(p: Person): Branch {
        placed.add(p.id)
        val here = arrayListOf(p)
        for (id in partners[p.id].orEmpty()) if (id !in placed) { placed.add(id); here.add(byId.getValue(id)) }
        val below = here.flatMap { children[it.id].orEmpty() }.distinctBy { it.id }.sortedWith(order)
        val out = ArrayList<Branch>()
        for (c in below) if (c.id !in placed) out.add(branch(c))
        return Branch(here, out)
    }
    val roots = ArrayList<Branch>()
    // Start with those who have no parents here and whose partners have none either, then whoever is left.
    fun rootless(p: Person) = p.parents.none { it in byId } && partners[p.id].orEmpty().all { q -> byId.getValue(q).parents.none { it in byId } }
    for (p in people.sortedWith(order)) if (p.id !in placed && rootless(p)) roots.add(branch(p))
    for (p in people.sortedWith(order)) if (p.id !in placed) roots.add(branch(p))
    return roots
}
