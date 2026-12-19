package io.github.serpenshbc672.sudoku

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.serpenshbc672.engine.Level

@Composable
fun SudokuScreen(game: GameViewModel) {
    if (game.board == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (!game.busy)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(game.feedback.notice ?: R.string.library_error))
                    TextButton(onClick = game::open) { Text(stringResource(R.string.retry)) }
                }
        }
        return
    }
    val focus = LocalFocusManager.current
    var fieldBounds by remember(game.screen) { mutableStateOf<Rect?>(null) }
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .pointerInput(game.screen) {
                awaitEachGesture {
                    val down =
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (game.keyboardEditing && fieldBounds?.contains(down.position) != true)
                        focus.clearFocus()
                }
            }
            .safeDrawingPadding()
            .imePadding()
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        val scroll = key(game.screen, game.lobby) { rememberScrollState() }
        val showGrid = game.screen != Screen.Settings
        val wide = maxWidth >= 600.dp && maxWidth > maxHeight && showGrid
        val spacing = Arrangement.spacedBy(if (wide) 4.dp else 8.dp)
        val panel =
            @Composable {
                if (game.creating) {
                    Text(
                        stringResource(R.string.editor_help),
                        color = colors.onSurfaceVariant,
                        fontSize = 14.sp,
                    )
                } else if (game.screen == Screen.Play) Difficulty(game)
            }
        if (wide) {
            val side = minOf(maxHeight - 8.dp, maxWidth - 296.dp, 680.dp).coerceAtLeast(200.dp)
            Row(
                Modifier.widthIn(max = side + 510.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.width(side).align(Alignment.CenterVertically)) { Puzzle(game) }
                Column(
                    Modifier.weight(1f).verticalScroll(scroll).padding(vertical = 6.dp),
                    verticalArrangement = spacing,
                ) {
                    Header(game)
                    panel()
                    Controls(game) { fieldBounds = it }
                }
            }
        } else {
            Column(
                Modifier.widthIn(max = if (showGrid) 660.dp else 520.dp)
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(vertical = 8.dp),
                verticalArrangement = spacing,
            ) {
                Header(game)
                when {
                    game.screen == Screen.Settings -> Settings(game)
                    else -> {
                        panel()
                        Puzzle(game)
                        Controls(game) { fieldBounds = it }
                    }
                }
            }
        }
    }
}

// Read the current position and the active page together, in the same composition.
@Composable
private fun Puzzle(game: GameViewModel) {
    val playing = game.screen == Screen.Play && !game.lobby
    val editable = playing || game.creating
    val position = if (editable) game.board ?: return else emptyBoard
    BoardView(
        position,
        if (editable) game.selected else null,
        game.pending?.finding,
        game.solution,
        playing && (game.candidates || game.auto),
        editable && !game.auto,
        game::select,
    )
}

@Composable
private fun Header(game: GameViewModel) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.subtitle),
                Modifier.weight(1f),
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                color = colors.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
            )
            if (game.creating || game.screen == Screen.Play && !game.lobby) {
                Text(
                    stringResource(R.string.givens, game.givenCount),
                    color = colors.secondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.app_name),
                Modifier.weight(1f),
                fontSize = 29.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
            )
            Row(Modifier.background(colors.surface, MaterialTheme.shapes.large).padding(4.dp)) {
                Screen.entries.forEach { screen ->
                    Chip(screen.title, game.screen == screen) { game.navigate(screen) }
                }
            }
        }
    }
}

private data class RequestPuzzle(val level: Level, val clues: Int? = null)

@Composable
private fun Difficulty(game: GameViewModel) {
    var request by remember { mutableStateOf<RequestPuzzle?>(null) }
    var customDialog by remember { mutableStateOf(false) }
    val enabled = !game.working && !game.auto && game.solution == null
    val current = RequestPuzzle(game.level ?: Level.Medium, game.custom)
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Level.entries.forEach { level ->
            Chip(level.title, game.level == level && game.custom == null, enabled) {
                if (!game.busy && (game.lobby || game.level != level))
                    request = RequestPuzzle(level)
            }
        }
        Chip(
            game.custom?.let { stringResource(R.string.clue_count, it) }
                ?: stringResource(R.string.custom),
            game.custom != null,
            enabled,
        ) {
            if (!game.busy) customDialog = true
        }
        Action(
            stringResource(R.string.generate),
            Modifier.widthIn(min = 76.dp),
            enabled,
            primary = true,
        ) {
            if (!game.busy) {
                if (game.hasPreviousGame) request = current
                else game.generate(current.level, current.clues)
            }
        }
    }
    if (customDialog) {
        val customLabel = stringResource(R.string.custom_clues)
        var clues by remember { mutableIntStateOf(game.custom ?: 30) }
        AlertDialog(
            onDismissRequest = { customDialog = false },
            title = { Text(stringResource(R.string.custom_clues)) },
            text = {
                Column {
                    Text(stringResource(R.string.clue_explain, clues))
                    Slider(
                        value = clues.toFloat(),
                        onValueChange = { clues = kotlin.math.round(it).toInt() },
                        valueRange = 17f..45f,
                        steps = 27,
                        modifier = Modifier.semantics { contentDescription = customLabel },
                    )
                    if (game.hasPreviousGame) Text(stringResource(R.string.replace_body))
                }
            },
            confirmButton = {
                TextButton({
                    customDialog = false
                    game.generate(current.level, clues)
                }) {
                    Text(stringResource(R.string.apply_puzzle))
                }
            },
            dismissButton = {
                TextButton({ customDialog = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    request?.let { proposed ->
        val label =
            proposed.clues?.let { stringResource(R.string.clue_count, it) } ?: proposed.level.title
        Confirm(
            stringResource(R.string.generate_question, label),
            stringResource(
                if (game.hasPreviousGame) R.string.replace_body else R.string.new_puzzle_body
            ),
            { request = null },
            { game.generate(proposed.level, proposed.clues) },
            confirmLabel = stringResource(R.string.apply_puzzle),
        )
    }
}

private val emptyBoard =
    io.github.serpenshbc672.engine.Board(
        "0".repeat(81),
        "0".repeat(81),
        List(81) { 0 },
        List(81) { 0 },
        emptyList(),
        false,
    )

@Composable
fun Confirm(
    title: String,
    detail: String,
    dismiss: () -> Unit,
    action: () -> Unit,
    confirmLabel: String = stringResource(R.string.confirm),
) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(title) },
        text = { Text(detail) },
        confirmButton = {
            TextButton({
                dismiss()
                action()
            }) {
                Text(confirmLabel)
            }
        },
        dismissButton = { TextButton(dismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun Chip(text: String, active: Boolean, enabled: Boolean = true, click: () -> Unit) {
    val ink = colors.chipInk(active, enabled)
    Surface(
        onClick = click,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        color = ink.background,
        contentColor = ink.foreground,
        border = if (active && !enabled) BorderStroke(1.dp, colors.primary) else null,
        modifier =
            Modifier.semantics { selected = active }
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
    ) {
        Box(
            Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}
