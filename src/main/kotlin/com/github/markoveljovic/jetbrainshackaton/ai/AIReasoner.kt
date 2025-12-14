package com.github.markoveljovic.jetbrainshackaton.ai

import com.github.markoveljovic.jetbrainshackaton.analysis.model.CandidateFinding

class AIReasoner(
    private val aiService: MemoryAIService = MemoryAIService()
) {

    fun explain(finding: CandidateFinding): String {
        val prompt = buildPrompt(finding)
        return aiService.ask(prompt)
    }

    private fun buildPrompt(finding: CandidateFinding): String {
        return """
        You are a JVM and Kotlin performance expert.

        A static code analyzer detected the following issue:

        Type: ${finding.type}
        Severity: ${finding.severity}
        Pattern: ${finding.patternId}

        Code snippet:
        ${finding.snippet}

        Please explain:
        1. Why this pattern is problematic
        2. What performance or memory risks it introduces
        3. How the code can be improved or refactored
        
        IMPORTANT:
        - Respond ONLY in the following format:
          Line <number>
        - If multiple issues exist, list each on a new line.
        - If no issues exist, respond with an empty response.
        
        Keep the explanation concise and actionable.
        """.trimIndent()
    }
}
