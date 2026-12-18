package io.github.serpenshbc672.sudoku

import io.github.serpenshbc672.engine.Finding
import io.github.serpenshbc672.engine.Level

val Level.title
    get() =
        when (this) {
            Level.Easy -> "简单"
            Level.Medium -> "中等"
            Level.Hard -> "困难"
        }

fun techniqueName(key: String) =
    when (key) {
        "nakedSingle" -> "唯一余数法"
        "hiddenSingle" -> "排除法"
        "lockedCandidate" -> "锁定候选"
        "nakedPair" -> "显式数对"
        "hiddenPair" -> "隐式数对"
        else -> key
    }

fun engineMessage(code: String) =
    when (code) {
        "invalidGrid" -> "请输入 81 格数字，空格用 0 或 . 表示。"
        "givenChanged" -> "题目中的已知数不能修改。"
        "conflict" -> "同一行、列或宫有重复数字，请检查红色标记。"
        "noSolution" -> "这个盘面无解，请检查已知数。"
        "multiple" -> "这个盘面有多个解，请增加已知数。"
        "wrongEntry" -> "已有填数与答案不符，请检查或撤销。"
        "wrongExclusion" -> "已删除正确候选，请撤销或用笔记恢复。"
        "zeroCandidates" -> "不能删除最后一个候选数。"
        "invalidMove" -> "无法在此格进行这项操作。"
        "searchLimit" -> "已达到搜索上限，尚未确认解的数量。"
        "badFill",
        "badElimination" -> "推理结果未通过安全校验，盘面未更改。"
        else -> "计算未完成，请重试。"
    }

fun coordinate(i: Int) = "R${i / 9 + 1}C${i % 9 + 1}"

private fun unitName(u: Int?) =
    when (u) {
        null -> ""
        in 0..8 -> "第 ${u + 1} 行"
        in 9..17 -> "第 ${u - 8} 列"
        else -> "第 ${u - 17} 宫"
    }

fun Finding.explanation(): String {
    val numbers = digits.joinToString("、")
    val source = unitName(unit)
    val reason =
        when (technique) {
            "nakedSingle" -> "${coordinate(fill!!.cell)} 只剩一个候选数。"
            "hiddenSingle" -> "$source 的某个数字只能填在 ${coordinate(fill!!.cell)}。"
            "lockedCandidate" -> "$source 中的 $numbers 都在${unitName(target)}，可从该处其余格删除。"
            "nakedPair" -> "$source 的两格只含 $numbers，可从其余格删除这两个数。"
            "hiddenPair" -> "$source 的 $numbers 只在这两格出现，可删除格内其他候选。"
            else -> "检查标记的单元格。"
        }
    return "${techniqueName(technique)} · $reason"
}
