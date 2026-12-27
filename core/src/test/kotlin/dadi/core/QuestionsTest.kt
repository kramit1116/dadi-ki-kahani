package dadi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionsTest {
    private val q = Questions.load()

    @Test fun oneHundredAndFiftyInTenThemesAndNoneTwice() {
        assertEquals(10, q.themes.size)
        assertEquals(150, q.all.size)
        assertEquals(150, q.all.map { it.en }.toSet().size)
        for (x in q.all) for (s in listOf(x.hi(true), x.hi(false), x.nextHi(true), x.nextHi(false))) {
            assertFalse(s, s.contains('{') || s.contains('|') || s.contains('}'))
            assertTrue(s, s.any { it in '\u0900'..'\u097f' })
        }
    }

    @Test fun aWholeLifeOfEveningsHasEveryQuestionOnce() {
        val asked = ArrayList<String>()
        var hardAt = -1
        var lastAt = -1
        while (true) {
            val next = q.next(asked, asked.size, "मगही") ?: break
            assertFalse(next.id, next.id in asked)
            if (next.theme == "hard" && hardAt < 0) hardAt = asked.size
            if (next.theme == "after" && lastAt < 0) lastAt = asked.size
            asked.add(next.id)
        }
        assertEquals(150, asked.size)
        assertTrue("$hardAt $lastAt", hardAt >= 5 && lastAt >= 10)
        // Never more than three from one theme in a row while others wait.
        val themes = asked.take(100).map { q[it]!!.theme }
        assertTrue(themes.windowed(4).none { it.toSet().size == 1 })
        assertNull(q.next(asked, 200))
    }

    @Test fun theFirstIsAboutTheHouseAndASkippedOneDoesNotComeBack() {
        assertEquals("house-1", q.next(emptyList(), 0)!!.id)
        assertEquals("house-2", q.next(emptyList(), 0, skipped = setOf("house-1"))!!.id)
    }

    /** The design's own rule: nothing that yes or no can answer, and no goodbye. */
    @Test fun noQuestionIsAnsweredByYesOrNoAndNoneIsAGoodbye() {
        val closed = Regex("(And )?(Do|Does|Did|Is|Are|Was|Were|Has|Have|Will|Would|Could|Can)\\b.*")
        for (x in q.all) for (en in listOf(x.en, x.nextEn)) assertFalse("${x.id}: $en", closed.matches(en))
        for (x in q.all) for (s in listOf(x.en, x.nextEn, x.hi(true), x.nextHi(true))) {
            assertFalse(s, listOf("Last of all", "remembered", "आख़िर में,", "याद किए जाना").any { it in s })
        }
    }

    @Test fun theVerbFollowsThePerson() {
        assertEquals("किस पेड़ पर चढ़ती थीं?", q["small-1"]!!.hi(true))
        assertEquals("किस पेड़ पर चढ़ते थे?", q["small-1"]!!.hi(null))
    }
}
