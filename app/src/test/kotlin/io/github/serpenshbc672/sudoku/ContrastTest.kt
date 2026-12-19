package io.github.serpenshbc672.sudoku

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.test.*

class ContrastTest {
    private fun contrast(fg: Color, bg: Color, minimum: Double = 4.5) {
        val a = fg.luminance()
        val b = bg.luminance()
        val ratio = (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
        assertTrue(ratio >= minimum, "$fg on $bg only $ratio, need $minimum")
    }

    @Test
    fun bothThemesMeetTextAndGridThresholds() {
        for (theme in listOf(day, night)) with(theme) {
            contrast(onPrimary, primary)
            for (tone in Tone.entries) {
                val ink = noticeInk(tone)
                contrast(ink.foreground, ink.background)
            }
            for (active in listOf(false, true)) for (enabled in listOf(false, true)) {
                val ink = chipInk(active, enabled)
                for (bg in listOf(surface, background)) contrast(
                    ink.foreground,
                    ink.background.compositeOver(bg),
                )
            }
            contrast(primary, primaryContainer, 3.0)
            contrast(onSecondary, secondary)
            contrast(onError, error)
            for (bg in listOf(background, surface, surfaceContainerLowest)) {
                for (ink in listOf(onSurface, onSurfaceVariant, primary, error)) contrast(ink, bg)
                contrast(outline, bg, 3.0)
            }
            val backgrounds =
                listOf(
                    surfaceContainerLowest,
                    primaryContainer,
                    secondaryContainer,
                    errorContainer,
                    primary.copy(alpha = .15f).compositeOver(surfaceContainerLowest),
                    secondary.copy(alpha = .065f).compositeOver(surfaceContainerLowest),
                )
            for (bg in backgrounds) {
                for (ink in
                    listOf(onSurface, onSurfaceVariant, primary, secondary, error)) contrast(
                    ink,
                    bg,
                )
                contrast(outline, bg, 3.0)
            }
        }
    }
}
