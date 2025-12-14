package com.github.markoveljovic.jetbrainshackaton.toolWindow

import com.github.markoveljovic.jetbrainshackaton.Prompts
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBPanel
import com.intellij.ui.content.ContentFactory
import com.github.markoveljovic.jetbrainshackaton.editor.AIAnnotationManager
import com.github.markoveljovic.jetbrainshackaton.editor.AIIssue
import com.github.markoveljovic.jetbrainshackaton.editor.IssueType
import com.github.markoveljovic.jetbrainshackaton.services.MemoryAIService
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.EDT
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.ui.Messages
import com.intellij.ui.JBColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Color
import java.awt.Cursor
import java.awt.Font
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.Box
import javax.swing.BoxLayout
import javax.swing.JButton
import javax.swing.JProgressBar
import javax.swing.border.EmptyBorder


class MyToolWindowFactory : ToolWindowFactory {

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val myToolWindow = MyToolWindow(toolWindow)
        val content = ContentFactory.getInstance()
            .createContent(myToolWindow.getContent(), null, false)
        toolWindow.contentManager.addContent(content)
    }

    override fun shouldBeAvailable(project: Project) = true

    class MyToolWindow(private val toolWindow: ToolWindow) {

        // stabilan coroutine scope za plugin
        private val scope = CoroutineScope(
            SupervisorJob() + Dispatchers.IO
        )

        private fun runAction(
            issueType: IssueType,
            promptBuilder: (String) -> String,
            onFinish: () -> Unit
        ) {
            val project = toolWindow.project

            val editor = FileEditorManager
                .getInstance(project)
                .selectedTextEditor


            if (editor == null) {
                onFinish()
                return
            }

            val code = editor.document.text

            scope.launch {
                try {
                    // BACKGROUND: AI poziv
                    val result = MemoryAIService().askOpenAI(
                        promptBuilder(code)
                    )

                    val issues = parseIssues(result, issueType)

                    // UI THREAD: ubaci anotacije u editor
                    ApplicationManager.getApplication().invokeLater {
                        if (!project.isDisposed) {
                            AIAnnotationManager.showIssues(editor, issues)
                        }
                        onFinish()
                    }
                } catch (_: Exception) {
                    // nema dialoga – samo završi loading
                    ApplicationManager.getApplication().invokeLater {
                        onFinish()
                    }
                }
            }
        }

        /**
         * Parsira AI output u AIIssue objekte.
         * Očekivan format:
         * Line 12: explanation...
         */
        private fun parseIssues(
            result: String,
            type: IssueType
        ): List<AIIssue> {
            val regex = Regex("""Line\s+(\d+):\s*(.+)""")

            return regex.findAll(result).map {
                AIIssue(
                    line = it.groupValues[1].toInt(),
                    type = type,
                    detail = it.groupValues[2].trim()
                )
            }.toList()
        }

        fun getContent() = JBPanel<JBPanel<*>>().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            border = EmptyBorder(12, 12, 12, 12)

            val subtitle = JBLabel(
                "<html><body style='color: gray;'>Analyze memory behavior of the current file using AI</body></html>"
            )

            // ===== BUTTONS =====
            val hotAllocBtn = JButton("Spot Hot Allocations").apply {
                toolTipText = "Find allocation hotspots and memory-intensive code paths"
                putClientProperty("JButton.buttonType", "borderless")
                cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                isFocusable = false
                border = EmptyBorder(6, 8, 6, 8)
            }

            val leakBtn = JButton("Detect Memory Leaks").apply {
                toolTipText = "Detect potential memory leaks and object lifetime issues"
                putClientProperty("JButton.buttonType", "borderless")
                cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                isFocusable = false
                border = EmptyBorder(6, 8, 6, 8)
            }

            // ===== PROGRESS BAR =====
            val progressBar = JProgressBar().apply {
                isIndeterminate = true
                isVisible = false
            }

            fun setLoading(loading: Boolean) {
                hotAllocBtn.isEnabled = !loading
                leakBtn.isEnabled = !loading
                progressBar.isVisible = loading
            }

            hotAllocBtn.addActionListener {
                setLoading(true)
                runAction(
                    issueType = IssueType.HOTSPOT,
                    promptBuilder = Prompts::hotAllocPrompt
                ) {
                    setLoading(false)
                }
            }

            leakBtn.addActionListener {
                setLoading(true)
                runAction(
                    issueType = IssueType.LEAK,
                    promptBuilder = Prompts::leakPrompt
                ) {
                    setLoading(false)
                }
            }

            // ===== LAYOUT =====
            add(subtitle)
            add(Box.createVerticalStrut(16))
            add(hotAllocBtn)
            add(Box.createVerticalStrut(8))
            add(leakBtn)
            add(Box.createVerticalStrut(16))
            add(progressBar)
        }
    }
}