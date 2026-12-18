package io.github.serpenshbc672.sudoku

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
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
    val scroll = key(game.screen, game.lobby) { rememberScrollState() }
    BoxWithConstraints(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 6.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        val playing = game.screen == Screen.Play && !game.lobby
        val showGrid = playing || game.creating
        val wide = maxWidth >= 600.dp && maxWidth > maxHeight && showGrid
        val spacing = Arrangement.spacedBy(if (wide) 4.dp else 8.dp)
        val puzzle =
            @Composable {
                BoardView(
                    board,
                    game.selected,
                    game.pending?.finding,
                    game.solution,
                    playing && (game.candidates || game.auto),
                    game::select,
                )
            }
        val panel =
            @Composable {
                if (game.creating) {
                    Text(
                        "点选格子，再按数字键填入已知数。也可以粘贴题面。",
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
                Box(Modifier.width(side).align(Alignment.CenterVertically)) { puzzle() }
                Column(
                    Modifier.weight(1f).verticalScroll(scroll).padding(vertical = 6.dp),
                    verticalArrangement = spacing,
                ) {
                    Header(game)
                    panel()
                    Controls(game)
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
                    !showGrid -> Lobby(game)
                    else -> {
                        panel()
                        puzzle()
                        Controls(game)
                    }
                }
            }
        }
    }
    if (game.choices.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = game::cancelChoices,
            title = { Text("可用技巧") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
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
    var confirmation by remember { mutableStateOf(false) }
    val enabled = !game.busy && !game.auto && game.solution == null
    if (!game.lobby) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Level.entries.forEach { level ->
                Chip(level.title, game.nextLevel == level, enabled) { game.selectLevel(level) }
            }
            Spacer(Modifier.weight(1f))
            Action("生成新题", Modifier.widthIn(min = 86.dp), enabled) { confirmation = true }
        }
    } else {
        Level.entries.forEach { level ->
            val chosen = game.nextLevel == level
            Surface(
                onClick = { game.selectLevel(level) },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().semantics { selected = chosen },
                shape = RoundedCornerShape(12.dp),
                color = if (chosen) colors.primaryContainer else colors.background,
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp).heightIn(min = 60.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        level.title,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        when (level) {
                            Level.Easy -> "已知数较多"
                            Level.Medium -> "适合日常练习"
                            Level.Hard -> "已知数较少"
                        },
                        color = colors.onSurfaceVariant,
                        fontSize = 14.sp,
                    )
                    RadioButton(chosen, null, Modifier.padding(start = 12.dp))
                }
            }
        }
        Action(if (game.busy) "生成中…" else "生成新题", Modifier.fillMaxWidth(), enabled, true) {
            if (game.canResume) confirmation = true else game.generate()
        }
    }
    if (confirmation) {
        Confirm("生成${game.nextLevel.title}新题？", "这会替换当前做题进度。", { confirmation = false }) {
            game.generate()
        }
    }
}

@Composable
private fun Lobby(game: GameViewModel) {
    Spacer(Modifier.height(12.dp))
    if (game.canResume) {
        Section("上次的题目") {
            val board = game.timeline!!.now
            Text(
                "${game.level?.title ?: "自建"} · 剩余 ${board.grid.count { it == '0' }} 格",
                color = colors.onSurfaceVariant,
            )
            Action("继续上局", Modifier.fillMaxWidth(), !game.busy, true, game::resumeGame)
        }
    }
    Section("选择新题难度") {
        Text("生成后可自由练习，点「开始挑战」才会计时。", color = colors.onSurfaceVariant)
        Difficulty(game)
    }
    Action("自建或导入题面", Modifier.fillMaxWidth(), !game.busy) { game.navigate(Screen.Create) }
    if (game.message.isNotBlank()) Text(game.message, color = colors.error)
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
