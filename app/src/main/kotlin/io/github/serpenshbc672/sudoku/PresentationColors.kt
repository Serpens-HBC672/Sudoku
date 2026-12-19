package io.github.serpenshbc672.sudoku

import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

internal data class Ink(val foreground: Color, val background: Color)

// Keep the selected difficulty and automatic candidates legible even while locked.
internal fun ColorScheme.chipInk(selected: Boolean, enabled: Boolean): Ink =
    when {
        selected && !enabled -> Ink(onPrimaryContainer, primaryContainer)
        selected -> Ink(onPrimary, primary)
        else -> Ink(onSurfaceVariant, Color.Transparent)
    }

internal fun ColorScheme.noticeInk(tone: Tone): Ink =
    when (tone) {
        Tone.Info -> Ink(onSurfaceVariant, surface)
        Tone.Hint -> Ink(secondary, secondaryContainer)
        Tone.Error -> Ink(error, errorContainer)
        Tone.Success -> Ink(tertiary, tertiaryContainer)
    }

@Composable
internal fun textActionColors() =
    ButtonDefaults.textButtonColors(disabledContentColor = colors.onSurfaceVariant)
