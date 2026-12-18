package io.github.serpenshbc672.sudoku

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.serpenshbc672.engine.Level
import kotlinx.coroutines.delay

@Composable
fun SudokuScreen(game: GameViewModel) {
    val board = game.board
    if (board == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (game.busy) CircularProgressIndicator()
            else
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(game.message)
                    TextButton(onClick = game::open) { Text("重试") }
                }
        }
        return
    }
    LaunchedEffect(game.auto, game.pending, game.busy) {
        if (game.auto && !game.busy) {
            delay(if (game.pending == null) 300 else 1400)
            game.hint()
        }
    }
    val scroll = key(game.screen) { rememberScrollState() }
    BoxWithConstraints(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 14.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        val wide = maxWidth >= 700.dp && maxWidth > maxHeight
        val max = if (wide && game.screen != Screen.Settings) 980.dp else 510.dp
        Column(
            Modifier.widthIn(max = max)
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Header(game)
            if (game.screen == Screen.Settings) {
                Settings(game)
                return@Column
            }
            val puzzle =
                @Composable {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (game.creating) {
                            Text(
                                "填入已知数，或导入 81 位题面。校验通过后即可挑战。",
                                color = colors.onSurfaceVariant,
                                fontSize = 13.sp,
                            )
                        } else Difficulty(game)
                        BoardView(
                            board,
                            game.selected,
                            game.pending?.finding,
                            game.solution,
                            !game.creating && (game.candidates || game.auto),
                            game::select,
                        )
                    }
                }
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Box(Modifier.weight(1f)) { puzzle() }
                    Column(
                        Modifier.weight(1f).padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Controls(game)
                    }
                }
            } else {
                puzzle()
                Controls(game)
            }
        }
    }
    if (game.choices.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = game::cancelChoices,
            title = { Text("可用技巧") },
            text = {
                Column {
                    game.choices.forEach { item ->
                        TextButton({ game.choose(item) }, Modifier.fillMaxWidth()) {
                            Text(techniqueName(item.finding.technique))
                        }
                    }
                }
            },
            confirmButton = { TextButton(game::cancelChoices) { Text("取消") } },
        )
    }
}

@Composable
private fun Header(game: GameViewModel) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                "SUDOKU · 经典规则",
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                color = colors.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
            )
            Text("数独", fontSize = 29.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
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
    var confirmation by remember { mutableStateOf<Level?>(null) }
    val enabled = !game.busy && !game.auto
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Level.entries.forEach { level ->
            Chip(level.title, game.level == level, enabled) { confirmation = level }
        }
        if (game.level == null) Text("自建", color = colors.primary, fontSize = 12.sp)
        IconButton({ confirmation = game.level ?: Level.Easy }, enabled = enabled) {
            Icon(Icons.Default.Refresh, contentDescription = "再来一局", tint = colors.onSurfaceVariant)
        }
        Spacer(Modifier.weight(1f))
        Text(
            "%02d:%02d".format(game.seconds / 60, game.seconds % 60),
            fontFamily = FontFamily.Monospace,
            color = colors.onSurfaceVariant,
            fontSize = 15.sp,
        )
    }
    confirmation?.let { difficulty ->
        Confirm("开始${difficulty.title}新题？", "当前做题进度会被替换。", { confirmation = null }) {
            game.generate(difficulty)
        }
    }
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
                Text("确定")
            }
        },
        dismissButton = { TextButton(dismiss) { Text("取消") } },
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
                .defaultMinSize(minWidth = 48.dp, minHeight = 38.dp),
    ) {
        Box(
            Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}
