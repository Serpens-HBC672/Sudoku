package io.github.serpenshbc672.sudoku

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Settings(game: GameViewModel) {
    var sorting by remember { mutableStateOf(false) }
    Section(stringResource(R.string.appearance)) {
        Row {
            ThemeChoice.entries.forEach { theme ->
                Chip(theme.title, game.theme == theme) { game.setAppearance(theme) }
            }
        }
    }
    Section(stringResource(R.string.hint_settings)) {
        Setting(stringResource(R.string.advanced), stringResource(R.string.advanced_help)) {
            Toggle(stringResource(R.string.advanced), game.advanced, game::preferAdvanced)
        }
        Setting(stringResource(R.string.list_hints), stringResource(R.string.list_help)) {
            Toggle(stringResource(R.string.list_hints), game.listHints) { game.toggleList() }
        }
        HorizontalDivider()
        Setting(stringResource(R.string.technique_order), stringResource(R.string.order_help)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.order_count, game.order.size),
                    Modifier.weight(1f),
                    fontSize = 15.sp,
                )
                TextButton({ sorting = true }) { Text(stringResource(R.string.change_order)) }
            }
        }
        Text(stringResource(R.string.auto_time, game.interval / 1000f))
        val intervalLabel = stringResource(R.string.auto_interval)
        Slider(
            value = game.interval.toFloat(),
            onValueChange = { game.setIntervalMs(kotlin.math.round(it / 100f).toInt() * 100) },
            valueRange = MIN_STEP_MS.toFloat()..MAX_STEP_MS.toFloat(),
            steps = (MAX_STEP_MS - MIN_STEP_MS) / 100 - 1,
            colors =
                SliderDefaults.colors(
                    activeTickColor = androidx.compose.ui.graphics.Color.Transparent,
                    inactiveTickColor = androidx.compose.ui.graphics.Color.Transparent,
                ),
            modifier =
                Modifier.padding(horizontal = 22.dp).semantics {
                    contentDescription = intervalLabel
                },
        )
        Text(
            stringResource(R.string.interval_help),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
    }
    Section(stringResource(R.string.more_settings)) {
        Setting(stringResource(R.string.performance), stringResource(R.string.performance_help)) {
            Toggle(stringResource(R.string.performance), game.monitor, game::monitorPerformance)
        }
        KeyboardSettings(game)
        TextButton(
            game::resetBindings,
            enabled = game.bindings != defaultBindings,
            colors = textActionColors(),
        ) {
            Text(stringResource(R.string.clear_preferences))
        }
    }
    if (sorting) OrderDialog(game) { sorting = false }
}

@Composable
internal fun Toggle(label: String, value: Boolean, change: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .toggleable(value, role = Role.Switch, onValueChange = change)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), fontSize = 15.sp)
        Switch(checked = value, onCheckedChange = null)
    }
}

@Composable
private fun Setting(title: String, help: String, content: @Composable () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { content() }
        ToolIcon(
            Glyph.Help,
            label =
                if (expanded) stringResource(R.string.hide_help, title)
                else stringResource(R.string.show_help, title),
        ) {
            expanded = !expanded
        }
    }
    if (expanded) Text(help, fontSize = 14.sp, color = colors.onSurfaceVariant)
}

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = colors.surface) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            content()
        }
    }
}
