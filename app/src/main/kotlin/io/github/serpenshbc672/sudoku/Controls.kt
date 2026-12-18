package io.github.serpenshbc672.sudoku

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Controls(game: GameViewModel) {
    val board = game.board ?: return
    val selected = game.selected
    val editing = !game.busy && !game.auto && game.solution == null
    val canType = editing && selected != null && board.givens[selected] == '0'
    Status(game)
    if (!game.creating && game.solution == null) TimerRow(game)
    Actions(game, editing)
    if (!game.auto && game.solution == null) {
        Toolbar(game, editing)
        NumberPad(game, canType)
        StringPanel(game)
    }
}

@Composable
private fun Status(game: GameViewModel) {
    val board = game.board ?: return
    val note =
        when {
            game.message.isNotBlank() -> game.message
            game.solution != null -> "正在查看原题答案，做题进度已保留。"
            board.conflicts.isNotEmpty() -> "同一行、列或宫有重复数字，请检查红色标记。"
            game.pending != null -> game.pending!!.finding.explanation()
            game.creating && game.validated -> "校验通过，题目有且只有一个解。"
            game.creating -> "已填 ${board.grid.count { it != '0' }} 格 · 完成后点「校验」检查唯一解。"
            board.complete -> if (game.seconds > 0) "全部正确！用时 ${game.timeLabel()}" else "全部正确！"
            game.auto -> "正在自动推理，可随时暂停并接手。"

            game.tool == Tool.Pencil -> "笔记模式 · 选择格子和数字，恢复已删除的候选数。"
            game.tool == Tool.Eraser -> "橡皮模式 · 选择格子和数字，删除单个候选数。"
            else ->
                "本题 · ${game.level?.title ?: "自建"} · 已知 ${board.givens.count { it != '0' }} 格。点选格子后填数。"
        }

    val warning =
        game.solution == null &&
            (board.conflicts.isNotEmpty() || game.message.isNotEmpty() && !game.validated)
    Surface(
        color = if (warning) colors.errorContainer else colors.secondaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier =
            Modifier.fillMaxWidth().heightIn(min = 52.dp).semantics {
                liveRegion = LiveRegionMode.Polite
            },
    ) {
        Text(
            note,
            Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            fontSize = 14.sp,
            color = colors.onSurface,
        )
    }
}

private fun GameViewModel.timeLabel() = "%02d:%02d".format(seconds / 60, seconds % 60)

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
            TextButton(game::startTimer, enabled = !game.busy && !game.auto) {
                Text(if (game.seconds == 0L) "开始挑战" else "继续计时")
            }
        }
        Spacer(Modifier.weight(1f))
        ToolIcon(Glyph.Pencil, !game.busy && !game.auto, game.tool == Tool.Pencil) {
            game.toggleTool(Tool.Pencil)
        }
        ToolIcon(Glyph.Eraser, !game.busy && !game.auto, game.tool == Tool.Eraser) {
            game.toggleTool(Tool.Eraser)
        }
        Chip("候选数", game.candidates || game.auto, !game.busy && !game.auto, game::toggleCandidates)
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
                Action("校验", Modifier.weight(1f), editing, primary = true, game::validate)
                Action("清空盘面", Modifier.weight(1f), editing && board.grid.any { it != '0' }) {
                    clear = true
                }
            }
            game.auto ->
                Action("暂停并接手", Modifier.weight(1f), primary = true, onClick = game::stopAuto)
            game.solution != null ->
                Action("返回做题", Modifier.weight(1f), primary = true, onClick = game::toggleSolution)
            else -> {
                val label =
                    when {
                        game.pending == null -> "提示"
                        game.pending!!.finding.fill != null -> "揭晓数字"
                        else -> "应用排除"
                    }
                Action(
                    label,
                    Modifier.weight(1f),
                    editing && !board.complete,
                    primary = true,
                    game::hint,
                )
                Action(
                    "自动推理",
                    Modifier.weight(1f),
                    editing && !board.complete,
                    onClick = game::startAuto,
                )
                Action("查看答案", Modifier.weight(1f), editing, onClick = game::toggleSolution)
            }
        }
    }
    if (clear) Confirm("清空自建盘面？", "将清除盘面和编辑历史，字符串框的内容会保留。", { clear = false }, game::clearDraft)
    if (game.creating && game.validated) {
        Action("挑战这道自己出的题", Modifier.fillMaxWidth(), editing, primary = true) { challenge = true }
    }
    if (challenge) Confirm("开始挑战？", "当前做题进度会被替换，自建题面将保留。", { challenge = false }, game::challenge)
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
                    history.now.grid != history.now.givens || history.now.excluded.any { it != 0 }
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
    if (confirm) Confirm("重置本题？", "仅保留已知数，可以撤销。", { confirm = false }, game::reset)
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
private fun StringPanel(game: GameViewModel) {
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
    Section(if (game.creating) "题面字符串" else "当前盘面") {
        if (game.creating) {
            OutlinedTextField(
                input,
                game::editText,
                Modifier.fillMaxWidth(),
                placeholder = { Text("粘贴 81 位字符串，用 0 或 . 表示空格") },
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
                Action("字符串→盘面", Modifier.weight(1f), !game.busy && input.isNotBlank(), true) {
                    focus.clearFocus()
                    game.importDraft(input)
                }
                Action("盘面→字符串", Modifier.weight(1f), !game.busy) { game.exportDraft() }
            }
            ToolIcon(Glyph.Copy, text.isNotBlank()) {
                clipboard.setText(AnnotatedString(text))
                copied = true
            }
            if (game.creating) ToolIcon(Glyph.Close, input.isNotEmpty()) { game.editText("") }
            if (!game.creating && copied) Text("已复制")
        }
        if (game.creating && copied) Text("已复制")
    }
}
