package io.github.serpenshbc672.sudoku

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Controls(game: GameViewModel, onBounds: (Rect) -> Unit) {
    val board = game.board ?: return
    val selected = game.selected
    val editing = !game.working && !game.auto && game.solution == null
    val canType = editing && selected != null && board.givens[selected] == '0'
    MessagePanel(game)
    if (!game.creating && game.solution == null) TimerRow(game)
    Actions(game, editing)
    if (!game.auto && game.solution == null) {
        Toolbar(game, editing)
        NumberPad(game, canType)
        StringPanel(game, onBounds)
    }
}

internal fun GameViewModel.timeLabel() = "%02d:%02d".format(seconds / 60, seconds % 60)

@Composable
private fun TimerRow(game: GameViewModel) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (game.timing || game.seconds > 0) {
            Text(
                game.timeLabel(),
                fontFamily = FontFamily.Monospace,
                color = colors.onSurfaceVariant,
            )
        }
        if (!game.timing && game.board?.complete == false) {
            TextButton(game::startTimer, enabled = !game.working && !game.auto) {
                Text(
                    if (game.seconds == 0L) stringResource(R.string.start)
                    else stringResource(R.string.resume_clock)
                )
            }
        }
        Spacer(Modifier.weight(1f))
        ToolIcon(Glyph.Pencil, !game.working && !game.auto, game.tool == Tool.Pencil) {
            game.toggleTool(Tool.Pencil)
        }
        ToolIcon(Glyph.Eraser, !game.working && !game.auto, game.tool == Tool.Eraser) {
            game.toggleTool(Tool.Eraser)
        }
        Chip(
            stringResource(R.string.candidates),
            game.candidates || game.auto,
            !game.working && !game.auto,
            game::toggleCandidates,
        )
    }
}

@Composable
private fun NumberPad(game: GameViewModel, canType: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (digit in 1..9) {
            Surface(
                onClick = { game.input(digit) },
                enabled = canType,
                modifier = Modifier.weight(1f),
                color = colors.surfaceContainerLowest,
                shape = RoundedCornerShape(10.dp),
            ) {
                Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "$digit",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (canType) colors.primary else colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun Actions(game: GameViewModel, editing: Boolean) {
    var clear by remember { mutableStateOf(false) }
    var challenge by remember { mutableStateOf(false) }
    val board = game.board ?: return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        when {
            game.creating -> {
                Action(
                    stringResource(R.string.verify),
                    Modifier.weight(1f),
                    editing,
                    primary = true,
                    game::validate,
                )
                Action(
                    stringResource(R.string.clear_board),
                    Modifier.weight(1f),
                    editing && board.grid.any { it != '0' },
                ) {
                    clear = true
                }
            }
            game.auto -> {
                Action(
                    if (game.paused) stringResource(R.string.resume)
                    else stringResource(R.string.pause),
                    Modifier.weight(1f),
                    onClick = game::togglePause,
                )
                Action(
                    stringResource(R.string.takeover),
                    Modifier.weight(1f),
                    primary = true,
                    onClick = game::stopAuto,
                )
            }
            game.solution != null ->
                Action(
                    stringResource(R.string.back_play),
                    Modifier.weight(1f),
                    primary = true,
                    onClick = game::toggleSolution,
                )
            else -> {
                val label =
                    when {
                        game.pending == null -> stringResource(R.string.hint)
                        game.pending!!.finding.fill != null -> stringResource(R.string.reveal)
                        else -> stringResource(R.string.apply_removals)
                    }
                Action(
                    label,
                    Modifier.weight(1f),
                    editing && !board.complete,
                    primary = true,
                    game::hint,
                )
                Action(
                    stringResource(R.string.auto_play),
                    Modifier.weight(1f),
                    editing && !board.complete,
                    onClick = game::startAuto,
                )
                Action(
                    stringResource(R.string.view_answer),
                    Modifier.weight(1f),
                    editing,
                    onClick = game::toggleSolution,
                )
            }
        }
    }
    if (clear)
        Confirm(
            stringResource(R.string.clear_title),
            stringResource(R.string.clear_body),
            { clear = false },
            game::clearDraft,
        )
    if (game.creating && game.validated) {
        Action(
            stringResource(R.string.own_challenge),
            Modifier.fillMaxWidth(),
            editing,
            primary = true,
        ) {
            challenge = true
        }
    }
    if (challenge)
        Confirm(
            stringResource(R.string.challenge_title),
            stringResource(R.string.challenge_body),
            { challenge = false },
            game::challenge,
        )
}

@Composable
private fun Toolbar(game: GameViewModel, editing: Boolean) {
    var confirm by remember { mutableStateOf(false) }
    val history = game.timeline ?: return
    Surface(color = colors.surface, shape = RoundedCornerShape(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            ToolIcon(Glyph.Undo, editing && history.past.isNotEmpty(), onClick = game::undo)
            ToolIcon(Glyph.Forward, editing && history.future.isNotEmpty(), onClick = game::redo)
            if (!game.creating) {
                val changed =
                    history.now.grid != history.now.givens ||
                        history.now.excluded.any { it != 0 } ||
                        history.now.manual.isNotEmpty()
                TextButton(game::assess, enabled = editing) { Text(stringResource(R.string.rate)) }
                ToolIcon(Glyph.Reset, editing && changed) { confirm = true }
            }
            val selected = game.selected
            ToolIcon(
                Glyph.Clear,
                editing &&
                    selected != null &&
                    history.now.givens[selected] == '0' &&
                    history.now.grid[selected] != '0',
            ) {
                game.input(0)
            }
        }
    }
    if (confirm)
        Confirm(
            stringResource(R.string.reset_title),
            stringResource(R.string.reset_body),
            { confirm = false },
            game::reset,
        )
}

@Composable
fun Action(
    text: String,
    modifier: Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (primary && enabled) colors.primary else colors.surface,
        contentColor =
            when {
                !enabled -> colors.onSurfaceVariant.copy(alpha = .48f)
                primary -> colors.onPrimary
                else -> colors.onSurface
            },
    ) {
        Box(
            Modifier.heightIn(min = 48.dp).padding(vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text, fontWeight = FontWeight.Medium, fontSize = 14.sp)
        }
    }
}

@Composable
private fun StringPanel(game: GameViewModel, onBounds: (Rect) -> Unit) {
    DisposableEffect(game) { onDispose { game.keyboardEditing = false } }
    val grid = game.board!!.grid.chunked(9).joinToString("\n")
    val input = game.draftText
    val focus = LocalFocusManager.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            kotlinx.coroutines.delay(1200)
            copied = false
        }
    }
    val clipboard = LocalClipboardManager.current
    val text = if (game.creating) input else grid
    Section(
        if (game.creating) stringResource(R.string.draft_string)
        else stringResource(R.string.current_grid)
    ) {
        if (game.creating) {
            OutlinedTextField(
                input,
                game::editText,
                Modifier.fillMaxWidth()
                    .onGloballyPositioned { onBounds(it.boundsInRoot()) }
                    .onFocusChanged { game.keyboardEditing = it.isFocused },
                placeholder = { Text(stringResource(R.string.input_hint)) },
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
                minLines = 3,
                maxLines = 9,
            )
        } else {
            Text(
                grid,
                fontFamily = FontFamily.Monospace,
                color = colors.onSurfaceVariant,
                fontSize = 15.sp,
                letterSpacing = 4.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (game.creating) {
                Action(
                    stringResource(R.string.to_grid),
                    Modifier.weight(1f),
                    !game.working && input.isNotBlank(),
                    true,
                ) {
                    focus.clearFocus()
                    game.importDraft(input)
                }
                Action(
                    stringResource(R.string.to_text),
                    Modifier.weight(1f),
                    !game.working && game.board!!.grid.any { it != '0' },
                ) {
                    game.exportDraft()
                }
            }
            ToolIcon(Glyph.Copy, text.isNotBlank()) {
                clipboard.setText(AnnotatedString(text))
                copied = true
            }
            if (game.creating) ToolIcon(Glyph.Close, input.isNotEmpty()) { game.editText("") }
            if (!game.creating && copied) Text(stringResource(R.string.copied))
        }
        if (game.creating && copied) Text(stringResource(R.string.copied))
    }
}
