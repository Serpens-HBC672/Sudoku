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
        press("中等")
        ui.onNodeWithText("应用").performClick()
        waitFor(hasText("开始挑战"))
    }

    private fun icon(label: String) {
        waitFor(hasContentDescription(label) and isEnabled())
        ui.onNodeWithContentDescription(label).performScrollTo().performClick()
    }

    @Test
    @Config(qualifiers = "w390dp-h850dp-night-xhdpi")
    fun appearancePersistsUntilAnotherChoiceEvenOnKeyReset() {
        press("设置")
        ui.onNodeWithText("跟随系统").assertIsSelected()
        press("浅色")
        ui.onNodeWithText("下次启动也用此外观").assertDoesNotExist()
        val app = ui.activity.application
        // New ViewModel reads persisted data, unlike a configuration change.
        fun restored() =
            ui.runOnIdle {
                val store = androidx.lifecycle.ViewModelStore()
                try {
                    androidx.lifecycle
                        .ViewModelProvider(
                            store,
                            androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory(app),
                        )[GameViewModel::class.java]
                        .theme
                } finally {
                    store.clear()
                }
            }
        kotlin.test.assertEquals(ThemeChoice.Light, restored())
        kotlin.test.assertEquals(android.app.UiModeManager.MODE_NIGHT_NO, launchMode(restored()))
        press("键盘快捷键")
        ui.onNodeWithText("W").assertExists()
        ui.onAllNodesWithText("移除")[0].performScrollTo().performClick()
        press("恢复默认快捷键")
        ui.onNodeWithText("W").assertExists()
        ui.onNodeWithText("浅色").assertIsSelected()
        kotlin.test.assertEquals(ThemeChoice.Light, restored())
        press("深色")
        kotlin.test.assertEquals(ThemeChoice.Dark, restored())
        press("跟随系统")
        kotlin.test.assertEquals(ThemeChoice.System, restored())
    }

    @Test
    fun createChallengeHintAndUndo() {
        waitFor(hasText("做题"))
        press("自建")
        ui.onNodeWithContentDescription("第1行第1列 空格").performClick()
        press("4")
        waitFor(hasContentDescription("第1行第1列 数字 4"))
        icon("撤销")
        ui.onNodeWithContentDescription("第1行第1列 空格").assertExists()
        ui.onNode(hasSetTextAction())
            .performScrollTo()
            .performTextInput(
                "006000000080003600900100050000000420600700800000459000031000200000008007590000004"
            )
        press("字符串转为盘面")
        waitFor(hasContentDescription("第1行第3列 数字 6"))
        press("校验")
        waitFor(hasText("挑战这道自己出的题"))
        press("挑战这道自己出的题")
        ui.onNodeWithText("确定").performClick()
        waitFor(hasContentDescription("第1行第3列 已知数 6"))
        press("自动候选数")
        ui.onNodeWithContentDescription("第1行第3列 已知数 6").performClick()
        ui.onNodeWithContentDescription("第3行第5列 空格").assert(hasStateDescription("同数候选 6"))
        press("自动候选数")
        icon("笔记")
        ui.onNodeWithContentDescription("第1行第1列 空格").performScrollTo().performClick()
        press("3")
        waitFor(hasContentDescription("撤销") and isEnabled())
        ui.onNodeWithText("自动候选数").assertIsNotSelected()
        icon("撤销")
        icon("笔记")
        press("提示")
        waitFor(hasText("揭晓数字"))
        press("揭晓数字")
        ui.onNodeWithContentDescription("第8行第2列 数字 6").assertExists()
        icon("撤销")
        ui.onNodeWithContentDescription("第8行第2列 空格").assertExists()
        icon("前进")
        ui.onNodeWithContentDescription("第8行第2列 数字 6").assertExists()
        icon("重置")
        ui.onNodeWithText("确定").performClick()
        waitFor(hasContentDescription("第8行第2列 空格"))
        icon("撤销")
        ui.onNodeWithContentDescription("第8行第2列 数字 6").assertExists()
        press("查看答案")
        waitFor(hasContentDescription("第1行第1列 数字 3"))
        press("返回做题")
        ui.onNodeWithContentDescription("第1行第1列 空格").assertExists()
        press("设置")
        press("深色")
        ui.onNodeWithContentDescription("主题说明").assertDoesNotExist()
        press("高级技巧优先")
        ui.onNodeWithText("高级技巧优先").assertIsOn()
        press("列出全部可用技巧")
        ui.onNodeWithText("高级技巧优先").assertIsOff()
        press("列出全部可用技巧")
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
        ui.onNodeWithContentDescription("第8行第2列 数字 6").assertExists()
        icon("撤销")
        press("提示")
        waitFor(hasText("应用排除"))
        press("应用排除")
        icon("撤销")
        press("自动候选数")
        press("自动推理")
        ui.onNodeWithText("自动候选数").assertIsSelected().assertIsNotEnabled()
        press("暂停")
        press("继续")
        press("接手")
        ui.onNodeWithText("查看答案").assertExists()
    }

    @Test
    fun presetChangesAreAtomicAndTimerRemainsExplicit() {
        waitFor(hasText("做题"))
        ui.onAllNodes(hasContentDescription("空格", substring = true)).assertCountEquals(81)
        ui.onNodeWithText("继续上局").assertDoesNotExist()
        ui.onNodeWithText("选好难度后", substring = true).assertExists()
        ui.onNodeWithText("提示").assertIsNotEnabled()
        ui.onNodeWithText("查看答案").assertIsNotEnabled()
        ui.onNodeWithText("1").assertIsNotEnabled()
        press("简单")
        ui.onNodeWithText("取消").performClick()
        ui.onAllNodes(hasContentDescription("空格", substring = true)).assertCountEquals(81)
        ui.onNodeWithText("开始挑战").assertDoesNotExist()
        ui.onNodeWithText("生成新题").assertExists()
        generateFromLobby()
        val givens = ui.onAllNodes(hasContentDescription("已知数", substring = true))
        val count = givens.fetchSemanticsNodes().size
        kotlin.test.assertTrue(count in 30..80)
        press("自建")
        ui.onAllNodes(hasContentDescription("空格", substring = true)).assertCountEquals(81)
        press("做题")
        givens.assertCountEquals(count)
        press("困难")
        ui.onNodeWithText("取消").performClick()
        ui.onNodeWithText("中等").assertIsSelected()
        ui.onNodeWithText("开始挑战").assertExists()
        press("开始挑战")
        ui.onNodeWithText("开始挑战").assertDoesNotExist()
        press("生成新题")
        ui.onNodeWithText("取消").performClick()
        ui.onNodeWithText("中等").assertIsSelected()
        press("简单")
        ui.onNodeWithText("应用").performClick()
        waitFor(hasText("简单") and isSelected())
        ui.onNodeWithText("已知 41 格").assertExists()
        ui.onNodeWithText("开始挑战").assertExists()
    }

    @Test
    fun editorTextSurvivesNavigationAndClearsIndependently() {
        press("自建")
        ui.onNodeWithText("在格子里填入", substring = true).assertExists()
        ui.onNodeWithText("清除单格").assertIsNotEnabled()
        ui.onNodeWithText("盘面转为字符串").assertIsNotEnabled()
        ui.onNode(hasSetTextAction()).performScrollTo().performClick().performTextInput("123")
        ui.onNode(hasSetTextAction()).assertIsFocused()
        ui.onNodeWithText("题面字符串").performTouchInput { click() }
        ui.onNode(hasSetTextAction()).assertIsNotFocused()
        press("校验")
        waitFor(hasText("盘面是空的", substring = true))
        press("做题")
        press("自建")
        ui.onNode(hasSetTextAction()).assertTextEquals("123")
        icon("清空输入框")
        ui.onNodeWithContentDescription("第1行第1列 空格").performScrollTo().performClick()
        press("4")
        waitFor(hasContentDescription("第1行第1列 数字 4"))
        ui.onNodeWithText("继续编辑", substring = true).assertExists()
        press("清除单格")
        waitFor(hasContentDescription("第1行第1列 空格"))
        icon("撤销")
        press("盘面转为字符串")
        press("清空盘面")
        ui.onNodeWithText("确定").performClick()
        waitFor(hasContentDescription("第1行第1列 空格"))
        ui.onNode(hasSetTextAction()).assertTextContains("400000000", substring = true)
        ui.onNodeWithContentDescription("撤销").assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "w850dp-h390dp-land-xhdpi")
    fun landscapeHasGridAndControls() {
        waitFor(hasText("做题"))
        generateFromLobby()
        ui.onNodeWithText("提示").assertIsDisplayed()
        ui.onNode(hasContentDescription("第9行第9列", substring = true)).assertIsDisplayed()
    }

    @Test
    fun stalledAutoSelectsFirstMinimumWithoutRevealingIt() {
        // This fixture has 20 tied minima with three candidates each.
        val puzzle =
            "100000002090400050006000700050903000000070000000850040700000600030009080002000001"
        press("自建")
        ui.onNode(hasSetTextAction()).performScrollTo().performTextInput(puzzle)
        press("字符串转为盘面")
        waitFor(hasContentDescription("第1行第1列 数字 1"))
        press("校验")
        press("挑战这道自己出的题")
        ui.onNodeWithText("确定").performClick()
        press("自动推理")
        waitFor(hasText("自动推理已经停下", substring = true))
        ui.onNodeWithContentDescription("第1行第2列 空格").assertIsSelected()
        ui.onNodeWithContentDescription("撤销").assertIsNotEnabled()
        press("提示")
        waitFor(hasText("进阶提示"))
        ui.onNodeWithContentDescription("第1行第2列 空格").assertIsSelected()
        press("揭晓数字")
        waitFor(hasContentDescription("第1行第2列 数字", substring = true))
        icon("撤销")
        ui.onNodeWithContentDescription("第1行第2列 空格").assertExists()
    }

    @Test
    fun customAndPresetAreCommittedOnlyAfterConfirmation() {
        press("自定义")
        ui.onNode(
                SemanticsMatcher.keyIsDefined(
                    androidx.compose.ui.semantics.SemanticsActions.SetProgress
                )
            )
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) {
                it(17f)
            }
        ui.onNodeWithText("应用").performClick()
        waitFor(hasText("已知 17 格"))
        ui.onNodeWithText("17 格").assertIsSelected()
        // A fresh ViewModel reads the saved custom choice, but cold starts in
        // the lobby. An Activity recreation alone would reuse the old model.
        val store = androidx.lifecycle.ViewModelStore()
        try {
            val model =
                ui.runOnIdle {
                    androidx.lifecycle
                        .ViewModelProvider(
                            store,
                            androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory(
                                ui.activity.application
                            ),
                        )[GameViewModel::class.java]
                }
            ui.waitUntil(10_000) { ui.runOnIdle { !model.busy } }
            ui.runOnIdle {
                kotlin.test.assertTrue(model.lobby)
                kotlin.test.assertEquals(17, model.custom)
                kotlin.test.assertEquals(0, model.givenCount)
                kotlin.test.assertNull(model.level)
                kotlin.test.assertFalse(model.timing)
            }
        } finally {
            ui.runOnIdle { store.clear() }
        }
        press("简单")
        ui.onNodeWithText("取消").performClick()
        ui.onNodeWithText("17 格").assertIsSelected()
        ui.onNodeWithText("已知 17 格").assertExists()
        press("简单")
        ui.onNodeWithText("应用").performClick()
        waitFor(hasText("已知 41 格"))
        ui.onNodeWithText("简单").assertIsSelected()
        ui.onNodeWithText("自定义").assertIsNotSelected()
    }

    @Test
    fun onlyAConfirmedCorrectionReplacesAWrongDigit() {
        val puzzle =
            "006000000080003600900100050000000420600700800000459000031000200000008007590000004"
        press("自建")
        ui.onNode(hasSetTextAction()).performScrollTo().performTextInput(puzzle)
        press("字符串转为盘面")
        waitFor(hasContentDescription("第1行第3列 数字 6"))
        press("校验")
        press("挑战这道自己出的题")
        ui.onNodeWithText("确定").performClick()
        waitFor(hasContentDescription("第1行第3列 已知数 6"))
        ui.onNodeWithContentDescription("第8行第2列 空格").performScrollTo().performClick()
        press("1")
        waitFor(hasContentDescription("第8行第2列 数字 1"))
        press("设置")
        press("列出全部可用技巧")
        press("做题")
        press("提示")
        waitFor(hasText("当前盘面上发现了", substring = true))
        ui.onNodeWithText("提示").assertIsNotEnabled()
        press("纠正填错的格子")
        ui.onNodeWithText("收起列表").assertDoesNotExist()
        waitFor(hasText("纠正填错的格子"))
        ui.onNodeWithContentDescription("第8行第2列 数字 1").assertIsSelected()
        press("纠正数字")
        waitFor(hasContentDescription("第8行第2列 数字 6"))
        ui.onNodeWithText("已经把这一格换成正确答案了", substring = true).assertExists()
        icon("撤销")
        ui.onNodeWithContentDescription("第8行第2列 数字 1").assertExists()
    }
}
