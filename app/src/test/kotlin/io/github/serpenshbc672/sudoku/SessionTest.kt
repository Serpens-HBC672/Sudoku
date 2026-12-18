package io.github.serpenshbc672.sudoku

import io.github.serpenshbc672.engine.Board
import kotlin.test.*

class SessionTest {
    private fun board(step: Int) =
        Board("0".repeat(81), "0".repeat(81), listOf(step), emptyList(), emptyList(), false)

    @Test
    fun boundedHistoryIncludesCandidatesAndBranchesOnlyOnChanges() {
        var timeline = Timeline(board(0))
        for (i in 1..211) timeline = timeline.push(board(i))
        repeat(201) { timeline = timeline.undo() }
        assertEquals(board(11), timeline.now)
        assertEquals(200, timeline.future.size)
        assertSame(timeline, timeline.push(board(11)))
        repeat(201) { timeline = timeline.redo() }
        assertEquals(board(211), timeline.now)
        assertEquals(200, timeline.past.size)
        val alternate = timeline.undo().push(board(13))
        assertTrue(alternate.future.isEmpty())
        assertEquals(board(210), alternate.undo().now)
    }
}
