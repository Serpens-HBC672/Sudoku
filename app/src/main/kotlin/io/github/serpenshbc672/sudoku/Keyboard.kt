package io.github.serpenshbc672.sudoku

import android.view.KeyEvent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

private enum class Shortcut(val label: Int, val code: Int, val dr: Int = 0, val dc: Int = 0) {
    Up(R.string.key_up, KeyEvent.KEYCODE_DPAD_UP, -1),
    Down(R.string.key_down, KeyEvent.KEYCODE_DPAD_DOWN, 1),
    Left(R.string.key_left, KeyEvent.KEYCODE_DPAD_LEFT, dc = -1),
    Right(R.string.key_right, KeyEvent.KEYCODE_DPAD_RIGHT, dc = 1),
    Erase(R.string.key_clear, KeyEvent.KEYCODE_DEL),
}

internal val defaultBindings =
    mapOf("Up" to "w", "Down" to "s", "Left" to "a", "Right" to "d", "Erase" to "x")

internal fun GameViewModel.handleShortcut(event: KeyEvent): Boolean {
    if (
        keyboardEditing ||
            board == null ||
            screen == Screen.Settings ||
            (!creating && lobby) ||
            auto ||
            solution != null
    )
        return false
    if (event.isAltPressed || event.isCtrlPressed || event.isMetaPressed) return false
    val key = event.unicodeChar.toChar().lowercaseChar()
    if (key in '1'..'9') {
        input(key.digitToInt())
        return true
    }
    val action =
        if (event.keyCode == KeyEvent.KEYCODE_FORWARD_DEL) Shortcut.Erase
        else
            Shortcut.entries.firstOrNull {
                event.keyCode == it.code || bindings[it.name] == key.toString()
            } ?: return false
    if (action == Shortcut.Erase) input(0)
    else
        select(
            selected?.let {
                (it / 9 + action.dr).coerceIn(0, 8) * 9 + (it % 9 + action.dc).coerceIn(0, 8)
            } ?: 0
        )
    return true
}

@Composable
internal fun KeyboardSettings(game: GameViewModel) {
    var open by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Shortcut?>(null) }
    TextButton({ open = !open }) {
        Text(
            if (open) stringResource(R.string.collapse_keys) else stringResource(R.string.shortcuts)
        )
    }
    if (!open) return
    Text(stringResource(R.string.key_help), style = MaterialTheme.typography.bodyMedium)
    Shortcut.entries.forEach { action ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(action.label), Modifier.weight(1f))
            TextButton({ editing = action }) {
                Text(
                    game.bindings[action.name]?.uppercase() ?: stringResource(R.string.add_binding)
                )
            }
            if (action.name in game.bindings)
                TextButton({ game.bind(action.name, null) }) {
                    Text(stringResource(R.string.remove))
                }
        }
    }
    Toggle(stringResource(R.string.remember_keys), game.rememberKeys, game::keepKeys)
    editing?.let { action ->
        var input by remember { mutableStateOf("") }
        val valid =
            input.length == 1 &&
                input[0].isLetter() &&
                game.bindings.none { it.key != action.name && it.value == input }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(stringResource(action.label)) },
            text = {
                OutlinedTextField(
                    input,
                    { input = it.take(1).lowercase() },
                    singleLine = true,
                    label = { Text(stringResource(R.string.bind_prompt)) },
                    isError = input.isNotEmpty() && !valid,
                    supportingText = {
                        if (input.isNotEmpty() && !valid) Text(stringResource(R.string.key_invalid))
                    },
                )
            },
            confirmButton = {
                TextButton(
                    {
                        game.bind(action.name, input)
                        editing = null
                    },
                    enabled = valid,
                    colors = textActionColors(),
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton({ editing = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}
