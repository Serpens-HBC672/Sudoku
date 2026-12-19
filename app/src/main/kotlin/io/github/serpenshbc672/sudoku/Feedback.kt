package io.github.serpenshbc672.sudoku

import androidx.annotation.StringRes
import io.github.serpenshbc672.engine.Assessment
import io.github.serpenshbc672.engine.EngineError

internal enum class Tone {
    Info,
    Hint,
    Success,
    Error,
}

/** One coherent update replaces the previous notice and all its attachments. */
internal data class Feedback(
    @StringRes val notice: Int? = null,
    val tone: Tone = Tone.Info,
    val report: Assessment? = null,
    val differences: List<Int> = emptyList(),
    val durationMs: Long? = null,
) {
    companion object {
        fun error(e: EngineError) =
            Feedback(engineMessage(e.code), Tone.Error, differences = e.differences)
    }
}
