package io.github.serpenshbc672.sudoku

import androidx.compose.ui.res.stringResource
import io.github.serpenshbc672.engine.Level

val Level.title
    @androidx.compose.runtime.Composable
    get() =
        when (this) {
            Level.Easy -> stringResource(R.string.easy)
            Level.Medium -> stringResource(R.string.medium)
            Level.Hard -> stringResource(R.string.hard)
        }

@androidx.compose.runtime.Composable
fun techniqueName(key: String) =
    when (key) {
        "nakedSingle" -> stringResource(R.string.naked_single)
        "hiddenSingle" -> stringResource(R.string.hidden_single)
        "lockedCandidate" -> stringResource(R.string.locked_candidate)
        "nakedPair" -> stringResource(R.string.naked_pair)
        "hiddenPair" -> stringResource(R.string.hidden_pair)
        "gsp" -> stringResource(R.string.gsp)
        "nakedTriple" -> stringResource(R.string.naked_triple)
        "hiddenTriple" -> stringResource(R.string.hidden_triple)
        "nakedQuad" -> stringResource(R.string.naked_quad)
        "hiddenQuad" -> stringResource(R.string.hidden_quad)
        "xWing" -> stringResource(R.string.x_wing)
        "swordfish" -> stringResource(R.string.swordfish)
        "skyscraper" -> stringResource(R.string.skyscraper)
        "twoStringKite" -> stringResource(R.string.kite)
        "fix" -> stringResource(R.string.fix)
        "advanced" -> stringResource(R.string.advanced_reveal)
        else -> key
    }

fun engineMessage(code: String) =
    when (code) {
        "invalidGrid" -> R.string.err_invalid_grid
        "givenChanged" -> R.string.err_given
        "conflict" -> R.string.err_conflict
        "noSolution" -> R.string.err_no_solution
        "multiple" -> R.string.err_multiple
        "wrongEntry" -> R.string.err_wrong_entry
        "wrongExclusion" -> R.string.err_exclusion
        "zeroCandidates" -> R.string.err_zero
        "invalidMove" -> R.string.err_invalid_move
        "searchLimit" -> R.string.err_limit
        "badFill",
        "badElimination" -> R.string.err_unsound
        else -> R.string.err_generic
    }
