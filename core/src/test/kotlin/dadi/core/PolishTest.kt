package dadi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PolishTest {
    private val sita = Person("sita", "सीता देवी")
    private val other = Person("sita2", "सीता देवी")
    private val story = Story("s1", 1, "sita", told = "2026-11-14")

    @Test fun datesAreSaidAsPeopleSayThem() {
        assertEquals("14 नवंबर 2026", sayDate("2026-11-14", true))
        assertEquals("5 January 2027", sayDate("2027-01-05", false))
        assertEquals("2026-13-01", sayDate("2026-13-01", true))
        assertEquals("long ago", sayDate("long ago", true))
        assertEquals("long ago", sayDateBoth("long ago"))
    }

    @Test fun twoPeopleSaidToBeTwoAreNotAskedAboutAgain() {
        val q = Quilt(people = listOf(sita, other))
        assertEquals(1, Join.alike(q).size)
        val two = q.twoPeople("sita2", "sita")
        assertTrue(Join.alike(two).isEmpty())
        // It travels in a copy, and a copy from before the answer does not undo it.
        assertEquals(two.apart, readCollection(two.json()).apart)
        assertTrue(Join.alike(Join.into(two, q).collection).isEmpty())
        assertTrue(Join.alike(Join.into(q, two).collection).isEmpty())
        assertThrows(Json.Bad::class.java) { readCollection(two.json().replace("sita|sita2", "../x|sita")) }
    }

    @Test fun aStoryBroughtBackStaysWhenThatCopyIsJoinedAgain() {
        val mine = Quilt(people = listOf(sita), stories = listOf(story))
        val theirs = Quilt(people = listOf(sita), removed = mapOf("s1" to 1))
        val away = Join.into(mine, theirs, now = 5).collection
        assertEquals(5L, away.story("s1")!!.out)
        val back = away.with(away.story("s1")!!.copy(out = 0, why = "", stays = true))
        val again = Join.into(readCollection(back.json()), theirs, now = 9)
        assertEquals(0L, again.collection.story("s1")!!.out)
        assertTrue(again.takenOut.isEmpty())
        // What I decided for myself does not travel into somebody else's phone.
        assertEquals(false, Join.into(Quilt(), back).collection.story("s1")!!.stays)
    }

    @Test fun aTimeNoClockWillEverSayIsDamage() {
        val no = Quilt(people = listOf(sita), no = mapOf("sita" to Long.MAX_VALUE))
        assertThrows(Json.Bad::class.java) { readCollection(no.json()) }
        val yes = Quilt(stories = listOf(Story("a", 0, "sita", consent = true, agreed = true, answered = Long.MAX_VALUE)))
        assertThrows(Json.Bad::class.java) { readCollection(yes.json()) }
    }

    @Test fun aKnotSitsWhereTheMarkIs() {
        assertEquals(0, Stitches.knot(0, 1000, 8))
        assertEquals(4, Stitches.knot(500, 1000, 8))
        assertEquals(7, Stitches.knot(9999, 1000, 8))
    }
}
