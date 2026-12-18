package io.github.serpenshbc672.sudoku

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.serpenshbc672.engine.*
import kotlin.random.Random
import kotlinx.coroutines.*
import kotlinx.serialization.json.Json

private val emptyGrid = "0".repeat(81)

/** UI state is confined to Main. A cancelled request cannot publish a stale snapshot. */
class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val store = app.getSharedPreferences("sudoku", Context.MODE_PRIVATE)
    private val engine: SudokuEngine = NativeEngine
    private var request: Job? = null
    private var play by mutableStateOf<Timeline?>(null)
    private var draft by mutableStateOf<Timeline?>(null)
    var screen by mutableStateOf(Screen.Play)
        private set

    val creating
        get() = screen == Screen.Create

    val timeline
        get() = if (creating) draft else play

    val board
        get() = timeline?.now

    var selected by mutableStateOf<Int?>(null)
        private set

    var tool by mutableStateOf(Tool.Entry)
        private set

    var level by mutableStateOf<Level?>(Level.Easy)
        private set

    var pending by mutableStateOf<Suggestion?>(null)
        private set

    var choices by mutableStateOf<List<Suggestion>>(emptyList())
        private set

    var solution by mutableStateOf<String?>(null)
        private set

    var validated by mutableStateOf(false)
        private set

    var message by mutableStateOf("")
        private set

    var busy by mutableStateOf(false)
        private set

    var auto by mutableStateOf(false)
        private set

    var seconds by mutableLongStateOf(0L)
        private set

    var candidates by mutableStateOf(false)
        private set

    var theme by mutableStateOf(ThemeChoice.System)
        private set

    var listHints by mutableStateOf(false)
        private set

    var order by mutableStateOf<List<String>>(emptyList())
        private set

    private var defaults = emptyList<String>()

    init {
        open()
    }

    private fun launchRequest(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        request =
            viewModelScope.launch {
                try {
                    block()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: EngineError) {
                    auto = false
                    message = engineMessage(e.code)
                } catch (e: LinkageError) {
                    auto = false
                    message = "无法加载本机计算库，请检查安装包与设备架构。"
                } finally {
                    if (isActive) busy = false
                }
            }
    }

    fun open() = launchRequest {
        val saved =
            store.getString("session", null)?.let {
                runCatching { Json.decodeFromString<SavedSession>(it) }.getOrNull()
            }
        defaults = withContext(Dispatchers.Default) { engine.catalog() }
        order = (saved?.order.orEmpty().filter { it in defaults } + defaults).distinct()
        val restored =
            withContext(Dispatchers.Default) {
                try {
                    saved?.let { engine.restore(it.play) to engine.restore(it.draft) }
                } catch (_: EngineError) {
                    null
                }
            }
        if (saved != null && restored != null) {
            play = Timeline(restored.first)
            draft = Timeline(restored.second)
            level = saved.level
            seconds = saved.seconds
            candidates = saved.candidates
            theme = saved.theme
            listHints = saved.listHints
        } else {
            val (game, editor) =
                withContext(Dispatchers.Default) {
                    engine.generate(Level.Easy, Random.nextLong()) to
                        engine.load(emptyGrid, draft = true)
                }
            play = Timeline(game)
            draft = Timeline(editor)
            save()
        }
    }

    fun save() {
        val playState = play?.now ?: return
        val draftState = draft?.now ?: return
        val state =
            SavedSession(
                playState.position(),
                draftState.position(),
                level,
                seconds,
                candidates,
                theme,
                order,
                listHints,
            )
        store.edit().putString("session", Json.encodeToString(state)).apply()
    }

    fun tick() {
        if (screen == Screen.Play && board?.complete == false && solution == null && !auto)
            seconds++
    }

    private fun dismissPreview() {
        pending = null
        choices = emptyList()
        solution = null
        message = ""
        validated = false
    }

    fun navigate(to: Screen) {
        if (to == screen || board == null) return
        stopAuto()
        dismissPreview()
        screen = to
        selected = null
        tool = Tool.Entry
    }

    private fun update(value: Timeline) {
        dismissPreview()
        if (creating) draft = value else play = value
        if (value.now.complete && !creating) auto = false
        save()
    }

    private fun begin(game: Board, difficulty: Level?) {
        screen = Screen.Play
        seconds = 0
        level = difficulty
        tool = Tool.Entry
        selected = null
        auto = false
        update(Timeline(game))
    }

    fun generate(difficulty: Level) = launchRequest {
        val game =
            withContext(Dispatchers.Default) { engine.generate(difficulty, Random.nextLong()) }
        begin(game, difficulty)
    }

    fun select(cell: Int) {
        if (busy || auto || solution != null) return
        if (pending != null) dismissPreview()
        selected = cell
    }

    fun input(digit: Int) {
        val history = timeline ?: return
        val cell = selected ?: return
        if (auto || solution != null || history.now.givens[cell] != '0') return
        launchRequest {
            val next =
                withContext(Dispatchers.Default) {
                    if (digit == 0 || tool == Tool.Entry) engine.enter(history.now, cell, digit)
                    else engine.candidate(history.now, cell, digit, remove = tool == Tool.Eraser)
                }
            update(history.push(next))
        }
    }

    fun undo() {
        timeline?.let { update(it.undo()) }
    }

    fun redo() {
        timeline?.let { update(it.redo()) }
    }

    fun reset() = launchRequest {
        val givens = play!!.now.givens
        begin(withContext(Dispatchers.Default) { engine.load(givens) }, level)
    }

    fun importDraft(text: String) = launchRequest {
        val next = withContext(Dispatchers.Default) { engine.load(text, draft = true) }
        selected = null
        update(draft!!.push(next))
    }

    fun clearDraft() = importDraft(emptyGrid)

    fun validate() = launchRequest {
        val grid = draft!!.now.grid
        withContext(Dispatchers.Default) { engine.solveUnique(grid) }
        message = "校验通过，题目有且只有一个解。"
        validated = true
    }

    fun challenge() {
        if (!validated) return
        launchRequest {
            val grid = draft!!.now.grid
            begin(withContext(Dispatchers.Default) { engine.load(grid) }, null)
        }
    }

    fun toggleSolution() {
        if (solution != null) {
            dismissPreview()
            return
        }
        dismissPreview()
        val givens = play!!.now.givens
        launchRequest { solution = withContext(Dispatchers.Default) { engine.solveUnique(givens) } }
    }

    fun choose(item: Suggestion) {
        pending = item
        choices = emptyList()
        selected = null
        message = ""
    }

    fun hint() {
        val history = play ?: return
        pending?.let { step ->
            update(history.push(step.after))
            selected = step.finding.fill?.cell
            return
        }
        val keys = order
        val all = listHints && !auto
        launchRequest {
            val steps = withContext(Dispatchers.Default) { engine.hints(history.now, keys, all) }
            when {
                steps.isEmpty() -> {
                    auto = false
                    message = "当前基础技巧无法继续，可手动推理或查看答案。"
                }
                all && steps.size > 1 -> choices = steps
                else -> choose(steps.first())
            }
        }
    }

    fun cancelChoices() {
        choices = emptyList()
    }

    fun startAuto() {
        tool = Tool.Entry
        auto = true
    }

    fun stopAuto() {
        request?.cancel()
        busy = false
        auto = false
    }

    fun toggleTool(value: Tool) {
        tool = if (tool == value) Tool.Entry else value
        if (tool != Tool.Entry) candidates = true
        save()
    }

    fun toggleCandidates() {
        candidates = !candidates
        if (!candidates) tool = Tool.Entry
        save()
    }

    fun setAppearance(value: ThemeChoice) {
        theme = value
        save()
    }

    fun toggleList() {
        listHints = !listHints
        save()
    }

    fun resetOrder() {
        order = defaults
        save()
    }

    fun move(from: Int, to: Int) {
        order = order.toMutableList().apply { add(to, removeAt(from)) }
        save()
    }
}
