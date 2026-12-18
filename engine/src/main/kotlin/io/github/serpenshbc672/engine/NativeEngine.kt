package io.github.serpenshbc672.engine

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal object NativeBridge {
    init {
        System.loadLibrary("sudoku_jni")
    }

    external fun exchange(request: String): String
}

@Serializable
private data class Request(
    val op: String,
    val position: Position? = null,
    val grid: String? = null,
    val draft: Boolean? = null,
    val level: String? = null,
    val clues: Int? = null,
    val seed: Long? = null,
    val cell: Int? = null,
    val digit: Int? = null,
    val remove: Boolean? = null,
    val order: List<String>? = null,
    val all: Boolean? = null,
)

@Serializable
private data class Reply(
    val error: String? = null,
    val board: Board? = null,
    val solution: String? = null,
    val keys: List<String>? = null,
    val advanced: List<String>? = null,
    val differences: List<Int> = emptyList(),
    val assessment: Assessment? = null,
    val suggestions: List<Suggestion>? = null,
)

/** Synchronous by design. Call from a worker dispatcher in Android. */
object NativeEngine : SudokuEngine {
    private fun call(request: Request): Reply {
        val reply =
            Json.decodeFromString<Reply>(NativeBridge.exchange(Json.encodeToString(request)))
        reply.error?.let { throw EngineError(it, reply.differences) }
        return reply
    }

    override fun catalog(advanced: Boolean): List<String> {
        val reply = call(Request("catalog"))
        return requireNotNull(if (advanced) reply.advanced else reply.keys)
    }

    override fun custom(clues: Int, seed: Long) =
        requireNotNull(call(Request("custom", clues = clues, seed = seed and Long.MAX_VALUE)).board)

    override fun assess(grid: String) =
        requireNotNull(call(Request("assess", grid = grid)).assessment)

    override fun generate(level: Level, seed: Long) =
        requireNotNull(
            call(
                    Request(
                        "generate",
                        level = level.name.lowercase(),
                        seed = seed and Long.MAX_VALUE,
                    )
                )
                .board
        )

    override fun load(grid: String, draft: Boolean) =
        requireNotNull(call(Request("load", grid = grid, draft = draft)).board)

    override fun restore(position: Position) =
        requireNotNull(call(Request("restore", position)).board)

    override fun enter(board: Board, cell: Int, digit: Int) =
        requireNotNull(call(Request("enter", board.position(), cell = cell, digit = digit)).board)

    override fun candidate(board: Board, cell: Int, digit: Int, remove: Boolean) =
        requireNotNull(
            call(
                    Request(
                        "candidate",
                        board.position(),
                        cell = cell,
                        digit = digit,
                        remove = remove,
                    )
                )
                .board
        )

    override fun solveUnique(grid: String) =
        requireNotNull(call(Request("check", grid = grid)).solution)

    override fun hints(board: Board, order: List<String>, all: Boolean) =
        requireNotNull(
            call(Request("hint", board.position(), order = order, all = all)).suggestions
        )
}
