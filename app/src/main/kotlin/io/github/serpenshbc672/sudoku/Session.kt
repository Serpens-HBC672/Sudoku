package io.github.serpenshbc672.sudoku

import io.github.serpenshbc672.engine.Board
import io.github.serpenshbc672.engine.Level
import io.github.serpenshbc672.engine.Position
import kotlinx.serialization.Serializable

enum class Screen(val title: String) {
    Play("做题"),
    Create("自建"),
    Settings("设置"),
}

enum class Tool {
    Entry,
    Pencil,
    Eraser,
}

enum class ThemeChoice(val title: String) {
    System("跟随系统"),
    Light("浅色"),
    Dark("深色"),
}

/** History is per screen and bounded. Only the current position goes to storage. */
data class Timeline(
    val now: Board,
    val past: List<Board> = emptyList(),
    val future: List<Board> = emptyList(),
) {
    fun push(next: Board): Timeline =
        if (next == now) this else Timeline(next, (past + now).takeLast(200))

    fun undo() = if (past.isEmpty()) this else Timeline(past.last(), past.dropLast(1), future + now)

    fun redo() =
        if (future.isEmpty()) this else Timeline(future.last(), past + now, future.dropLast(1))
}

@Serializable
data class SavedSession(
    val play: Position,
    val draft: Position,
    val level: Level?,
    val seconds: Long,
    val candidates: Boolean,
    val theme: ThemeChoice,
    val order: List<String>,
    val listHints: Boolean,
)
