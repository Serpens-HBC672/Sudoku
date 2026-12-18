package io.github.serpenshbc672.sudoku

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Settings(game: GameViewModel) {
    Section("外观") {
        Row {
            ThemeChoice.entries.forEach { theme ->
                Chip(theme.title, game.theme == theme) { game.setAppearance(theme) }
            }
        }
    }
    Section("提示与自动推理") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("提示时列出全部可用技巧", Modifier.weight(1f), fontSize = 15.sp)
            Switch(checked = game.listHints, onCheckedChange = { game.toggleList() })
        }
        Text("默认按下方顺序寻找下一步。自动推理会在没有可用技巧时停下。", fontSize = 13.sp, color = colors.onSurfaceVariant)
        game.order.forEachIndexed { index, key ->
            HorizontalDivider(color = colors.outlineVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${index + 1}", color = colors.primary, modifier = Modifier.width(30.dp))
                val label = techniqueName(key)
                Text(label, Modifier.weight(1f))
                IconButton({ game.move(index, index - 1) }, enabled = index != 0) {
                    Icon(Icons.Default.KeyboardArrowUp, "上移$label")
                }
                IconButton(
                    { game.move(index, index + 1) },
                    enabled = index != game.order.lastIndex,
                ) {
                    Icon(Icons.Default.KeyboardArrowDown, "下移$label")
                }
            }
        }
        TextButton(game::resetOrder) { Text("恢复默认顺序") }
    }
}

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.surface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            content()
        }
    }
}
