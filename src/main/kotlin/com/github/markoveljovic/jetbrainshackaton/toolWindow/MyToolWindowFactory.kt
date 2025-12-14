package com.github.markoveljovic.jetbrainshackaton.toolWindow

import com.github.markoveljovic.jetbrainshackaton.analysis.controller.AnalysisController
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBPanel
import com.github.markoveljovic.jetbrainshackaton.editor.AIAnnotationManager
import com.github.markoveljovic.jetbrainshackaton.editor.IssueType
import com.intellij.openapi.application.ApplicationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.swing.Box
import javax.swing.BoxLayout
import javax.swing.JProgressBar
import javax.swing.border.EmptyBorder
import com.intellij.psi.PsiDocumentManager
import com.intellij.ui.components.ActionLink
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.util.ui.JBFont
import java.awt.BorderLayout
import javax.swing.JCheckBox

class MyToolWindowFactory : ToolWindowFactory {

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val myToolWindow = MyToolWindow(toolWindow)
        val content = toolWindow.contentManager.factory
            .createContent(myToolWindow.getContent(), null, false)
        toolWindow.contentManager.addContent(content)
    }

    class MyToolWindow(private val toolWindow: ToolWindow) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val project = toolWindow.project


        fun getContent() = JBPanel<JBPanel<*>>().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            border = EmptyBorder(12, 12, 12, 12)

            // ===== SUBTITLE =====
            val subtitle = JBLabel(
                "<html><body style='color: gray;'>Analyze memory behavior of the current file using AI</body></html>"
            )

            // ===== CHECKBOXES =====
            val hotAllocCheck = JCheckBox("Spot Hot Allocations", true)
            val leakCheck = JCheckBox("Detect Memory Leaks", true)
            val ghostCheck = JCheckBox("Find Ghost References", true)


            listOf(hotAllocCheck, leakCheck, ghostCheck).forEach {
                it.isFocusable = false
                it.border = EmptyBorder(4, 0, 4, 0)
            }

            // ===== PROGRESS BAR =====
            val progressBar = JProgressBar().apply {
                isIndeterminate = true
                isVisible = false
            }

            fun setLoading(loading: Boolean) {
                progressBar.isVisible = loading
            }

            val outputArea = JBTextArea().apply {
                isEditable = false
                lineWrap = true
                wrapStyleWord = true
                border = EmptyBorder(8, 10, 8, 10) // top, left, bottom, right
                font = JBFont.regular().biggerOn(1f)
            }

            val scrollPane = JBScrollPane(outputArea)


            // Attach the tool window's output area to a project service so other components can write to it
            project.getService(MemoryAIOutputService::class.java)?.attach(outputArea)

            val analyzeLink = ActionLink("▶ Analyze current file") {
                outputArea.text = ""
                progressBar.isVisible = true

                val editor = FileEditorManager.getInstance(project).selectedTextEditor
                    ?: run {
                        outputArea.text = "No active editor."
                        progressBar.isVisible = false
                        return@ActionLink
                    }

                val psiFile = PsiDocumentManager
                    .getInstance(project)
                    .getPsiFile(editor.document)
                    ?: run {
                        outputArea.text = "No PSI file found."
                        progressBar.isVisible = false
                        return@ActionLink
                    }

                val enabledDetectors = mutableSetOf<IssueType>()
                if (hotAllocCheck.isSelected) enabledDetectors += IssueType.HOTSPOT
                if (leakCheck.isSelected) enabledDetectors += IssueType.LEAK
                if (ghostCheck.isSelected) enabledDetectors += IssueType.GHOST

                if (enabledDetectors.isEmpty()) {
                    outputArea.text = "No analysis type selected."
                    progressBar.isVisible = false
                    return@ActionLink
                }

                ApplicationManager.getApplication().executeOnPooledThread {
                    try {
                        val results = AnalysisController()
                            .analyze(psiFile, enabledDetectors)

                        ApplicationManager.getApplication().invokeLater {
                            AIAnnotationManager.showIssues(editor, results)
                            progressBar.isVisible = false
                        }
                    } catch (e: Exception) {
                        ApplicationManager.getApplication().invokeLater {
                            outputArea.text = "Analysis failed: ${e.message}"
                            progressBar.isVisible = false
                        }
                    }
                }
            }

            // ===== LAYOUT =====
            add(subtitle)

            add(Box.createVerticalStrut(16))
            add(hotAllocCheck)
            add(leakCheck)
            add(ghostCheck)

            add(Box.createVerticalStrut(16))
            add(progressBar)

            add(analyzeLink, BorderLayout.NORTH)
            add(Box.createVerticalStrut(16))
            add(scrollPane, BorderLayout.CENTER)
        }
    }
}
