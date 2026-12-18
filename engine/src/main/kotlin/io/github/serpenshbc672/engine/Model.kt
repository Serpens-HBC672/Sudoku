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
) {
    fun position() = Position(givens, grid, excluded)
}

@Serializable data class Position(val givens: String, val grid: String, val excluded: List<Int>)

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
)

/** A preview and the corresponding validated state, applied together or discarded. */
@Serializable data class Suggestion(val finding: Finding, val after: Board)

enum class Level {
    Easy,
    Medium,
    Hard,
}

class EngineError(val code: String) : Exception(code)

interface SudokuEngine {
    fun catalog(): List<String>

    fun generate(level: Level, seed: Long): Board

    fun load(grid: String, draft: Boolean = false): Board

    fun restore(position: Position): Board

    fun enter(board: Board, cell: Int, digit: Int): Board

    fun candidate(board: Board, cell: Int, digit: Int, remove: Boolean): Board

    fun solveUnique(grid: String): String

    fun hints(board: Board, order: List<String>, all: Boolean = true): List<Suggestion>
}
