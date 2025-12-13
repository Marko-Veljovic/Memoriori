package com.github.markoveljovic.jetbrainshackaton.analysis.model

data class FinalFinding(
    val type: FindingType,
    val severity: Severity,
    val explanation: String,
    val fixSuggestion: String,
    val confidence: Double,
    val location: CodeLocation
)
