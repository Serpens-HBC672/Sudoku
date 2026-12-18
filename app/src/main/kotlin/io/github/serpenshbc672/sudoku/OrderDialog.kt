package io.github.serpenshbc672.sudoku

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay

@Composable
fun OrderDialog(game: GameViewModel, dismiss: () -> Unit) {
    var target by remember { mutableStateOf<String?>(null) }
    val state = rememberLazyListState()
    Dialog(onDismissRequest = dismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.surface) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("技巧顺序", style = MaterialTheme.typography.titleLarge)
                Text(
                    "拖动手柄排序，或点手柄指定位置。",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                ReorderList(game.order, state, Modifier.weight(1f, fill = false), game::move) {
                    target = it
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(game::resetOrder) { Text("恢复默认顺序") }
                    TextButton(dismiss) { Text("完成") }
                }
            }
        }
    }
    target?.let { key ->
        var number by remember { mutableStateOf("") }
        val destination = number.toIntOrNull()?.takeIf { it in 1..game.order.size }
        AlertDialog(
            onDismissRequest = { target = null },
            title = { Text(techniqueName(key)) },
            text = {
                OutlinedTextField(
                    number,
                    { number = it.filter(Char::isDigit).take(5) },
                    label = { Text("移到第几位（1–${game.order.size}）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            },
            confirmButton = {
                TextButton(
                    {
                        game.move(game.order.indexOf(key), requireNotNull(destination) - 1)
                        target = null
                    },
                    enabled = destination != null,
                ) {
                    Text("移动")
                }
            },
            dismissButton = { TextButton({ target = null }) { Text("取消") } },
        )
    }
}

@Composable
internal fun ReorderList(
    order: List<String>,
    state: LazyListState,
    modifier: Modifier,
    move: (Int, Int) -> Unit,
    specify: (String) -> Unit,
) {
    // Keep the preview local. Cancelled drags never mutate the stored order.
    var preview by remember(order) { mutableStateOf(order) }
    var dragged by remember { mutableStateOf<String?>(null) }
    var center by remember { mutableFloatStateOf(0f) }
    val edge = with(LocalDensity.current) { 36.dp.toPx() }

    fun reposition() {
        val from = preview.indexOf(dragged ?: return)
        val items = state.layoutInfo.visibleItemsInfo
        val to =
            items.firstOrNull { center >= it.offset && center < it.offset + it.size }?.index
                ?: return
        if (from != to && from >= 0) {
            preview = preview.toMutableList().apply { add(to, removeAt(from)) }
        }
    }
    LaunchedEffect(dragged) {
        if (dragged == null) return@LaunchedEffect
        while (true) {
            val viewport = state.layoutInfo
            val step =
                when {
                    center < edge -> -edge / 5
                    center > viewport.viewportEndOffset - edge -> edge / 5
                    else -> 0f
                }
            if (step != 0f && state.scrollBy(step) != 0f) reposition()
            delay(16)
        }
    }

    LazyColumn(modifier, state = state) {
        itemsIndexed(preview, key = { _, key -> key }) { index, key ->
            val label = techniqueName(key)
            val active = key == dragged
            Row(
                Modifier.fillMaxWidth()
                    .zIndex(if (active) 1f else 0f)
                    .graphicsLayer {
                        translationY =
                            if (active) {
                                val item = state.layoutInfo.visibleItemsInfo.find { it.key == key }
                                if (item == null) 0f else center - item.offset - item.size / 2f
                            } else 0f
                    }
                    .background(if (active) colors.secondaryContainer else colors.surface),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${index+1}", color = colors.primary, modifier = Modifier.width(36.dp))
                Text(label, Modifier.weight(1f))
                Box(
                    Modifier.size(48.dp)
                        .semantics {
                            contentDescription = "调整$label"
                            stateDescription = "第 ${index+1} 位"
                        }
                        .pointerInput(key, order) {
                            detectDragGestures(
                                onDragStart = {
                                    val row =
                                        state.layoutInfo.visibleItemsInfo.first { it.key == key }
                                    center = row.offset + row.size / 2f
                                    dragged = key
                                },
                                onDragCancel = {
                                    preview = order
                                    dragged = null
                                },
                                onDragEnd = {
                                    move(order.indexOf(key), preview.indexOf(key))
                                    dragged = null
                                },
                            ) { change, delta ->
                                change.consume()
                                center =
                                    (center + delta.y).coerceIn(
                                        0f,
                                        state.layoutInfo.viewportEndOffset - 1f,
                                    )
                                reposition()
                            }
                        }
                        .clickable(onClickLabel = "指定位置") { specify(key) },
                    contentAlignment = Alignment.Center,
                ) {
                    Symbol(Glyph.Grip)
                }
            }
        }
    }
}
