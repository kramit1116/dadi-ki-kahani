package dadi.core

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class TreeTest {
    private fun ids(b: List<Branch>): List<String> = b.flatMap { x -> x.people.map { it.id } + ids(x.children) }
    private fun p(id: String, born: Int? = null, vararg parents: String, partner: String? = null) = Person(id, id, born = born, parents = parents.toList(), partner = partner)

    @Test fun devanagariNamesBecomeFileNames() {
        assertEquals(listOf("sita devi", "rameshvar", "usha", "anil", "pihu", "mira", "kamala", "Anil"), listOf("सीता देवी", "रामेश्वर", "उषा", "अनिल", "पीहू", "मीरा", "कमला", "Anil").map(::latin))
    }

    @Test fun oneTwelveAndSixtyPeopleEachAppearOnce() {
        assertEquals(listOf("a"), ids(tree(listOf(p("a")))))
        val twelve = listOf(p("dadi", 1941), p("dada", 1936, partner = "dadi"), p("usha", 1966, "dadi", "dada"), p("anil", 1963, "dadi", "dada"), p("meena", 1970, partner = "anil"),
            p("pihu", 1998, "anil", "meena"), p("raj", 2001, "anil", "meena"), p("second", 1972, partner = "anil"), p("kid", 2008, "anil", "second"), p("lone"), p("nani", 1945), p("ghar", 1990, "unknown-parent"))
        val t = tree(twelve)
        assertEquals(twelve.map { it.id }.sorted(), ids(t).sorted())
        val dada = t.first { "dada" in it.people.map { q -> q.id } }
        assertEquals(listOf("anil", "usha"), dada.children.map { it.people.first().id })
        assertEquals(setOf("anil", "meena", "second"), dada.children[0].people.map { it.id }.toSet())
        assertEquals(listOf("pihu", "raj", "kid"), dada.children[0].children.map { it.people.first().id })
        val r = Random(9)
        repeat(200) {
            val n = 60
            val many = (0 until n).map { i -> p("p$i", 1900 + r.nextInt(120), *Array(r.nextInt(3)) { "p${r.nextInt(n)}" }, partner = if (r.nextInt(4) == 0) "p${r.nextInt(n)}" else null) }
            assertEquals(many.map { it.id }.sorted(), ids(tree(many)).sorted())
        }
    }
}
