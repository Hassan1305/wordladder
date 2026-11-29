package app.wordladder.data

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HintPickTest {
    private fun hints(n: Int) = List(n) { "hint $it" }

    @Test fun leastRecentFirst() {
        val last = mapOf("hint 0" to 300L, "hint 1" to 100L, "hint 2" to 200L)
        assertEquals(listOf("hint 1", "hint 2"), HintPick.pick(hints(3), last, Random(1)))
    }

    @Test fun neverShownBeatsShown() {
        val last = mapOf("hint 0" to 5L, "hint 1" to 6L)
        assertEquals(listOf("hint 2", "hint 3"), HintPick.pick(hints(4), last, Random(7)).sorted())
    }

    @Test fun tiesAreBrokenRandomly() {
        val seen = (0 until 60).map { HintPick.pick(hints(5), emptyMap(), Random(it)).first() }.toSet()
        assertTrue("all hints should lead sometimes: $seen", seen.size == 5)
    }

    @Test fun tieBreakOnlyAmongTies() {
        val last = mapOf("hint 0" to 9L)
        repeat(30) { assertTrue("hint 0" !in HintPick.pick(hints(3), last, Random(it))) }
    }

    @Test fun zeroOneTwo() {
        assertEquals(emptyList<String>(), HintPick.pick(emptyList(), emptyMap(), Random(1)))
        assertEquals(listOf("hint 0"), HintPick.pick(hints(1), emptyMap(), Random(1)))
        assertEquals(setOf("hint 0", "hint 1"), HintPick.pick(hints(2), emptyMap(), Random(1)).toSet())
    }

    @Test fun twenty() {
        val out = HintPick.pick(hints(20), emptyMap(), Random(3))
        assertEquals(2, out.size)
        assertEquals(2, out.toSet().size)
    }

    @Test fun neverDuplicatesOrBlank() {
        val out = HintPick.pick(listOf("a", " a ", "", "  ", "b", "a"), emptyMap(), Random(2))
        assertEquals(setOf("a", "b"), out.toSet())
        assertEquals(2, out.size)
        assertEquals(1, HintPick.pick(listOf("same", "same"), emptyMap(), Random(2)).size)
    }

    @Test fun stableWhenAllEqual() {
        val last = hints(6).associateWith { 50L }
        assertEquals(HintPick.pick(hints(6), last, Random(11)), HintPick.pick(hints(6), last, Random(11)))
    }

    @Test fun rotatesThroughEveryHint() {
        // Simulate showing both picks each time: every hint comes up within a few rounds.
        val last = mutableMapOf<String, Long>()
        val shown = mutableSetOf<String>()
        var t = 1L
        repeat(3) { for (h in HintPick.pick(hints(6), last, Random(it))) { last[h] = t++; shown += h } }
        assertEquals(6, shown.size)
    }

    @Test fun mergeOldDocuments() {
        assertEquals(listOf("a", "b"), HintPick.merge(null, "a", "b"))
        assertEquals(listOf("a"), HintPick.merge(null, "a", ""))
        assertEquals(listOf("x", "y", "z"), HintPick.merge(listOf("x", " y ", "", "z"), "old", "old2"))
        assertEquals(emptyList<String>(), HintPick.merge(emptyList<String>(), "old", "old2"))
    }

    @Test fun cleanTrimsCapsAndDropsBlanks() {
        val long = "a".repeat(200)
        val out = HintPick.clean(listOf("  one  ", "", "   ", "two\nlines", long) + List(30) { "h$it" })
        assertEquals("one", out[0])
        assertEquals("two lines", out[1])
        assertEquals(HintPick.MAX_LEN, out[2].length)
        assertEquals(HintPick.MAX_HINTS, out.size)
    }

    @Test fun moveUpDownAndEdges() {
        val l = listOf("a", "b", "c")
        assertEquals(listOf("b", "a", "c"), HintPick.move(l, 1, -1))
        assertEquals(listOf("a", "c", "b"), HintPick.move(l, 1, 1))
        assertEquals(l, HintPick.move(l, 0, -1))
        assertEquals(l, HintPick.move(l, 2, 1))
        assertEquals(l, HintPick.move(l, 5, -1))
    }
}
