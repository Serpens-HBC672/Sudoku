package io.github.serpenshbc672.sudoku

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.serpenshbc672.engine.*

/**
 * Screen state selects a message. Technique prose and drawing are separate consumers of Finding.
 */
@Composable
fun MessagePanel(game: GameViewModel) {
    val board = game.board ?: return
    val r = LocalContext.current.resources
    val lobby = game.lobby && !game.creating
    val error = game.message
    val conflicts = !lobby && game.solution == null && board.conflicts.isNotEmpty()
    val hint = game.pending?.finding
    val applied = game.lastStep
    val filled = board.grid.count { it != '0' }
    val text =
        when {
            error != null -> stringResource(error)
            game.working -> stringResource(R.string.calculating)
            lobby && game.canResume -> stringResource(R.string.guide_resume, 81 - filled)
            lobby -> stringResource(R.string.guide_lobby)
            game.solution != null -> stringResource(R.string.answer_mode)
            conflicts -> stringResource(engineMessage("conflict"))
            hint != null -> r.explain(hint)
            game.creating && game.validated -> stringResource(R.string.guide_valid, filled)
            game.creating -> stringResource(R.string.guide_draft, filled)
            board.complete ->
                if (game.seconds > 0) stringResource(R.string.guide_win, game.timeLabel())
                else stringResource(R.string.win)
            applied != null ->
                stringResource(
                    R.string.guide_applied,
                    techniqueName(applied.technique),
                    r.action(applied),
                )
            game.auto ->
                if (game.paused) stringResource(R.string.auto_paused)
                else stringResource(R.string.auto_running)
            game.tool == Tool.Pencil -> stringResource(R.string.note_add)
            game.tool == Tool.Eraser -> stringResource(R.string.note_remove)
            else ->
                stringResource(
                    R.string.guide_play,
                    game.level?.title
                        ?: if (game.custom == null) stringResource(R.string.create)
                        else stringResource(R.string.custom),
                    board.givens.count { it != '0' },
                )
        }
    // Keep pause and take-over in place as the explanation alternates with the result.
    val frame = if (game.auto) Modifier.height(136.dp) else Modifier.heightIn(min = 52.dp)
    val detail =
        if (game.auto) key(hint, applied) { Modifier.verticalScroll(rememberScrollState()) }
        else Modifier
    Surface(
        color =
            if (error != null || conflicts) colors.errorContainer else colors.secondaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier =
            Modifier.fillMaxWidth().then(frame).semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(
            detail.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (hint != null)
                Text(
                    techniqueName(hint.technique),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.secondary,
                )
            Text(text, fontSize = 14.sp, lineHeight = 20.sp, color = colors.onSurface)
            if (hint != null && hint.eliminations.isNotEmpty()) {
                var expanded by remember(hint) { mutableStateOf(false) }
                if (hint.eliminations.size <= 4)
                    Text(r.action(hint), color = colors.error, fontSize = 14.sp)
                else
                    TextButton({ expanded = true }) {
                        Text(stringResource(R.string.guide_more, hint.eliminations.size))
                    }
                if (expanded)
                    AlertDialog(
                        onDismissRequest = { expanded = false },
                        title = { Text(techniqueName(hint.technique)) },
                        text = {
                            Text(r.action(hint), Modifier.verticalScroll(rememberScrollState()))
                        },
                        confirmButton = {
                            TextButton({ expanded = false }) {
                                Text(stringResource(R.string.close))
                            }
                        },
                    )
            }
            if (game.differences.isNotEmpty())
                Text(
                    stringResource(
                        R.string.guide_multiple,
                        game.differences
                            .take(6)
                            .joinToString(
                                r.getString(R.string.separator),
                                transform = ::coordinate,
                            ),
                        game.differences.size,
                    )
                )
            game.assessment?.let { report ->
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
            game.durationMs?.let {
                Text(
                    stringResource(R.string.guide_performance, it),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}
