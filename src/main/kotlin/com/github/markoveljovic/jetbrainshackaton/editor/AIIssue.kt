package com.github.markoveljovic.jetbrainshackaton.editor

enum class IssueType { HOTSPOT, LEAK , GHOST}

data class AIIssue(
    val line: Int,      // 1-based
    val type: IssueType,
    val detail: String
)

fun labelFor(type: IssueType): String = when (type) {
    IssueType.HOTSPOT -> "[Potential memory hotspot]"
    IssueType.LEAK    -> "[Potential memory leak]"
    IssueType.GHOST -> "[Potential ghost references]"
}
