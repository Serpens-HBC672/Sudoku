package io.github.serpenshbc672.sudoku

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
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

    var lobby by mutableStateOf(true)
        private set

    val canResume
        get() = play?.now?.givens?.any { it != '0' } == true

    val board
        get() = timeline?.now

    var nextLevel by mutableStateOf(Level.Easy)
        private set

    fun selectLevel(value: Level) {
        nextLevel = value
    }

    fun resumeGame() {
        if (canResume && !busy) {
            message = ""
            lobby = false
        }
    }

    var draftText by mutableStateOf("")
        private set

    fun editText(text: String) {
        if (text.length <= 512) draftText = text
    }

    fun exportDraft() {
        draftText = draft!!.now.grid.chunked(9).joinToString("\n")
    }

    private var draftSelection: Int? = null
    private var playSelection: Int? = null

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

    private var elapsed by mutableLongStateOf(0L)
    private var runningSince by mutableStateOf<Long?>(null)
    val seconds
        get() = elapsed / 1000

    val timing
        get() = runningSince != null

    private var accumulated = 0L

    fun startTimer() {
        if (
            timing || lobby || screen != Screen.Play || solution != null || board?.complete != false
        )
            return
        runningSince = SystemClock.elapsedRealtime()
    }

    fun pauseTimer() {
        tick()
        accumulated = elapsed
        runningSince = null
    }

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
            nextLevel = saved.level ?: Level.Easy
            elapsed = saved.seconds * 1000
            accumulated = elapsed
            candidates = saved.candidates
            theme = saved.theme
            listHints = saved.listHints
        } else {
            val empty = withContext(Dispatchers.Default) { engine.load(emptyGrid, draft = true) }
            play = Timeline(empty)
            draft = Timeline(empty)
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
        store.edit { putString("session", Json.encodeToString(state)) }
    }

    fun tick() {
        runningSince?.let { elapsed = accumulated + (SystemClock.elapsedRealtime() - it) }
    }

    private fun dismissPreview() {
        pending = null
        choices = emptyList()
        solution = null
        message = ""
    }

    fun navigate(to: Screen) {
        if (to == screen || board == null) return
        stopAuto()
        dismissPreview()
        if (creating) draftSelection = selected
        if (screen == Screen.Play) playSelection = selected
        screen = to
        selected = if (creating) draftSelection else playSelection
        tool = Tool.Entry
    }

    private fun update(value: Timeline) {
        dismissPreview()
        if (creating) {
            draft = value
            validated = false
        } else {
            play = value
            if (value.now.complete) {
                auto = false
                pauseTimer()
            }
        }
        save()
    }

    private fun begin(game: Board, difficulty: Level?) {
        screen = Screen.Play
        lobby = false
        runningSince = null
        elapsed = 0
        accumulated = 0
        level = difficulty
        tool = Tool.Entry
        selected = null
        auto = false
        update(Timeline(game))
    }

    fun generate() = launchRequest {
        val difficulty = nextLevel
        val game =
            withContext(Dispatchers.Default) { engine.generate(difficulty, Random.nextLong()) }
        begin(game, difficulty)
    }

    fun select(cell: Int) {
        if (busy || auto || solution != null || (!creating && lobby)) return
        if (pending != null) dismissPreview()
        selected = cell
    }

    fun input(digit: Int) {
        val history = timeline ?: return
        val cell = selected ?: return
        if (busy || auto || solution != null || history.now.givens[cell] != '0') return
        if ((digit == 0 || tool == Tool.Entry) && history.now.grid[cell].digitToInt() == digit)
            return
        launchRequest {
            val next =
                withContext(Dispatchers.Default) {
                    if (digit == 0 || tool == Tool.Entry) engine.enter(history.now, cell, digit)
                    else engine.candidate(history.now, cell, digit, remove = tool == Tool.Eraser)
                }
            if (next != history.now) update(history.push(next))
        }
    }

    fun undo() {
        timeline?.takeIf { !busy && it.past.isNotEmpty() }?.let { update(it.undo()) }
    }

    fun redo() {
        timeline?.takeIf { !busy && it.future.isNotEmpty() }?.let { update(it.redo()) }
    }

    fun reset() = launchRequest {
        val givens = play!!.now.givens
        val initial = withContext(Dispatchers.Default) { engine.load(givens) }
        selected = null
        update(play!!.push(initial))
    }

    fun importDraft(text: String) = launchRequest {
        val next = withContext(Dispatchers.Default) { engine.load(text, draft = true) }
        selected = null
        update(Timeline(next))
    }

    fun clearDraft() = importDraft(emptyGrid)

    fun validate() = launchRequest {
        val grid = draft!!.now.grid
        if (grid == emptyGrid) {
            message = if (draftText.isBlank()) "先在盘面填入已知数，再校验。" else "盘面还是空的，请先点「字符串→盘面」。"
            return@launchRequest
        }
        withContext(Dispatchers.Default) { engine.solveUnique(grid) }
        message = ""
        validated = true
    }

    fun challenge() {
        if (!creating || !validated) return
        draftSelection = selected
        launchRequest {
            val grid = draft!!.now.grid
            begin(withContext(Dispatchers.Default) { engine.load(grid) }, null)
        }
    }

    private var resumeAfterAnswer = false

    fun toggleSolution() {
        if (solution != null) {
            dismissPreview()
            if (resumeAfterAnswer) startTimer()
            return
        }
        dismissPreview()
        val givens = play!!.now.givens
        launchRequest {
            solution = withContext(Dispatchers.Default) { engine.solveUnique(givens) }
            resumeAfterAnswer = timing
            pauseTimer()
        }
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
        if (from !in order.indices || to !in order.indices || from == to) return
        order = order.toMutableList().apply { add(to, removeAt(from)) }
        save()
    }
}
