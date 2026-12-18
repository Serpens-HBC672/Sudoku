package io.github.serpenshbc672.sudoku

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.serpenshbc672.engine.Level
import kotlinx.coroutines.delay

@Composable
fun SudokuScreen(game: GameViewModel) {
    if (game.board == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (!game.busy)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(game.message ?: R.string.library_error))
                    TextButton(onClick = game::open) { Text(stringResource(R.string.retry)) }
                }
        }
        return
    }
    LaunchedEffect(game.auto, game.paused, game.pending, game.busy, game.interval) {
        if (game.auto && !game.paused && !game.busy) {
            if (game.pending != null || game.lastStep != null) delay(game.interval / 2L)
            game.hint()
        }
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
        val playing = game.screen == Screen.Play && !game.lobby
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
                    if (playing || game.creating) Controls(game) { fieldBounds = it }
                    else Lobby(game)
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
                        if (playing || game.creating) Controls(game) { fieldBounds = it }
                        else Lobby(game)
                    }
                }
            }
        }
    }
    if (game.choices.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = game::cancelChoices,
            title = { Text(stringResource(R.string.choices)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    game.choices.forEach { item ->
                        TextButton({ game.choose(item) }, Modifier.fillMaxWidth()) {
                            Text(techniqueName(item.finding.technique))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(game::cancelChoices) { Text(stringResource(R.string.cancel)) }
            },
        )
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
        editable,
        game::select,
    )
}

@Composable
private fun Header(game: GameViewModel) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.subtitle),
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                color = colors.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(R.string.app_name),
                fontSize = 29.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
            )
        }
        Row(Modifier.background(colors.surface, RoundedCornerShape(25.dp)).padding(4.dp)) {
            Screen.entries.forEach { screen ->
                Chip(screen.title, game.screen == screen) { game.navigate(screen) }
            }
        }
    }
}

@Composable
private fun Difficulty(game: GameViewModel) {
    var confirmation by remember { mutableStateOf(false) }
    var customDialog by remember { mutableStateOf(false) }
    val enabled = !game.working && !game.auto && game.solution == null
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Level.entries.forEach { level ->
            Chip(level.title, game.nextLevel == level && game.nextClues == null, enabled) {
                game.selectLevel(level)
            }
        }
        Chip(
            game.nextClues?.let { stringResource(R.string.clue_count, it) }
                ?: stringResource(R.string.custom),
            game.nextClues != null,
            enabled,
        ) {
            customDialog = true
        }
        Action(
            stringResource(R.string.generate),
            Modifier.widthIn(min = 76.dp),
            enabled,
            primary = true,
        ) {
            if (game.canResume) confirmation = true else game.generate()
        }
    }
    if (customDialog) {
        var clues by remember { mutableIntStateOf(game.nextClues ?: 30) }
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
                    )
                }
            },
            confirmButton = {
                TextButton({
                    game.selectClues(clues)
                    customDialog = false
                }) {
                    Text(stringResource(R.string.choose))
                }
            },
            dismissButton = {
                TextButton({ customDialog = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    if (confirmation) {
        val label =
            game.nextClues?.let { stringResource(R.string.clue_count, it) } ?: game.nextLevel.title
        Confirm(
            stringResource(R.string.generate_question, label),
            stringResource(R.string.replace_body),
            { confirmation = false },
            game::generate,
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
private fun Lobby(game: GameViewModel) {
    MessagePanel(game)
    if (game.canResume)
        Action(
            stringResource(R.string.resume_game),
            Modifier.fillMaxWidth(),
            !game.working,
            true,
            game::resumeGame,
        )
}

@Composable
fun Confirm(title: String, detail: String, dismiss: () -> Unit, action: () -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(title) },
        text = { Text(detail) },
        confirmButton = {
            TextButton({
                dismiss()
                action()
            }) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = { TextButton(dismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun Chip(text: String, active: Boolean, enabled: Boolean = true, click: () -> Unit) {
    Surface(
        onClick = click,
        enabled = enabled,
        shape = RoundedCornerShape(24.dp),
        color = if (active) colors.primary else Color.Transparent,
        contentColor =
            when {
                !enabled -> colors.onSurfaceVariant.copy(alpha = .45f)
                active -> colors.onPrimary
                else -> colors.onSurfaceVariant
            },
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
