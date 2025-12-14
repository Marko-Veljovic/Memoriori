package com.github.markoveljovic.jetbrainshackaton.toolWindow

import com.github.markoveljovic.jetbrainshackaton.analysis.controller.AnalysisController
import com.intellij.openapi.components.service
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.SimpleToolWindowPanel
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.psi.PsiDocumentManager
import com.intellij.ui.components.ActionLink
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import java.awt.BorderLayout
import javax.swing.JPanel

class MyToolWindowFactory : ToolWindowFactory {

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {

        val panel = SimpleToolWindowPanel(true, true)
        val contentPanel = JPanel(BorderLayout())

        val outputArea = JBTextArea()
        outputArea.isEditable = false

        val scrollPane = JBScrollPane(outputArea)

        // Attach the tool window's output area to a project service so other components can write to it
        project.getService(MemoryAIOutputService::class.java)?.attach(outputArea)

        val analyzeLink = ActionLink("▶ Analyze current file") {
            outputArea.text = ""

            val editor = FileEditorManager.getInstance(project).selectedTextEditor
            if (editor == null) {
                outputArea.text = "No active editor."
                return@ActionLink
            }

            val psiFile = PsiDocumentManager
                .getInstance(project)
                .getPsiFile(editor.document)

            if (psiFile == null) {
                outputArea.text = "No PSI file found."
                return@ActionLink
            }

            val controller = AnalysisController()
            val results = controller.analyze(psiFile)

            if (results.isEmpty()) {
                outputArea.text = "No issues detected."
                return@ActionLink
            }

            results.forEach { (patternId, explanation) ->
                outputArea.append("🔍 Pattern: $patternId\n")
                outputArea.append(explanation)
                outputArea.append("\n\n-------------------------\n\n")
            }
        }

        contentPanel.add(analyzeLink, BorderLayout.NORTH)
        contentPanel.add(scrollPane, BorderLayout.CENTER)

        panel.setContent(contentPanel)

        val content = toolWindow.contentManager.factory
            .createContent(panel, "", false)

        toolWindow.contentManager.addContent(content)
    }
}
