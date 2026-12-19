package io.github.serpenshbc672.sudoku

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import io.github.serpenshbc672.engine.NativeEngine
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReasoningTest {
    @Test
    fun lineFindingsRetainTheirEvidenceAcrossJniAndRendering() {
        // Benchmark 11 contains all four, including a column-oriented swordfish.
        val board =
            NativeEngine.load(
                "340000000050090000000300926000102730030079000704000010420900560005087000000004090"
            )
        val keys = listOf("xWing", "swordfish", "skyscraper", "twoStringKite")
        val steps = NativeEngine.hints(board, keys)
        val r = ApplicationProvider.getApplicationContext<Application>().resources
        assertEquals(keys, steps.map { it.finding.technique })
        val cues = listOf("第2行、第8行", "第3列、第5列、第6列", "第2行第9列和第8行第9列", "第4行第9列和第2行第4列")
        for ((i, step) in steps.withIndex()) {
            val finding = step.finding
            assertTrue(cues[i] in r.explain(finding), r.explain(finding))
            val layers = Highlights(finding)
            for (cell in finding.pattern) assertTrue(layers.pattern[cell])
            for ((cell, digit) in finding.eliminations) {
                assertTrue(r.coordinate(cell) in r.action(finding))
                assertTrue(layers.remove[cell] and (1 shl (digit - 1)) != 0)
                assertEquals(0, step.after.masks[cell] and (1 shl (digit - 1)))
            }
        }
    }
}
