package com.github.markoveljovic.jetbrainshackaton

class SpotHotAllocationsAction : AiCodeAnalysisAction(
    actionText = "🔥 Spot Hot Allocations",
    dialogTitle = "🔥 Hot Allocation Analysis",
    emptySelectionMessage = "Please select some code first!"
) {

    override fun buildPrompt(selectedCode: String): String {
        return Prompts.hotAllocPrompt(selectedCode)
    }
}