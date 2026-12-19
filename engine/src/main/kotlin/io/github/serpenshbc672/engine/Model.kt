package io.github.serpenshbc672.engine

import kotlinx.serialization.Serializable

@Serializable
data class Board(
    val givens: String,
    val grid: String,
    val excluded: List<Int>,
    val masks: List<Int>,
    val conflicts: List<Int>,
    val complete: Boolean,
    // Display-only annotations. Never pass these as solver constraints.
    val manual: List<Int> = emptyList(),
    @kotlinx.serialization.Transient val hintCells: Set<Int> = emptySet(),
) {
    fun position() = Position(givens, grid, excluded, manual)

    fun visibleMask(cell: Int, automatic: Boolean): Int =
        manual.getOrElse(cell) { 0 } or (if (automatic) masks[cell] else 0)
}

@Serializable
data class Position(
    val givens: String,
    val grid: String,
    val excluded: List<Int>,
    val manual: List<Int> = emptyList(),
)

@Serializable data class Fact(val cell: Int, val digit: Int)

@Serializable
data class Finding(
    val technique: String,
    val fill: Fact?,
    val eliminations: List<Fact>,
    val pattern: List<Int>,
    val digits: List<Int>,
    val unit: Int?,
    val target: Int?,
    val symmetry: String? = null,
    val kind: String? = null,
)

/** A preview and the corresponding validated state, applied together or discarded. */
@Serializable data class Suggestion(val finding: Finding, val after: Board)

enum class Level {
    Easy,
    Medium,
    Hard,
}

@Serializable
data class Assessment(
    val steps: Int,
    val peak: Int,
    val sum: Int,
    val hardest: String?,
    val solved: Boolean,
)

class EngineError(val code: String, val differences: List<Int> = emptyList()) : Exception(code)

interface SudokuEngine {
    fun catalog(advanced: Boolean = false): List<String>

    fun custom(clues: Int, seed: Long): Board

    fun assess(grid: String): Assessment

    fun generate(level: Level, seed: Long): Board

    fun load(grid: String, draft: Boolean = false): Board

    fun restore(position: Position): Board

    fun enter(board: Board, cell: Int, digit: Int): Board

    fun candidate(board: Board, cell: Int, digit: Int, remove: Boolean): Board

    fun solveUnique(grid: String): String

    fun hints(board: Board, order: List<String>, all: Boolean = true): List<Suggestion>
}
