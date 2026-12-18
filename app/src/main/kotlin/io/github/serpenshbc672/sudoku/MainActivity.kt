package io.github.serpenshbc672.sudoku

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val game by viewModels<GameViewModel>()

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    delay(1000)
                    game.tick()
                }
            }
        }
        setContent {
            val dark =
                when (game.theme) {
                    ThemeChoice.Dark -> true
                    ThemeChoice.Light -> false
                    ThemeChoice.System -> isSystemInDarkTheme()
                }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            MaterialTheme(colorScheme = if (dark) night else day) {
                Surface(Modifier.fillMaxSize(), color = colors.background) { SudokuScreen(game) }
            }
        }
    }

    override fun onStop() {
        if (game.auto) game.stopAuto()
        game.save()
        super.onStop()
    }
}

val colors: ColorScheme
    @Composable get() = MaterialTheme.colorScheme

private val day =
    lightColorScheme(
        background = Color(0xFFE7ECEA),
        surface = Color(0xFFF7F9F7),
        onSurface = Color(0xFF22313A),
        onBackground = Color(0xFF22313A),
        surfaceContainerLowest = Color.White,
        onSurfaceVariant = Color(0xFF53696E),
        primary = Color(0xFF9F4F21),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFF8DFC9),
        onPrimaryContainer = Color(0xFF75330F),
        secondary = Color(0xFF286677),
        secondaryContainer = Color(0xFFD2E7EA),
        outlineVariant = Color(0xFFC9D4D1),
        error = Color(0xFFB23B3B),
        errorContainer = Color(0xFFF8DCDD),
    )
private val night =
    darkColorScheme(
        background = Color(0xFF131D21),
        surface = Color(0xFF1C2B30),
        onSurface = Color(0xFFE3ECEB),
        onBackground = Color(0xFFE3ECEB),
        surfaceContainerLowest = Color(0xFF203237),
        onSurfaceVariant = Color(0xFFB3C5C8),
        primary = Color(0xFFF8B17C),
        onPrimary = Color(0xFF472406),
        primaryContainer = Color(0xFF664325),
        onPrimaryContainer = Color(0xFFFFDBBD),
        secondary = Color(0xFF8AD3DF),
        secondaryContainer = Color(0xFF285562),
        outlineVariant = Color(0xFF43575C),
        error = Color(0xFFFFA7A6),
        errorContainer = Color(0xFF673239),
    )
