package io.github.serpenshbc672.sudoku

import io.github.serpenshbc672.engine.*
import kotlinx.coroutines.*

/**
 * Main owns presentation. At most one immutable board is being analysed. Overlap the next search
 * with the second half of a step. Pausing, taking over or leaving cancels this scope including any
 * unconsumed result.
 */
internal suspend fun autoSteps(
    engine: SudokuEngine,
    order: List<String>,
    interval: Int,
    initial: Suggestion?,
    current: () -> Board?,
    preview: (Suggestion) -> Unit,
    apply: (Suggestion) -> Unit,
    stalled: (Int) -> Unit,
) = coroutineScope {
    var pending = initial
    var showingResult = false
    while (isActive) {
        val board = current()?.takeUnless { it.complete } ?: break
        val step =
            pending
                ?: run {
                    val next =
                        async(Dispatchers.Default) {
                            engine.hints(board, order, all = false).single()
                        }
                    if (showingResult) delay(interval / 2L)
                    next.await()
                }
        ensureActive()
        if (current() !== board) break
        if (step.finding.technique == "advanced") {
            stalled(requireNotNull(step.finding.fill).cell)
            break
        }
        if (pending == null) preview(step)
        delay(interval / 2L)
        if (current() !== board) break
        apply(step)
        pending = null
        showingResult = true
    }
}
