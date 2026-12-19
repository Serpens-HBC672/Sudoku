package io.github.serpenshbc672.sudoku

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun OrderDialog(game: GameViewModel, dismiss: () -> Unit) {
    var target by remember { mutableStateOf<String?>(null) }
    val state = rememberLazyListState()
    Dialog(onDismissRequest = dismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.surface) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text(
                    stringResource(R.string.technique_order),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    stringResource(R.string.drag_help),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                ReorderList(game.order, state, Modifier.weight(1f, fill = false), game::move) {
                    target = it
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(game::resetOrder) { Text(stringResource(R.string.reset_order)) }
                    TextButton(dismiss) { Text(stringResource(R.string.done)) }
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
                    label = { Text(stringResource(R.string.move_to, game.order.size)) },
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
                    colors = textActionColors(),
                ) {
                    Text(stringResource(R.string.move))
                }
            },
            dismissButton = {
                TextButton({ target = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

private class SettlingRow(val key: String, delta: Float) {
    val offset = Animatable(delta)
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
    val scope = rememberCoroutineScope()
    var settling by remember { mutableStateOf<SettlingRow?>(null) }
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
                    center < edge -> -(edge - center) / 5
                    center > viewport.viewportEndOffset - edge ->
                        (center - viewport.viewportEndOffset + edge) / 5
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
            val rest = settling?.takeIf { it.key == key }?.offset
            val tint by
                animateColorAsState(
                    if (active) lerp(colors.surface, colors.secondaryContainer, .65f)
                    else colors.surface,
                    tween(130),
                    label = "dragTint",
                )
            val adjust = stringResource(R.string.adjust_technique, label)
            val position = stringResource(R.string.position, index + 1)
            Row(
                Modifier.fillMaxWidth()
                    .zIndex(if (active || rest != null) 1f else 0f)
                    .animateItem(
                        fadeInSpec = null,
                        fadeOutSpec = null,
                        placementSpec =
                            if (active) null else tween(175, easing = FastOutSlowInEasing),
                    )
                    .graphicsLayer {
                        translationY =
                            if (active) {
                                val item = state.layoutInfo.visibleItemsInfo.find { it.key == key }
                                if (item == null) 0f else center - item.offset - item.size / 2f
                            } else rest?.value ?: 0f
                    }
                    .background(tint, MaterialTheme.shapes.medium)
                    .padding(start = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${index+1}", color = colors.primary, modifier = Modifier.width(36.dp))
                Text(label, Modifier.weight(1f))
                Box(
                    Modifier.size(48.dp)
                        .semantics {
                            contentDescription = adjust
                            stateDescription = position
                        }
                        .pointerInput(key, order) {
                            detectDragGestures(
                                onDragStart = {
                                    val row =
                                        state.layoutInfo.visibleItemsInfo.first { it.key == key }
                                    center = row.offset + row.size / 2f
                                    settling = null
                                    dragged = key
                                },
                                onDragCancel = {
                                    preview = order
                                    dragged = null
                                },
                                onDragEnd = {
                                    // Carry the finger offset through release; never animate
                                    // pointer tracking, only the return into its final slot.
                                    val row =
                                        state.layoutInfo.visibleItemsInfo.find { it.key == key }
                                    if (row != null) {
                                        val released =
                                            SettlingRow(key, center - row.offset - row.size / 2f)
                                        settling = released
                                        scope.launch {
                                            released.offset.animateTo(
                                                0f,
                                                tween(145, easing = FastOutSlowInEasing),
                                            )
                                            if (settling === released) settling = null
                                        }
                                    }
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
                        .clickable(onClickLabel = stringResource(R.string.choose_position)) {
                            specify(key)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Symbol(Glyph.Grip)
                }
            }
        }
    }
}
