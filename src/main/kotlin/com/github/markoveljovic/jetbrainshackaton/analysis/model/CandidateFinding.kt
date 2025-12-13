package com.github.markoveljovic.jetbrainshackaton.analysis.model

data class CandidateFinding(
    val type: FindingType,
    val severity: Severity,
    val patternId: String,
    val snippet: String,
    val location: CodeLocation
)
