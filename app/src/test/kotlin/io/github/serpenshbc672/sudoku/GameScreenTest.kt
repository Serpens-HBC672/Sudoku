package io.github.serpenshbc672.sudoku

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h850dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GameScreenTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun waitFor(matcher: SemanticsMatcher) {
        ui.waitUntil(10_000) { ui.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun press(text: String) {
        waitFor(hasText(text) and isEnabled())
        ui.onNodeWithText(text).performScrollTo().performClick()
    }

    @Test
    fun createChallengeHintAndUndo() {
        waitFor(hasText("做题"))
        press("自建")
        ui.onNodeWithContentDescription("R1C1 空格").performClick()
        press("4")
        waitFor(hasContentDescription("R1C1 数字 4"))
        press("撤销")
        ui.onNodeWithContentDescription("R1C1 空格").assertExists()
        ui.onNode(hasSetTextAction())
            .performScrollTo()
            .performTextInput(
                "006000000080003600900100050000000420600700800000459000031000200000008007590000004"
            )
        press("导入盘面")
        waitFor(hasContentDescription("R1C3 数字 6"))
        press("校验")
        press("挑战这道自己出的题")
        ui.onNodeWithText("确定").performClick()
        waitFor(hasContentDescription("R1C3 已知数 6"))
        press("提示")
        waitFor(hasText("揭晓数字"))
        press("揭晓数字")
        ui.onNodeWithContentDescription("R8C2 数字 6").assertExists()
        press("撤销")
        ui.onNodeWithContentDescription("R8C2 空格").assertExists()
        press("重做")
        ui.onNodeWithContentDescription("R8C2 数字 6").assertExists()
        press("查看答案")
        waitFor(hasContentDescription("R1C1 数字 3"))
        press("返回做题")
        ui.onNodeWithContentDescription("R1C1 空格").assertExists()
        press("设置")
        press("深色")
        ui.onNodeWithContentDescription("上移锁定候选").performScrollTo().performClick()
        press("做题")
        ui.onNodeWithContentDescription("R8C2 数字 6").assertExists()
        press("撤销")
        press("提示")
        press("应用排除")
        press("撤销")
        press("候选数")
        press("自动推理")
        press("暂停并接手")
        ui.onNodeWithText("查看答案").assertExists()
    }
}
