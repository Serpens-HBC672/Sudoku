package io.github.serpenshbc672.sudoku

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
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
    val note =
        when {
            game.message.isNotBlank() -> game.message
            game.solution != null -> "正在查看原题答案，做题进度已保留。"
            board.conflicts.isNotEmpty() -> "同一行、列或宫有重复数字，请检查红色标记。"
            game.pending != null -> game.pending!!.finding.explanation()
            board.complete && !game.creating ->
                "全部正确！用时 %02d:%02d".format(game.seconds / 60, game.seconds % 60)
            game.tool == Tool.Pencil -> "笔记模式 · 选择格子和数字，恢复已删除的候选数。"
            game.tool == Tool.Eraser -> "橡皮模式 · 选择格子和数字，删除单个候选数。"
            else -> ""
        }
    if (note.isNotEmpty()) {
        val warning =
            game.solution == null &&
                (board.conflicts.isNotEmpty() || game.message.isNotEmpty() && !game.validated)
        Surface(
            color = if (warning) colors.errorContainer else colors.secondaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                note,
                Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                fontSize = 14.sp,
                color = colors.onSurface,
            )
        }
    }
    Actions(game, editing)
    if (!game.auto && game.solution == null) {
        Toolbar(game, editing)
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
        Action("清除这一格", Modifier.fillMaxWidth(), enabled = canType) { game.input(0) }
        StringPanel(game)
    }
}

@Composable
private fun Actions(game: GameViewModel, editing: Boolean) {
    var challenge by remember { mutableStateOf(false) }
    val board = game.board ?: return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        when {
            game.creating -> {
                Action("校验", Modifier.weight(1f), editing, primary = true, game::validate)
                Action("清空", Modifier.weight(1f), editing, onClick = game::clearDraft)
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
    if (game.creating && game.validated) {
        Action("挑战这道自己出的题", Modifier.fillMaxWidth(), editing, primary = true) { challenge = true }
    }
    if (challenge) Confirm("开始挑战？", "当前做题进度会被替换，自建题面将保留。", { challenge = false }, game::challenge)
}

@Composable
private fun Toolbar(game: GameViewModel, editing: Boolean) {
    var confirm by remember { mutableStateOf(false) }
    val history = game.timeline ?: return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Action(
            "撤销",
            Modifier.weight(1f),
            editing && history.past.isNotEmpty(),
            onClick = game::undo,
        )
        Action(
            "重做",
            Modifier.weight(1f),
            editing && history.future.isNotEmpty(),
            onClick = game::redo,
        )
        if (!game.creating) {
            Action("重置", Modifier.weight(1f), editing) { confirm = true }
            Action("笔记", Modifier.weight(1f), editing, game.tool == Tool.Pencil) {
                game.toggleTool(Tool.Pencil)
            }
            Action("橡皮", Modifier.weight(1f), editing, game.tool == Tool.Eraser) {
                game.toggleTool(Tool.Eraser)
            }
            Action("候选数", Modifier.weight(1.3f), editing, game.candidates, game::toggleCandidates)
        }
    }
    if (confirm) Confirm("重置本题？", "将清除填数、笔记和撤销记录。", { confirm = false }, game::reset)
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
            Modifier.heightIn(min = 42.dp).padding(vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text, fontWeight = FontWeight.Medium, fontSize = 14.sp)
        }
    }
}

@Composable
private fun StringPanel(game: GameViewModel) {
    val grid = game.board!!.grid.chunked(9).joinToString("\n")
    var input by rememberSaveable { mutableStateOf("") }
    var copied by remember { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current
    val text = if (game.creating) input else grid
    Section(if (game.creating) "导入或导出题面" else "当前盘面") {
        if (game.creating) {
            OutlinedTextField(
                input,
                { if (it.length <= 512) input = it },
                Modifier.fillMaxWidth(),
                placeholder = { Text("粘贴 81 位字符串，用 0 或 . 表示空格") },
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
                minLines = 2,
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (game.creating) {
                Action(
                    "导入盘面",
                    Modifier.weight(1f),
                    !game.busy && input.isNotBlank(),
                    primary = true,
                ) {
                    game.importDraft(input)
                }
                Action("导出题面", Modifier.weight(1f)) { input = grid }
            }
            Action(if (copied == text) "已复制" else "复制", Modifier.weight(1f), text.isNotBlank()) {
                clipboard.setText(AnnotatedString(text))
                copied = text
            }
        }
    }
}
