package com.github.markoveljovic.jetbrainshackaton

import com.github.markoveljovic.jetbrainshackaton.services.MemoryAIService
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.ui.Messages

abstract class AICodeAnalysisAction(
    actionText: String,
    private val dialogTitle: String,
    private val emptySelectionMessage: String
) : AnAction(actionText) {

    private val ai = MemoryAIService()

    /** Build the prompt from selected code */
    protected abstract fun buildPrompt(selectedCode: String): String

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val editor = e.getData(CommonDataKeys.EDITOR)

        if (editor == null) {
            Messages.showErrorDialog(project, "No editor available.", "Error")
            return
        }

        val selected = editor.document.getText()
        if (selected.isNullOrBlank()) {
            Messages.showWarningDialog(project, emptySelectionMessage, "Warning")
            return
        }

        val prompt = buildPrompt(selected)
        val result = ai.askOpenAI(prompt)

        Messages.showInfoMessage(
            project,
            result,
            dialogTitle
        )
    }
}
