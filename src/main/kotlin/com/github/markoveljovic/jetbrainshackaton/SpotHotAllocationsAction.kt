package com.github.markoveljovic.jetbrainshackaton

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.ui.Messages

class SpotHotAllocationsAction : AnAction("🔥 Spot Hot Allocations") {

    private val ai = MemoryAIService()

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val editor = e.getData(CommonDataKeys.EDITOR)

        if (editor == null) {
            Messages.showErrorDialog(project, "No editor available.", "Error")
            return
        }

        val selected = editor.selectionModel.selectedText
        if (selected.isNullOrBlank()) {
            Messages.showWarningDialog(project, "Please select some code first!", "Warning")
            return
        }

        val prompt = Prompts.hotAllocPrompt(selected)
        val result = ai.askOpenAI(prompt)

        Messages.showInfoMessage(
            project,
            result,
            "🔥 Hot Allocation Analysis"
        )
    }
}
