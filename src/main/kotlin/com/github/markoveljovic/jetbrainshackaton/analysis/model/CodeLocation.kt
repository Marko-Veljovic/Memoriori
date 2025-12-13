package com.github.markoveljovic.jetbrainshackaton.analysis.model

data class CodeLocation(
    val filePath: String,
    val line: Int,
    val column: Int
)
