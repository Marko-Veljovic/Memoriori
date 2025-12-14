package com.github.markoveljovic.jetbrainshackaton

object Prompts {

    fun hotAllocPrompt(code: String) = """
        Analyze the following Kotlin/Java code and detect memory-heavy allocations.
        Identify:
        - lines that allocate many objects
        - creation of large collections (lists/maps/arrays)
        - reallocation hotspots
        - patterns that waste memory

        For each hotspot explain WHY it is heavy and HOW to optimize. Summarise the answer in no more than 50 words of body text and suggested improved code.

        CODE:
        $code
        
        IMPORTANT:
        - Respond ONLY in the following format:
          Line <number>: <short explanation>
        - If multiple issues exist, list each on a new line.
        - If no issues exist, respond with an empty response.
        - Do NOT include code blocks or additional text.

    """.trimIndent()

    fun leakPrompt(code: String) = """
        Analyze the following code for memory leaks.
        Detect:
        - objects stored in global state
        - collections that grow but never shrink
        - caches that never clear
        - listeners or callbacks not removed
        - long-lived object references

        Explain the leak path in short bullet points.

        CODE:
        $code
        
        IMPORTANT:
        - Respond ONLY in the following format:
          Line <number>: <short explanation>
        - If multiple issues exist, list each on a new line.
        - If no issues exist, respond with an empty response.
        - Do NOT include code blocks or additional text.

    """.trimIndent()

    fun ghostPrompt(code: String) = """
        Find ghost objects:
        - objects created but unused
        - temporary objects never accessed again
        - variables that can be removed
        - useless allocations

        Return results as:
        GHOST: <object> — REASON: <why>

        CODE:
        $code
        
        IMPORTANT:
        - Respond ONLY in the following format:
          Line <number>: <short explanation>
        - If multiple issues exist, list each on a new line.
        - If no issues exist, respond with an empty response.
        - Do NOT include code blocks or additional text.

    """.trimIndent()
}