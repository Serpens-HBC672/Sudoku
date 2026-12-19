package io.github.serpenshbc672.sudoku

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

enum class Glyph(val labelId: Int) {
    Undo(R.string.undo),
    Forward(R.string.forward),
    Reset(R.string.reset),
    Pencil(R.string.pencil),
    Eraser(R.string.eraser),
    Clear(R.string.clear_cell),
    Copy(R.string.copy),
    Close(R.string.clear_text),
    Help(R.string.help),
    Grip(R.string.drag),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolIcon(
    glyph: Glyph,
    enabled: Boolean = true,
    active: Boolean = false,
    label: String = stringResource(glyph.labelId),
    onClick: () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        IconButton(
            onClick,
            Modifier.size(48.dp).semantics {
                contentDescription = label
                if (glyph == Glyph.Pencil || glyph == Glyph.Eraser) selected = active
            },
            enabled,
            colors =
                IconButtonDefaults.iconButtonColors(
                    containerColor = if (active) colors.primary else Color.Transparent,
                    contentColor = if (active) colors.onPrimary else colors.onSurface,
                    disabledContentColor = colors.onSurfaceVariant,
                    disabledContainerColor = colors.background,
                ),
        ) {
            Symbol(glyph)
        }
    }
}

@Composable
fun Symbol(glyph: Glyph) {
    val ink = LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        val pen = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun line(x: Float, y: Float, x2: Float, y2: Float) =
            drawLine(ink, Offset(x, y), Offset(x2, y2), 2f, StrokeCap.Round)
        scale(size.width / 24f, size.height / 24f, Offset.Zero) {
            when (glyph) {
                Glyph.Undo,
                Glyph.Forward ->
                    scale(if (glyph == Glyph.Forward) -1f else 1f, 1f, Offset(12f, 12f)) {
                        drawPath(
                            Path().apply {
                                moveTo(9f, 4f)
                                lineTo(3f, 10f)
                                lineTo(9f, 16f)
                                moveTo(3f, 10f)
                                lineTo(13f, 10f)
                                cubicTo(19f, 10f, 21f, 14f, 21f, 19f)
                            },
                            ink,
                            style = pen,
                        )
                    }
                Glyph.Reset -> {
                    drawArc(ink, -135f, 280f, false, Offset(4f, 4f), Size(16f, 16f), style = pen)
                    line(5f, 2f, 5f, 8f)
                    line(5f, 8f, 11f, 8f)
                }
                Glyph.Pencil -> {
                    drawPath(
                        Path().apply {
                            moveTo(3f, 21f)
                            lineTo(4f, 16f)
                            lineTo(17f, 3f)
                            lineTo(21f, 7f)
                            lineTo(8f, 20f)
                            close()
                        },
                        ink,
                        style = pen,
                    )
                    line(14f, 6f, 18f, 10f)
                }
                Glyph.Eraser -> {
                    drawPath(
                        Path().apply {
                            moveTo(8f, 20f)
                            lineTo(2f, 14f)
                            lineTo(13f, 3f)
                            lineTo(21f, 11f)
                            lineTo(12f, 20f)
                            close()
                        },
                        ink,
                        style = pen,
                    )
                    line(7f, 9f, 15f, 17f)
                    line(10f, 20f, 22f, 20f)
                }
                Glyph.Clear -> {
                    drawPath(
                        Path().apply {
                            moveTo(2f, 12f)
                            lineTo(8f, 5f)
                            lineTo(22f, 5f)
                            lineTo(22f, 19f)
                            lineTo(8f, 19f)
                            close()
                        },
                        ink,
                        style = pen,
                    )
                    line(11f, 9f, 17f, 15f)
                    line(17f, 9f, 11f, 15f)
                }
                Glyph.Close -> {
                    line(6f, 6f, 18f, 18f)
                    line(6f, 18f, 18f, 6f)
                }
                Glyph.Copy -> {
                    drawRoundRect(
                        ink,
                        Offset(8f, 8f),
                        Size(13f, 13f),
                        CornerRadius(2f),
                        style = pen,
                    )
                    drawPath(
                        Path().apply {
                            moveTo(4f, 16f)
                            lineTo(3f, 16f)
                            lineTo(3f, 3f)
                            lineTo(16f, 3f)
                            lineTo(16f, 4f)
                        },
                        ink,
                        style = pen,
                    )
                }
                Glyph.Help -> {
                    drawCircle(ink, 9f, Offset(12f, 12f), style = pen)
                    drawPath(
                        Path().apply {
                            moveTo(9.5f, 9f)
                            cubicTo(10f, 5.5f, 15f, 6f, 15f, 9f)
                            cubicTo(15f, 11f, 12f, 11f, 12f, 13f)
                        },
                        ink,
                        style = pen,
                    )
                    drawCircle(ink, 1.15f, Offset(12f, 16.7f))
                }
                Glyph.Grip ->
                    for (x in listOf(9f, 15f)) for (y in listOf(6f, 12f, 18f)) drawCircle(
                        ink,
                        1.65f,
                        Offset(x, y),
                    )
            }
        }
    }
}
