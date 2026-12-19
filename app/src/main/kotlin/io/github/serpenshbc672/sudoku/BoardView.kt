package io.github.serpenshbc672.sudoku

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import io.github.serpenshbc672.engine.Board
import io.github.serpenshbc672.engine.Finding

@Composable
fun BoardView(
    board: Board,
    selectedCell: Int?,
    hint: Finding?,
    solution: String?,
    showCandidates: Boolean,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
) {
    val conflictLabel = stringResource(R.string.cell_conflict)
    val palette = MaterialTheme.colorScheme
    val grid = solution ?: board.grid
    val selected = selectedCell?.takeIf { solution == null }
    val showMasks = solution == null && (showCandidates || hint?.eliminations?.isNotEmpty() == true)
    val marks = remember(hint) { Highlights(hint) }
    val activeDigit = selected?.let { grid[it].digitToInt() }
    val visibleMasks =
        remember(board, showMasks) { IntArray(81) { board.visibleMask(it, showMasks) } }
    val coordinatePattern = stringResource(R.string.cell_coordinates)
    val coordinates =
        remember(coordinatePattern) {
            Array(81) { coordinatePattern.format(it / 9 + 1, it % 9 + 1) }
        }
    val digits = remember { Array(10) { it.toString() } }
    val focusMask = activeDigit?.takeIf { it != 0 }?.let { 1 shl (it - 1) } ?: 0
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER } }
    val type = remember { Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }
    Box(Modifier.fillMaxWidth().aspectRatio(1f).background(palette.surfaceContainerLowest)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width / 9
            fun label(digit: Char, color: Color, x: Float, y: Float, small: Boolean) {
                paint.typeface = if (small) Typeface.MONOSPACE else type
                paint.textSize = w * if (small) 0.29f else 0.70f
                paint.color = color.toArgb()
                val baseline = y - (paint.ascent() + paint.descent()) / 2
                drawContext.canvas.nativeCanvas.drawText(
                    digits[digit.digitToInt()],
                    x,
                    baseline,
                    paint,
                )
            }
            for (i in grid.indices) {
                val x = i % 9 * w
                val y = i / 9 * w
                val d = grid[i]
                val same = selected != null && d != '0' && d == grid[selected]
                val peer =
                    selected != null &&
                        (i / 9 == selected / 9 ||
                            i % 9 == selected % 9 ||
                            (i / 27 == selected / 27 && i % 9 / 3 == selected % 9 / 3))
                val invalid = solution == null && i in board.conflicts
                val hintCell = marks.pattern[i]
                val bg =
                    when {
                        invalid -> palette.errorContainer
                        hintCell -> palette.secondaryContainer
                        marks.source[i] -> palette.secondary.copy(alpha = .085f)
                        selected == i -> palette.primaryContainer
                        same -> palette.primary.copy(alpha = 0.15f)
                        peer -> palette.secondary.copy(alpha = 0.065f)
                        else -> Color.Transparent
                    }
                drawRect(bg, Offset(x, y), Size(w, w))
                if (hintCell) {
                    val inset = 1.6.dp.toPx()
                    drawRect(
                        palette.secondary,
                        Offset(x + inset, y + inset),
                        Size(w - inset * 2, w - inset * 2),
                        style = Stroke(1.8.dp.toPx()),
                    )
                }
                if (invalid) {
                    drawLine(
                        palette.error,
                        Offset(x + .24f * w, y + .87f * w),
                        Offset(x + .76f * w, y + .87f * w),
                        2.dp.toPx(),
                    )
                }
                if (d != '0') {
                    val ink =
                        when {
                            invalid -> palette.error
                            board.givens[i] != '0' -> palette.onSurface
                            solution != null -> palette.secondary
                            else -> palette.primary
                        }
                    label(d, ink, x + w / 2, y + w / 2, false)
                } else if (showMasks || board.manual.isNotEmpty()) {
                    val manual = board.manual.getOrElse(i) { 0 }
                    val visible = visibleMasks[i]
                    for (k in 0..8) {
                        if (visible and (1 shl k) == 0) continue
                        val cx = x + (k % 3 + 0.5f) * w / 3
                        val cy = y + (k / 3 + 0.5f) * w / 3
                        val flag = 1 shl k
                        val conflict = board.masks[i] and flag == 0
                        val removed = marks.remove[i] and flag != 0
                        val proof = marks.keep[i] and flag != 0
                        val sameCandidate = focusMask and flag != 0
                        val ink =
                            when {
                                conflict -> palette.error
                                removed -> palette.onError
                                proof -> palette.onSecondary
                                sameCandidate -> palette.onPrimary
                                manual and flag != 0 -> palette.primary
                                else -> palette.onSurfaceVariant
                            }
                        val center = Offset(cx, cy)
                        when {
                            conflict ->
                                drawLine(
                                    ink,
                                    Offset(cx - w * .1f, cy + w * .13f),
                                    Offset(cx + w * .1f, cy + w * .13f),
                                    1.dp.toPx(),
                                )
                            removed ->
                                drawRect(
                                    palette.error,
                                    Offset(cx - w * .15f, cy - w * .15f),
                                    Size(w * .30f, w * .30f),
                                )
                            proof -> drawCircle(palette.secondary, w * .153f, center)
                            sameCandidate -> drawCircle(palette.primary, w * .153f, center)
                        }
                        label('1' + k, ink, cx, cy, true)
                        if (removed)
                            drawLine(
                                ink,
                                Offset(cx - w * .13f, cy + w * .1f),
                                Offset(cx + w * .13f, cy - w * .1f),
                                1.2.dp.toPx(),
                            )
                    }
                }
            }
            for (i in 0..9) {
                val major = i % 3 == 0
                val stroke = if (major) 1.8.dp.toPx() else 0.7.dp.toPx()
                val ink = if (major) palette.onSurface else palette.outline
                drawLine(ink, Offset(i * w, 0f), Offset(i * w, size.height), stroke)
                drawLine(ink, Offset(0f, i * w), Offset(size.width, i * w), stroke)
            }
            if (selected != null) {
                val inset = 1.4.dp.toPx()
                drawRect(
                    palette.primary,
                    Offset(selected % 9 * w + inset, selected / 9 * w + inset),
                    Size(w - inset * 2, w - inset * 2),
                    style = Stroke(2.dp.toPx()),
                )
            }
        }
        // Each cell is independently focusable by keyboard and TalkBack.
        Column(Modifier.fillMaxSize().semantics { collectionInfo = CollectionInfo(9, 9) }) {
            repeat(9) { row ->
                Row(Modifier.weight(1f)) {
                    repeat(9) { col ->
                        val i = 9 * row + col
                        val value =
                            when {
                                grid[i] == '0' -> stringResource(R.string.cell_empty)
                                board.givens[i] != '0' ->
                                    stringResource(R.string.cell_given, grid[i])
                                else -> stringResource(R.string.cell_digit, grid[i])
                            }
                        val visible = visibleMasks[i]
                        val cue =
                            when {
                                grid[i] != '0' || solution != null -> null
                                visible and board.masks[i].inv() != 0 ->
                                    stringResource(
                                        R.string.manual_conflict,
                                        maskDigits(visible and board.masks[i].inv()),
                                    )
                                marks.remove[i] != 0 ->
                                    stringResource(R.string.to_delete, maskDigits(marks.remove[i]))
                                marks.keep[i] and visible != 0 ->
                                    stringResource(
                                        R.string.to_keep,
                                        maskDigits(marks.keep[i] and visible),
                                    )
                                visible and focusMask != 0 ->
                                    stringResource(R.string.same_candidate, activeDigit!!)
                                else -> null
                            }
                        Box(
                            Modifier.weight(1f)
                                .fillMaxHeight()
                                .semantics {
                                    contentDescription = "${coordinates[i]} $value"
                                    if (solution == null && i in board.conflicts)
                                        error(conflictLabel)
                                    if (cue != null) stateDescription = cue
                                    this.selected = i == selected
                                    collectionItemInfo = CollectionItemInfo(row, 1, col, 1)
                                }
                                .clickable(enabled = enabled && solution == null) { onSelect(i) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun maskDigits(mask: Int) =
    (1..9)
        .filter { mask and (1 shl (it - 1)) != 0 }
        .joinToString(stringResource(R.string.separator))
