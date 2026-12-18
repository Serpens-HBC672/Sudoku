package io.github.serpenshbc672.sudoku

import io.github.serpenshbc672.engine.Finding

/** Convert evidence to paint layers once per finding. The canvas never runs a solver. */
internal class Highlights(finding: Finding?) {
    val source = BooleanArray(81)
    val pattern = BooleanArray(81)
    val keep = IntArray(81)
    val remove = IntArray(81)

    init {
        if (finding != null) {
            finding.unit?.let { u ->
                for (i in source.indices) source[i] =
                    when (u) {
                        in 0..8 -> i / 9 == u
                        in 9..17 -> i % 9 == u - 9
                        else -> i / 27 * 3 + i % 9 / 3 == u - 18
                    }
            }
            finding.fill?.let { pattern[it.cell] = true }
            val mask = finding.digits.fold(0) { acc, d -> acc or (1 shl (d - 1)) }
            for (i in finding.pattern) {
                pattern[i] = true
                keep[i] = mask
            }
            for (fact in finding.eliminations) remove[fact.cell] =
                remove[fact.cell] or (1 shl (fact.digit - 1))
        }
    }
}
