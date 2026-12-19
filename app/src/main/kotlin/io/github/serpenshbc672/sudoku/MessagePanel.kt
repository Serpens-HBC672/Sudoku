package io.github.serpenshbc672.sudoku

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.serpenshbc672.engine.*

private data class Notice(val text: String, val tone: Tone = Tone.Info)

/**
 * A pending operation temporarily owns the panel. Persistent page feedback survives navigation but
 * expires on the next change of position.
 */
@Composable
private fun notice(game: GameViewModel, board: Board): Notice {
    val r = LocalContext.current.resources
    val note = game.feedback
    val hint = game.pending?.finding
    val applied = game.lastStep
    val id = note.notice
    return when {
        game.working -> Notice(stringResource(R.string.calculating))
        id != null && note.tone == Tone.Error -> Notice(stringResource(id), Tone.Error)
        game.lobby && !game.creating -> Notice(stringResource(R.string.guide_lobby))
        game.solution != null -> Notice(stringResource(R.string.answer_mode))
        game.choices.isNotEmpty() -> Notice(stringResource(R.string.choices), Tone.Hint)
        hint?.technique == "fix" -> Notice(r.explain(hint), Tone.Error)
        hint != null -> Notice(r.explain(hint), Tone.Hint)
        board.conflicts.isNotEmpty() -> Notice(stringResource(R.string.err_conflict), Tone.Error)
        id == R.string.stalled ->
            Notice(
                stringResource(R.string.stalled, game.selected?.let { r.coordinate(it) }.orEmpty())
            )
        id != null -> Notice(stringResource(id), note.tone)
        game.creating && game.validated ->
            Notice(stringResource(R.string.guide_valid, game.givenCount), Tone.Success)
        game.creating ->
            Notice(
                stringResource(if (game.draftEdited) R.string.guide_edit else R.string.guide_draft)
            )
        board.complete ->
            Notice(
                if (game.seconds > 0)
                    stringResource(R.string.guide_win, game.timeLabel(), board.hintCells.size)
                else stringResource(R.string.win),
                Tone.Success,
            )
        applied != null -> {
            val fill = applied.fill
            val result =
                if (applied.technique == "fix") stringResource(R.string.guide_fixed)
                else if (fill != null) stringResource(R.string.guide_applied, r.action(applied))
                else
                    stringResource(
                        R.string.guide_erased,
                        applied.eliminations
                            .map { it.digit }
                            .distinct()
                            .sorted()
                            .joinToString(stringResource(R.string.separator)),
                    )
            Notice(result, Tone.Hint)
        }
        game.auto -> Notice(stringResource(R.string.auto_running))
        game.tool == Tool.Pencil -> Notice(stringResource(R.string.note_add))
        game.tool == Tool.Eraser -> Notice(stringResource(R.string.note_remove))
        board.grid != board.givens || board.excluded.any { it != 0 } || board.manual.isNotEmpty() ->
            Notice(stringResource(R.string.guide_continue))
        game.custom == null && game.level == null ->
            Notice(stringResource(R.string.guide_challenge))
        else ->
            Notice(
                stringResource(
                    R.string.guide_play,
                    game.level?.title ?: stringResource(R.string.custom),
                    game.givenCount,
                )
            )
    }
}

@Composable
fun MessagePanel(game: GameViewModel) {
    val board = game.board ?: return
    val hint = game.pending?.finding
    val current = notice(game, board)
    val ink = colors.noticeInk(current.tone)
    // Keep pause and take-over in place across both phases. Only the detail
    // scrolls; the marker and status edge remain fixed.
    val frame = if (game.auto) Modifier.height(152.dp) else Modifier.heightIn(min = 52.dp)
    val detail =
        if (game.auto) key(hint, game.lastStep) { Modifier.verticalScroll(rememberScrollState()) }
        else Modifier
    Surface(
        color = ink.background,
        contentColor = ink.foreground,
        shape = MaterialTheme.shapes.medium,
        modifier =
            Modifier.fillMaxWidth().then(frame).semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            Modifier.drawBehind { drawRect(ink.foreground, size = Size(3.dp.toPx(), size.height)) }
                .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Text(
                "»",
                Modifier.clearAndSetSemantics {},
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.width(6.dp))
            Column(
                Modifier.weight(1f).then(detail),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (game.paused)
                    Text(
                        stringResource(R.string.auto_paused),
                        style = MaterialTheme.typography.titleSmall,
                    )
                if (hint != null)
                    Text(techniqueName(hint.technique), style = MaterialTheme.typography.titleSmall)
                Text(current.text, fontSize = 14.sp, lineHeight = 20.sp)
                if (game.choices.isNotEmpty()) HintChoices(game)
                if (hint != null) HintDetail(hint, game.auto)
                if (!game.working) Report(game.feedback)
            }
        }
    }
}

/** Render the list from the current snapshot. Changing the board invalidates all its choices. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HintChoices(game: GameViewModel) {
    FlowRow(
        Modifier.fillMaxWidth().heightIn(max = 168.dp).verticalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (item in game.choices) {
            TextButton(
                { game.pickHint(item) },
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.textButtonColors(containerColor = colors.surface),
            ) {
                Text(techniqueName(item.finding.technique))
            }
        }
        TextButton(game::cancelChoices) { Text(stringResource(R.string.collapse_choices)) }
    }
}

@Composable
private fun HintDetail(hint: Finding, automatic: Boolean) {
    val r = LocalContext.current.resources
    if (hint.technique == "advanced") return
    if (automatic) {
        Text(
            stringResource(
                when {
                    hint.technique == "fix" -> R.string.auto_fix
                    hint.fill != null -> R.string.auto_fill
                    else -> R.string.auto_erase
                }
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
    } else {
        Text(
            stringResource(
                when {
                    hint.technique == "fix" -> R.string.guide_confirm_fix
                    hint.fill != null -> R.string.guide_confirm_fill
                    else -> R.string.guide_confirm_erase
                }
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    if (hint.fill != null && !automatic) return
    if (hint.eliminations.size <= 3 || automatic) {
        Text(r.action(hint), fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp)
        return
    }
    var expanded by remember(hint) { mutableStateOf(false) }
    TextButton({ expanded = true }) {
        Text(stringResource(R.string.guide_more, hint.eliminations.size))
    }
    if (expanded)
        AlertDialog(
            onDismissRequest = { expanded = false },
            title = { Text(techniqueName(hint.technique)) },
            text = { Text(r.action(hint), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = {
                TextButton({ expanded = false }) { Text(stringResource(R.string.close)) }
            },
        )
}

@Composable
private fun Report(feedback: Feedback) {
    val r = LocalContext.current.resources
    if (feedback.differences.isNotEmpty()) {
        val coords =
            feedback.differences.take(6).joinToString(stringResource(R.string.separator)) {
                r.coordinate(it)
            }
        Text(
            stringResource(R.string.guide_multiple, coords, feedback.differences.size),
            fontSize = 14.sp,
            lineHeight = 20.sp,
        )
    }
    feedback.report?.let { report ->
        val hardest = report.hardest
        Text(
            when {
                !report.solved -> stringResource(R.string.guide_partial, report.steps)
                hardest == null -> stringResource(R.string.full_grid)
                else ->
                    stringResource(
                        R.string.guide_rating,
                        report.steps,
                        report.peak / 10.0,
                        report.sum / 10.0,
                        techniqueName(hardest),
                    )
            },
            fontSize = 14.sp,
            lineHeight = 20.sp,
        )
    }
    feedback.durationMs?.let {
        Text(
            stringResource(R.string.guide_performance, it),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}
