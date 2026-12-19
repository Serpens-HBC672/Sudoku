package io.github.serpenshbc672.engine

import kotlin.test.*

class NativeEngineTest {
    private val engine = NativeEngine
    private val puzzle =
        "006000000080003600900100050000000420600700800000459000031000200000008007590000004"

    @Test
    fun importsDraftAndValidates() {
        val draft =
            engine.load(puzzle.replace('0', '.').chunked(9).joinToString("\n"), draft = true)
        assertEquals(puzzle, draft.grid)
        assertEquals("0".repeat(81), draft.givens)
        assertEquals(draft, engine.restore(draft.position()))
        assertEquals("316875942", engine.solveUnique(puzzle).take(9))
        assertEquals(
            "multiple",
            assertFailsWith<EngineError> { engine.solveUnique(draft.givens) }.code,
        )
        assertEquals("invalidGrid", assertFailsWith<EngineError> { engine.load("abc") }.code)
        assertEquals(
            "conflict",
            assertFailsWith<EngineError> { engine.solveUnique("1".repeat(81)) }.code,
        )
    }

    @Test
    fun typedHintAndCandidateRoundtrip() {
        val board = engine.load(puzzle)
        val hints = engine.hints(board, engine.catalog())
        assertEquals(Fact(64, 6), hints.first().finding.fill)
        assertEquals(hints.first(), engine.hints(board, engine.catalog(), all = false).single())
        assertEquals('6', hints.first().after.grid[64])
        val locked = engine.hints(board, listOf("lockedCandidate")).single()
        assertEquals(listOf(40, 41), locked.finding.pattern)
        val fact = locked.finding.eliminations.first()
        val edited = engine.candidate(board, fact.cell, fact.digit, true)
        assertEquals(locked.after.masks[fact.cell], edited.masks[fact.cell])
        val restored = engine.candidate(edited, fact.cell, fact.digit, false)
        assertEquals(board.masks, restored.masks)
        assertEquals(1 shl (fact.digit - 1), restored.visibleMask(fact.cell, false))
        assertEquals(restored, engine.restore(restored.position()))
        assertEquals(locked.after, engine.hints(restored, listOf("lockedCandidate")).single().after)
        assertEquals(
            "givenChanged",
            assertFailsWith<EngineError> { engine.enter(board, 2, 0) }.code,
        )
    }

    @Test
    fun generatedPuzzleSurvivesRepeatedCalls() {
        val board = engine.generate(Level.Easy, 42)
        val solution = engine.solveUnique(board.grid)
        var current = board
        for ((i, d) in solution.withIndex()) {
            if (board.grid[i] == '0') current = engine.enter(current, i, d.digitToInt())
        }
        assertTrue(current.complete)
        assertEquals(board.givens, current.givens)
        assertTrue(engine.hints(current, engine.catalog()).isEmpty())
    }

    @Test
    fun fourteenTechniquesAssessmentAndSymmetryPayload() {
        val catalog = engine.catalog()
        assertEquals(
            listOf(
                "nakedSingle",
                "hiddenSingle",
                "lockedCandidate",
                "gsp",
                "nakedPair",
                "hiddenPair",
                "nakedTriple",
                "hiddenTriple",
                "nakedQuad",
                "hiddenQuad",
                "xWing",
                "swordfish",
                "skyscraper",
                "twoStringKite",
            ),
            catalog,
        )
        assertEquals("hiddenQuad", engine.catalog(advanced = true).first())
        val custom = engine.custom(17, 2)
        assertEquals(17, custom.givens.count { it != '0' })
        val solution = engine.solveUnique(custom.givens)
        val report = engine.assess(solution.replaceRange(0, 1, "0"))
        assertTrue(report.solved)
        assertEquals(1, report.steps)
        assertEquals("nakedSingle", report.hardest)
        assertEquals(23, report.peak)
        val multiple = assertFailsWith<EngineError> { engine.solveUnique("0".repeat(81)) }
        assertTrue(multiple.differences.isNotEmpty())
        val assessed = assertFailsWith<EngineError> { engine.assess("0".repeat(81)) }
        assertEquals("multiple", assessed.code)
        assertEquals(multiple.differences, assessed.differences)
        val symmetric =
            engine.load(
                "000001002003000040050060700000800070007003800900050001006080200040600007200009060"
            )
        val step = engine.hints(symmetric, listOf("gsp")).single().finding
        assertEquals("axis", step.kind)
        assertEquals("diagonal", step.symmetry)
        assertEquals(18, step.eliminations.size)
    }
}
