package com.github.markoveljovic.jetbrainshackaton.analysis.model

data class CandidateFinding(
    val type: FindingType,
    val patternId: String,
    val snippet: String,
    val language: Language,
    val location: CodeLocation,
    val contextHint: String
)
