package io.github.serpenshbc672.sudoku

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val game by
        viewModels<GameViewModel> { ViewModelProvider.AndroidViewModelFactory(application) }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && game.handleShortcut(event)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        val session = game // Initialize outside the read-only timer snapshot.
        session.applyLaunchTheme()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                snapshotFlow { session.timing }
                    .collectLatest { running ->
                        if (running)
                            while (true) {
                                game.tick()
                                delay(1000)
                            }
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
            DisposableEffect(dark) {
                window.setBackgroundDrawable(
                    (if (dark) night else day).background.toArgb().toDrawable()
                )
                onDispose {}
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            MaterialTheme(colorScheme = if (dark) night else day, shapes = sudokuShapes) {
                Surface(
                    Modifier.fillMaxSize().onPreviewKeyEvent {
                        it.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                            game.handleShortcut(it.nativeKeyEvent)
                    },
                    color = colors.background,
                ) {
                    SudokuScreen(game)
                }
            }
        }
    }

    override fun onStop() {
        if (game.auto) game.stopAuto()
        if (!isChangingConfigurations) game.pauseTimer()
        game.save()
        super.onStop()
    }
}

private val sudokuShapes =
    Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(7.dp),
        medium = RoundedCornerShape(9.dp),
        large = RoundedCornerShape(12.dp),
        extraLarge = RoundedCornerShape(16.dp),
    )

val colors: ColorScheme
    @Composable get() = MaterialTheme.colorScheme

internal val day =
    lightColorScheme(
        background = Color(0xFFE7ECEA),
        tertiary = Color(0xFF155539),
        tertiaryContainer = Color(0xFFD8EFE2),
        surface = Color(0xFFF7F9F7),
        onSurface = Color(0xFF22313A),
        onBackground = Color(0xFF22313A),
        surfaceContainerLowest = Color.White,
        onSurfaceVariant = Color(0xFF3E5156),
        primary = Color(0xFF883C12),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFF8DFC9),
        onPrimaryContainer = Color(0xFF75330F),
        secondary = Color(0xFF1B5362),
        onSecondary = Color.White,
        onError = Color.White,
        secondaryContainer = Color(0xFFD2E7EA),
        outline = Color(0xFF657578),
        outlineVariant = Color(0xFFC9D4D1),
        error = Color(0xFF98252B),
        errorContainer = Color(0xFFF8DCDD),
    )
internal val night =
    darkColorScheme(
        background = Color(0xFF131D21),
        tertiary = Color(0xFFA3F3C1),
        tertiaryContainer = Color(0xFF1E4335),
        surface = Color(0xFF1C2B30),
        onSurface = Color(0xFFE3ECEB),
        onBackground = Color(0xFFE3ECEB),
        surfaceContainerLowest = Color(0xFF203237),
        onSurfaceVariant = Color(0xFFD0E0E3),
        primary = Color(0xFFFFC699),
        onPrimary = Color(0xFF472406),
        primaryContainer = Color(0xFF664325),
        onPrimaryContainer = Color(0xFFFFDBBD),
        secondary = Color(0xFFAAE9F2),
        onSecondary = Color(0xFF112F34),
        onError = Color(0xFF481316),
        secondaryContainer = Color(0xFF285562),
        outline = Color(0xFFA3B7BB),
        outlineVariant = Color(0xFF43575C),
        error = Color(0xFFFFC1C1),
        errorContainer = Color(0xFF673239),
    )
