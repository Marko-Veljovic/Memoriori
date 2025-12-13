package com.github.markoveljovic.jetbrainshackaton.toolWindow

import com.github.markoveljovic.jetbrainshackaton.analysis.controller.AnalysisController
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.*
import com.intellij.psi.PsiManager
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBPanel
import com.intellij.ui.content.ContentFactory
import java.awt.BorderLayout
import javax.swing.JButton

class MyToolWindowFactory : ToolWindowFactory {

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {

        val controller = AnalysisController()
        val output = JBLabel("")

        val panel = JBPanel<JBPanel<*>>(BorderLayout()).apply {
            add(JButton("Analyze current file").apply {
                addActionListener {
                    val psiFile = FileEditorManager.getInstance(project)
                        .selectedFiles
                        .firstOrNull()
                        ?.let { PsiManager.getInstance(project).findFile(it) }

                    if (psiFile == null) {
                        output.text = "No file selected"
                        return@addActionListener
                    }

                    val results = controller.analyze(psiFile)
                    output.text = "Findings: ${results.size}"
                }
            }, BorderLayout.NORTH)

            add(output, BorderLayout.CENTER)
        }

        toolWindow.contentManager.addContent(
            ContentFactory.getInstance().createContent(panel, null, false)
        )
    }
}
