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
    @get:Rule(order = 0)
    val freshSession: org.junit.rules.ExternalResource =
        object : org.junit.rules.ExternalResource() {
            override fun before() {
                val app =
                    androidx.test.core.app.ApplicationProvider.getApplicationContext<
                        android.app.Application
                    >()
                app.getSharedPreferences("sudoku", android.content.Context.MODE_PRIVATE)
                    .edit()
                    .clear()
                    .commit()
            }
        }

    @get:Rule(order = 1) val ui = createAndroidComposeRule<MainActivity>()

    private fun waitFor(matcher: SemanticsMatcher) {
        ui.waitUntil(10_000) { ui.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun press(text: String) {
        waitFor(hasText(text) and isEnabled())
        ui.onNodeWithText(text).performScrollTo().performClick()
    }

    private fun generateFromLobby() {
        val replacing = ui.onAllNodesWithText("继续上局").fetchSemanticsNodes().isNotEmpty()
        press("生成新题")
        if (replacing) ui.onNodeWithText("确定").performClick()
        waitFor(hasText("开始挑战"))
    }

    private fun icon(label: String) {
        waitFor(hasContentDescription(label) and isEnabled())
        ui.onNodeWithContentDescription(label).performScrollTo().performClick()
    }

    @Test
    fun createChallengeHintAndUndo() {
        waitFor(hasText("做题"))
        press("自建")
        ui.onNodeWithContentDescription("R1C1 空格").performClick()
        press("4")
        waitFor(hasContentDescription("R1C1 数字 4"))
        icon("撤销")
        ui.onNodeWithContentDescription("R1C1 空格").assertExists()
        ui.onNode(hasSetTextAction())
            .performScrollTo()
            .performTextInput(
                "006000000080003600900100050000000420600700800000459000031000200000008007590000004"
            )
        press("字符串→盘面")
        waitFor(hasContentDescription("R1C3 数字 6"))
        press("校验")
        press("挑战这道自己出的题")
        ui.onNodeWithText("确定").performClick()
        waitFor(hasContentDescription("R1C3 已知数 6"))
        press("提示")
        waitFor(hasText("揭晓数字"))
        press("揭晓数字")
        ui.onNodeWithContentDescription("R8C2 数字 6").assertExists()
        icon("撤销")
        ui.onNodeWithContentDescription("R8C2 空格").assertExists()
        icon("前进")
        ui.onNodeWithContentDescription("R8C2 数字 6").assertExists()
        icon("重置")
        ui.onNodeWithText("确定").performClick()
        waitFor(hasContentDescription("R8C2 空格"))
        icon("撤销")
        ui.onNodeWithContentDescription("R8C2 数字 6").assertExists()
        press("查看答案")
        waitFor(hasContentDescription("R1C1 数字 3"))
        press("返回做题")
        ui.onNodeWithContentDescription("R1C1 空格").assertExists()
        press("设置")
        press("深色")
        icon("技巧顺序说明")
        ui.onNodeWithText("拖动右侧", substring = true).assertExists()
        ui.onNodeWithText("锁定候选").assertDoesNotExist()
        press("调整顺序")
        ui.onNodeWithContentDescription("调整锁定候选").performTouchInput {
            swipe(center, center.copy(y = center.y - height * 1.18f), 480)
        }
        ui.onNodeWithContentDescription("调整锁定候选").assert(hasStateDescription("第 2 位"))
        ui.onNodeWithText("完成").performClick()
        press("做题")
        ui.onNodeWithContentDescription("R8C2 数字 6").assertExists()
        icon("撤销")
        press("提示")
        press("应用排除")
        icon("撤销")
        press("候选数")
        press("自动推理")
        press("暂停并接手")
        ui.onNodeWithText("查看答案").assertExists()
    }

    @Test
    fun startIsExplicitAndPresetDoesNotReplaceTheGame() {
        waitFor(hasText("做题"))
        press("中等")
        ui.onNodeWithText("中等").assertIsSelected()
        ui.onNodeWithText("开始挑战").assertDoesNotExist()
        ui.onNodeWithText("生成新题").assertExists()
        generateFromLobby()
        press("困难")
        ui.onNodeWithText("本题 · 中等", substring = true).assertExists()
        ui.onNodeWithText("开始挑战").assertExists()
        press("开始挑战")
        ui.onNodeWithText("开始挑战").assertDoesNotExist()
        press("生成新题")
        ui.onNodeWithText("取消").performClick()
        ui.onNodeWithText("本题 · 中等", substring = true).assertExists()
    }

    @Test
    fun editorTextSurvivesNavigationAndClearsIndependently() {
        press("自建")
        ui.onNode(hasSetTextAction()).performScrollTo().performTextInput("123")
        press("校验")
        waitFor(hasText("盘面还是空的", substring = true))
        press("做题")
        press("自建")
        ui.onNode(hasSetTextAction()).assertTextEquals("123")
        icon("清空输入框")
        ui.onNodeWithContentDescription("R1C1 空格").performScrollTo().performClick()
        press("4")
        waitFor(hasContentDescription("R1C1 数字 4"))
        press("盘面→字符串")
        press("清空盘面")
        ui.onNodeWithText("确定").performClick()
        waitFor(hasContentDescription("R1C1 空格"))
        ui.onNode(hasSetTextAction()).assertTextContains("400000000", substring = true)
        ui.onNodeWithContentDescription("撤销").assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "w850dp-h390dp-land-xhdpi")
    fun landscapeHasGridAndControls() {
        waitFor(hasText("做题"))
        generateFromLobby()
        ui.onNodeWithText("提示").assertIsDisplayed()
        ui.onNode(hasContentDescription("R9C9", substring = true)).assertIsDisplayed()
    }
}
