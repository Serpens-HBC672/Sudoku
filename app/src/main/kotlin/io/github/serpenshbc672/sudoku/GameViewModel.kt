package io.github.serpenshbc672.sudoku

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
    // Read the saved appearance before the very first composition.
    private var initial =
        store.getString("session", null)?.let {
            runCatching { Json.decodeFromString<SavedSession>(it) }.getOrNull()
        }
    private val engine: SudokuEngine = NativeEngine
    var working by mutableStateOf(false)
        private set

    var paused by mutableStateOf(false)
        private set

    var lastStep by mutableStateOf<Finding?>(null)
        private set

    var assessment by mutableStateOf<Assessment?>(null)
        private set

    var differences by mutableStateOf<List<Int>>(emptyList())
        private set

    var durationMs by mutableStateOf<Long?>(null)
        private set

    var advanced by mutableStateOf(false)
        private set

    var interval by mutableIntStateOf(3000)
        private set

    var monitor by mutableStateOf(false)
        private set

    var rememberTheme by mutableStateOf(initial?.rememberTheme ?: false)
        private set

    var rememberKeys by mutableStateOf(initial?.rememberKeys ?: false)
        private set

    var bindings by mutableStateOf(initial?.bindings.orEmpty())
        private set

    var keyboardEditing = false
    var custom by mutableStateOf<Int?>(null)
        private set

    var nextClues by mutableStateOf<Int?>(null)
        private set

    private var advancedOrder = emptyList<String>()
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

    var nextLevel by mutableStateOf(Level.Medium)
        private set

    fun selectClues(value: Int) {
        nextClues = value.coerceIn(17, 45)
    }

    fun selectLevel(value: Level) {
        nextClues = null
        nextLevel = value
    }

    fun resumeGame() {
        if (canResume && !busy) {
            message = null
            lobby = false
        }
    }

    var draftText by mutableStateOf("")
        private set

    fun editText(text: String) {
        if (text.length <= 512) draftText = text
    }

    fun exportDraft() {
        if (!creating || busy || draft?.now?.grid == emptyGrid) return
        draftText = draft!!.now.grid.chunked(9).joinToString("\n")
    }

    private var draftSelection: Int? = null
    private var playSelection: Int? = null

    var selected by mutableStateOf<Int?>(null)
        private set

    var tool by mutableStateOf(Tool.Entry)
        private set

    var level by mutableStateOf<Level?>(Level.Medium)
        private set

    var pending by mutableStateOf<Suggestion?>(null)
        private set

    var choices by mutableStateOf<List<Suggestion>>(emptyList())
        private set

    var solution by mutableStateOf<String?>(null)
        private set

    var validated by mutableStateOf(false)
        private set

    var message by mutableStateOf<Int?>(null)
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

    var theme by mutableStateOf(initial?.theme ?: ThemeChoice.System)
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
                // A short JNI call must not dim and re-enable every control for one frame.
                val progress = launch {
                    delay(220)
                    working = true
                }
                try {
                    block()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: EngineError) {
                    auto = false
                    differences = e.differences
                    message = engineMessage(e.code)
                } catch (e: LinkageError) {
                    auto = false
                    message = R.string.library_error
                } finally {
                    progress.cancel()
                    if (isActive) {
                        working = false
                        busy = false
                    }
                }
            }
    }

    fun open() = launchRequest {
        val saved = initial
        val catalogs =
            withContext(Dispatchers.Default) { engine.catalog() to engine.catalog(advanced = true) }
        defaults = catalogs.first
        advancedOrder = catalogs.second
        val known = saved?.order.orEmpty().filter { it in defaults }.distinct()
        order =
            if (known == defaults.filter { it in known }) defaults
            else (known + defaults).distinct()
        val restored =
            withContext(Dispatchers.Default) {
                try {
                    saved?.let { engine.restore(it.play) to engine.restore(it.draft) }
                } catch (_: EngineError) {
                    null
                }
            }
        if (saved != null && restored != null) {
            play = Timeline(restored.first.withManual(saved.manual))
            custom = saved.custom
            nextClues = custom
            draft = Timeline(restored.second)
            level = saved.level
            nextLevel = saved.level ?: Level.Medium
            elapsed = saved.seconds * 1000
            accumulated = elapsed
            candidates = saved.candidates
            listHints = saved.listHints
        } else {
            val empty = withContext(Dispatchers.Default) { engine.load(emptyGrid, draft = true) }
            play = Timeline(empty)
            draft = Timeline(empty)
            save()
        }
        initial = null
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
                if (rememberTheme) theme else ThemeChoice.System,
                order,
                listHints,
                playState.manual,
                custom,
                if (rememberKeys) bindings else emptyMap(),
                rememberKeys,
                rememberTheme,
            )
        store.edit { putString("session", Json.encodeToString(state)) }
    }

    fun tick() {
        runningSince?.let { elapsed = accumulated + (SystemClock.elapsedRealtime() - it) }
    }

    private fun dismissPreview() {
        differences = emptyList()
        assessment = null
        durationMs = null
        lastStep = null
        pending = null
        choices = emptyList()
        solution = null
        message = null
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

    private fun begin(game: Board, difficulty: Level?, clues: Int? = null) {
        screen = Screen.Play
        lobby = false
        runningSince = null
        elapsed = 0
        accumulated = 0
        custom = clues
        level = difficulty
        tool = Tool.Entry
        selected = null
        auto = false
        update(Timeline(game))
    }

    fun generate() = launchRequest {
        val difficulty = nextLevel
        val clues = nextClues
        val game =
            withContext(Dispatchers.Default) {
                if (clues == null) engine.generate(difficulty, Random.nextLong())
                else engine.custom(clues, Random.nextLong())
            }
        begin(game, if (clues == null) difficulty else null, clues)
    }

    fun select(cell: Int) {
        if (busy || auto || solution != null || (!creating && lobby)) return
        if (pending != null || lastStep != null || (!creating && assessment != null))
            dismissPreview()
        selected = cell
    }

    fun input(digit: Int) {
        val history = timeline ?: return
        val cell = selected ?: return
        if (
            (!creating && lobby) ||
                busy ||
                auto ||
                solution != null ||
                history.now.givens[cell] != '0'
        )
            return
        if ((digit == 0 || tool == Tool.Entry) && history.now.grid[cell].digitToInt() == digit)
            return
        val before = history.now
        val mode = if (digit == 0) Tool.Entry else tool
        val manual = before.manual
        val bit = if (digit == 0) 0 else 1 shl (digit - 1)
        if (mode != Tool.Entry) {
            if (before.grid[cell] != '0') return
            val visible =
                (if (candidates) before.masks[cell] else manual.getOrElse(cell) { 0 }) and bit != 0
            if (visible == (mode == Tool.Pencil)) return
        }
        launchRequest {
            val next =
                withContext(Dispatchers.Default) {
                    if (mode == Tool.Entry) engine.enter(before, cell, digit).withManual(manual)
                    else {
                        val result =
                            engine.candidate(before, cell, digit, remove = mode == Tool.Eraser)
                        val notes =
                            List(81) { idx ->
                                val old = manual.getOrElse(idx) { 0 }
                                if (idx == cell && mode == Tool.Pencil) old or bit else old
                            }
                        result.withManual(notes)
                    }
                }
            if (next != before) update(history.push(next))
        }
    }

    // A manual mark never adds a candidate the engine has ruled out.
    private fun Board.withManual(notes: List<Int>): Board {
        if (notes.size != 81) return this
        val kept = notes.mapIndexed { i, mask -> mask and masks[i] }
        return if (kept.all { it == 0 }) this else copy(manual = kept)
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
        dismissPreview()
        val grid = draft!!.now.grid
        if (grid == emptyGrid) {
            message = if (draftText.isBlank()) R.string.draft_empty else R.string.draft_map_first
            return@launchRequest
        }
        measure {
            withContext(Dispatchers.Default) { engine.solveUnique(grid) }
            assessment = withContext(Dispatchers.Default) { engine.assess(grid) }
            validated = true
        }
    }

    fun assess() = launchRequest {
        dismissPreview()
        val grid = play!!.now.givens
        measure { assessment = withContext(Dispatchers.Default) { engine.assess(grid) } }
    }

    private suspend fun measure(block: suspend () -> Unit) {
        val start = SystemClock.elapsedRealtime()
        try {
            block()
        } finally {
            if (currentCoroutineContext().isActive && monitor)
                durationMs = SystemClock.elapsedRealtime() - start
        }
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
        dismissPreview()
        pending = item
        choices = emptyList()
        selected = null
        message = null
    }

    fun hint() {
        if (busy || lobby || creating || solution != null || (auto && paused)) return
        val history = play ?: return
        pending?.let { step ->
            update(history.push(step.after.withManual(history.now.manual)))
            lastStep = step.finding
            selected = step.finding.fill?.cell
            return
        }
        val keys = if (advanced) advancedOrder else order
        val all = listHints && !auto
        launchRequest {
            val steps = withContext(Dispatchers.Default) { engine.hints(history.now, keys, all) }
            if (auto && paused) return@launchRequest
            when {
                steps.isEmpty() -> {
                    auto = false
                    message = R.string.stalled
                }
                all -> choices = steps
                else -> choose(steps.first())
            }
        }
    }

    fun cancelChoices() {
        choices = emptyList()
    }

    fun togglePause() {
        if (!auto) return
        paused = !paused
    }

    fun startAuto() {
        if (busy || lobby) return
        paused = false
        tool = Tool.Entry
        auto = true
    }

    fun stopAuto() {
        request?.cancel()
        working = false
        paused = false
        busy = false
        auto = false
    }

    fun toggleTool(value: Tool) {
        tool = if (tool == value) Tool.Entry else value

        save()
    }

    fun toggleCandidates() {
        candidates = !candidates

        save()
    }

    // Android creates the next starting window before the Activity can draw.
    // Update its mode on selection, even if the user immediately leaves Settings.
    fun applyLaunchTheme() {
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            val mode = launchMode(if (rememberTheme) theme else ThemeChoice.System)
            getApplication<Application>()
                .getSystemService(android.app.UiModeManager::class.java)
                ?.setApplicationNightMode(mode)
        }
    }

    fun setAppearance(value: ThemeChoice) {
        theme = value
        keepAppearance(value != ThemeChoice.System)
    }

    fun preferAdvanced(value: Boolean) {
        advanced = value
        if (value) listHints = false
        save()
    }

    fun setIntervalMs(value: Int) {
        interval = value.coerceIn(800, 10000)
    }

    fun monitorPerformance(value: Boolean) {
        monitor = value
    }

    fun keepAppearance(value: Boolean) {
        rememberTheme = value && theme != ThemeChoice.System
        save()
        applyLaunchTheme()
    }

    fun keepKeys(value: Boolean) {
        rememberKeys = value
        save()
    }

    fun clearPreferences() {
        rememberKeys = false
        keepAppearance(false)
    }

    fun bind(action: String, key: String?) {
        bindings = if (key == null) bindings - action else bindings + (action to key)
        save()
    }

    fun toggleList() {
        if (!listHints) advanced = false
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
