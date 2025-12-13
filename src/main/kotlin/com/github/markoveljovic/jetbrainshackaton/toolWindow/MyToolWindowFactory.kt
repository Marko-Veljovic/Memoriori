package com.github.markoveljovic.jetbrainshackaton.toolWindow

import com.github.markoveljovic.jetbrainshackaton.DetectMemoryLeaksAction
import com.github.markoveljovic.jetbrainshackaton.Prompts
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBPanel
import com.intellij.ui.content.ContentFactory
import com.github.markoveljovic.jetbrainshackaton.SpotHotAllocationsAction
import com.github.markoveljovic.jetbrainshackaton.services.MemoryAIService
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.EDT
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.ui.Messages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.swing.BoxLayout
import javax.swing.JButton


class MyToolWindowFactory : ToolWindowFactory {

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val myToolWindow = MyToolWindow(toolWindow)
        val content = ContentFactory.getInstance()
            .createContent(myToolWindow.getContent(), null, false)
        toolWindow.contentManager.addContent(content)
    }

    override fun shouldBeAvailable(project: Project) = true

    class MyToolWindow(private val toolWindow: ToolWindow) {

        // ✅ STABILAN coroutine scope
        private val scope = CoroutineScope(
            SupervisorJob() + Dispatchers.IO
        )

        private fun runAction(
            dialogTitle: String,
            promptBuilder: (String) -> String
        ) {
            val project = toolWindow.project

            val editor = EditorFactory.getInstance().allEditors
                .firstOrNull { it.project == project }

            if (editor == null) {
                Messages.showErrorDialog(project, "No active editor.", "Error")
                return
            }

            val code = editor.document.text

            scope.launch {
                try {
                    // 🔹 BACKGROUND (AI poziv)
                    val result = MemoryAIService().askOpenAI(
                        promptBuilder(code)
                    )

                    // 🔹 UI THREAD
                    ApplicationManager.getApplication().invokeLater {
                        if (project.isDisposed) return@invokeLater

                        Messages.showInfoMessage(
                            project,
                            result,
                            dialogTitle
                        )
                    }
                } catch (e: Exception) {
                    ApplicationManager.getApplication().invokeLater {
                        if (project.isDisposed) return@invokeLater

                        Messages.showErrorDialog(
                            project,
                            e.message ?: "Unexpected error",
                            "AI Analysis Error"
                        )
                    }
                }
            }
        }

        fun getContent() = JBPanel<JBPanel<*>>().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)

            add(JBLabel("Memory AI Analyzer"))

            add(JButton("Spot Hot Allocations").apply {
                addActionListener {
                    runAction(
                        dialogTitle = "🔥 Hot Allocation Analysis",
                        promptBuilder = Prompts::hotAllocPrompt
                    )
                }
            })

            add(JButton("Detect Memory Leaks").apply {
                addActionListener {
                    runAction(
                        dialogTitle = "🚰 Memory Leaks Analysis",
                        promptBuilder = Prompts::leakPrompt
                    )
                }
            })
        }
    }
}
