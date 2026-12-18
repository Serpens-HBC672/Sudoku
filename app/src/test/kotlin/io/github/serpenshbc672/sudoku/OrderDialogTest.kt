package io.github.serpenshbc672.sudoku

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h850dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OrderDialogTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun longListAllowsScrollingAndReorderingNearEnd() {
        var order by mutableStateOf(List(64) { "技巧$it" })
        ui.runOnUiThread {
            ui.activity.setContent {
                ReorderList(
                    order,
                    rememberLazyListState(),
                    Modifier.height(260.dp),
                    { from, to -> order = order.toMutableList().apply { add(to, removeAt(from)) } },
                    {},
                )
            }
        }
        ui.onNode(hasScrollToIndexAction()).performScrollToIndex(63)
        ui.onNodeWithContentDescription("调整技巧63").performTouchInput {
            swipe(center, center.copy(y = center.y - height * 2.1f), 420)
        }
        ui.runOnIdle { assertEquals("技巧63", order[61]) }
    }
}
