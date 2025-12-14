package com.github.markoveljovic.jetbrainshackaton.editor

enum class IssueType { HOTSPOT, LEAK }

data class AIIssue(
    val line: Int,      // 1-based
    val type: IssueType,
    val detail: String
)

fun labelFor(type: IssueType): String = when (type) {
    IssueType.HOTSPOT -> "// Potential memory hotspot"
    IssueType.LEAK    -> "// Potential memory leak"
}
