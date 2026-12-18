package io.github.serpenshbc672.sudoku

import android.content.res.Resources
import io.github.serpenshbc672.engine.Finding

private fun Resources.unitName(u: Int?) =
    when (u) {
        null -> ""
        in 0..8 -> getString(R.string.unit_row, u + 1)
        in 9..17 -> getString(R.string.unit_col, u - 8)
        else -> getString(R.string.unit_box, u - 17)
    }

internal fun Resources.explain(f: Finding): String {
    val sep = getString(R.string.separator)
    val source = unitName(f.unit)
    val digits = f.digits.joinToString(sep)
    val pattern = f.pattern.joinToString(sep, transform = ::coordinate)
    val cell = f.fill?.cell?.let(::coordinate).orEmpty()
    return when (f.technique) {
        "nakedSingle" -> getString(R.string.guide_naked_single, cell)
        "hiddenSingle" -> getString(R.string.guide_hidden_single, source, cell)
        "lockedCandidate" ->
            getString(R.string.guide_locked, source, digits, pattern, unitName(f.target))
        "nakedPair",
        "nakedTriple",
        "nakedQuad" -> getString(R.string.guide_naked, source, pattern, f.pattern.size, digits)
        "hiddenPair",
        "hiddenTriple",
        "hiddenQuad" -> getString(R.string.guide_hidden, source, digits, pattern, f.pattern.size)
        "gsp" -> {
            val symmetry =
                getString(
                    when (f.symmetry) {
                        "diagonal" -> R.string.sym_diagonal
                        "antidiagonal" -> R.string.sym_anti
                        else -> R.string.sym_central
                    }
                )
            when (f.kind) {
                "pair" -> getString(R.string.guide_pair, symmetry, pattern, cell)
                "axis" -> getString(R.string.guide_axis, symmetry)
                else -> getString(R.string.guide_mirror, symmetry)
            }
        }
        else -> action(f)
    }
}

internal fun Resources.action(f: Finding): String {
    f.fill?.let {
        return getString(R.string.guide_fill, coordinate(it.cell), it.digit)
    }
    val groups =
        f.eliminations
            .groupBy { it.cell }
            .entries
            .joinToString(getString(R.string.item_separator)) { (cell, facts) ->
                getString(
                    R.string.guide_cell,
                    coordinate(cell),
                    facts.joinToString(getString(R.string.separator)) { it.digit.toString() },
                )
            }
    return getString(R.string.guide_remove, groups)
}
