package com.github.markoveljovic.jetbrainshackaton

class DetectMemoryLeaksAction : AiCodeAnalysisAction(
    actionText = "🚰 Identify memory Leaks",
    dialogTitle = "🚰 Memory Leaks Analysis",
    emptySelectionMessage = "Please select some code first!"
) {

    override fun buildPrompt(selectedCode: String): String {
        return Prompts.leakPrompt(selectedCode)
    }
}