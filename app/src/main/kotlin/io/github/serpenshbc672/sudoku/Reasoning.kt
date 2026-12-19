package io.github.serpenshbc672.sudoku

import android.content.res.Resources
import io.github.serpenshbc672.engine.Finding

internal fun Resources.coordinate(i: Int) =
    getString(R.string.cell_coordinates, i / 9 + 1, i % 9 + 1)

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
    val pattern = f.pattern.joinToString(sep, transform = { coordinate(it) })
    val cell = f.fill?.cell?.let { coordinate(it) }.orEmpty()
    return when (f.technique) {
        "fix" -> getString(R.string.guide_fix, cell)
        "advanced" -> getString(R.string.guide_advanced, cell)
        "xWing",
        "swordfish" -> {
            fun lines(rows: Boolean) =
                f.pattern.map { if (rows) it / 9 else 9 + it % 9 }.distinct().sorted()
            val rows = f.kind == "row"
            val bases = lines(rows)
            getString(
                R.string.guide_fish,
                f.digits.single(),
                bases.joinToString(sep) { unitName(it) },
                lines(!rows).joinToString(sep) { unitName(it) },
                bases.size,
            )
        }
        "skyscraper",
        "twoStringKite" -> {
            val (a, b, c, d) = f.pattern
            val kite = f.technique == "twoStringKite"
            val u = if (kite || f.kind == "row") a / 9 else 9 + a % 9
            val v = if (!kite && f.kind == "row") b / 9 else 9 + b % 9
            getString(
                if (kite) R.string.guide_kite else R.string.guide_roofs,
                f.digits.single(),
                unitName(u),
                unitName(v),
                coordinate(a),
                coordinate(b),
                coordinate(c),
                coordinate(d),
            )
        }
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
