package io.github.serpenshbc672.sudoku

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Settings(game: GameViewModel) {
    var sorting by remember { mutableStateOf(false) }
    Section("外观") {
        Setting("主题", "跟随系统会随设备的明暗设置切换。浅色和深色会固定使用所选配色，同时调整棋盘、数字、候选数和提示。") {
            Row {
                ThemeChoice.entries.forEach { theme ->
                    Chip(theme.title, game.theme == theme) { game.setAppearance(theme) }
                }
            }
        }
    }
    Section("提示与自动推理") {
        Setting("列出全部可用技巧", "开启后，手动提示会列出当前能用的技巧，由你选择一项预览。关闭时只展示排序最靠前的一项。自动推理始终按顺序寻找第一项，无匹配时停止。") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("列出全部可用技巧", Modifier.weight(1f), fontSize = 15.sp)
                Switch(
                    checked = game.listHints,
                    onCheckedChange = { game.toggleList() },
                    modifier = Modifier.semantics { contentDescription = "列出全部可用技巧" },
                )
            }
        }
        HorizontalDivider()
        Setting(
            "技巧顺序",
            "拖动右侧六点手柄调整优先级，越靠上越先尝试。也可以点手柄指定位置。顺序保存在本机，只影响提示和自动推理，不改变题目校验。恢复默认会撤销自定义排序。",
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("技巧顺序 · ${game.order.size} 项", Modifier.weight(1f), fontSize = 15.sp)
                TextButton({ sorting = true }) { Text("调整顺序") }
            }
        }
    }
    if (sorting) OrderDialog(game) { sorting = false }
}

@Composable
private fun Setting(title: String, help: String, content: @Composable () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { content() }
        ToolIcon(Glyph.Help, label = if (expanded) "收起${title}说明" else "${title}说明") {
            expanded = !expanded
        }
    }
    if (expanded) Text(help, fontSize = 14.sp, color = colors.onSurfaceVariant)
}

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.surface) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            content()
        }
    }
}
