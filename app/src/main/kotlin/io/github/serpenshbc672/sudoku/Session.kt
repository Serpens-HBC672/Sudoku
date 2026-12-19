package io.github.serpenshbc672.sudoku

import android.app.UiModeManager
import androidx.compose.ui.res.stringResource
import io.github.serpenshbc672.engine.Board
import io.github.serpenshbc672.engine.Level
import io.github.serpenshbc672.engine.Position
import kotlinx.serialization.Serializable

enum class Screen(val titleId: Int) {
    Play(R.string.play),
    Create(R.string.create),
    Settings(R.string.settings),
}

enum class Tool {
    Entry,
    Pencil,
    Eraser,
}

enum class ThemeChoice(val titleId: Int) {
    System(R.string.follow_system),
    Light(R.string.light),
    Dark(R.string.dark),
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

const val MIN_STEP_MS = 500
const val MAX_STEP_MS = 10000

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
    val manual: List<Int> = emptyList(),
    val custom: Int? = null,
    val bindings: Map<String, String> = emptyMap(),
    val rememberKeys: Boolean = false,
    val intervalMs: Int = 3000,
)

internal fun launchMode(choice: ThemeChoice) =
    when (choice) {
        ThemeChoice.Light -> UiModeManager.MODE_NIGHT_NO
        ThemeChoice.Dark -> UiModeManager.MODE_NIGHT_YES
        ThemeChoice.System -> UiModeManager.MODE_NIGHT_AUTO
    }

val Screen.title: String
    @androidx.compose.runtime.Composable get() = stringResource(titleId)
val ThemeChoice.title: String
    @androidx.compose.runtime.Composable get() = stringResource(titleId)
