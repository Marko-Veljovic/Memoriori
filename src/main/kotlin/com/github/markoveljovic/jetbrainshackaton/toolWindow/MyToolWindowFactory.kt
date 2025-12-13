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

        // ✅ Stabilan, plugin-friendly coroutine scope
        private val scope = CoroutineScope(
            SupervisorJob() + Dispatchers.IO
        )

        /*private fun installHoverEffect(button: JButton) {
            val normalBg = button.background
            val hoverBg = JBColor(
                Color(108, 112, 126), // light theme
                Color(60, 63, 65)     // dark theme
            )

            button.isFocusPainted = false
            button.isBorderPainted = true
            button.isRolloverEnabled = false

            button.addMouseListener(object : MouseAdapter() {
                override fun mouseEntered(e: MouseEvent) {
                    button.background = hoverBg
                }

                override fun mouseExited(e: MouseEvent) {
                    button.background = normalBg
                }
            })
        }*/


        private fun runAction(
            dialogTitle: String,
            promptBuilder: (String) -> String,
            onFinish: () -> Unit
        ) {
            val project = toolWindow.project

            val editor = EditorFactory.getInstance().allEditors
                .firstOrNull { it.project == project }

            if (editor == null) {
                Messages.showErrorDialog(project, "No active editor.", "Error")
                onFinish()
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
                        if (!project.isDisposed) {
                            Messages.showInfoMessage(
                                project,
                                result,
                                dialogTitle
                            )
                        }
                        onFinish()
                    }
                } catch (e: Exception) {
                    ApplicationManager.getApplication().invokeLater {
                        if (!project.isDisposed) {
                            Messages.showErrorDialog(
                                project,
                                e.message ?: "Unexpected error",
                                "AI Analysis Error"
                            )
                        }
                        onFinish()
                    }
                }
            }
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

                // IntelliJ-native stil
                putClientProperty("JButton.buttonType", "borderless")

                // Mali, ali jasan feedback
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

            //installHoverEffect(hotAllocBtn)
            //installHoverEffect(leakBtn)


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
                    dialogTitle = "Hot Allocation Analysis",
                    promptBuilder = Prompts::hotAllocPrompt
                ) {
                    setLoading(false)
                }
            }

            leakBtn.addActionListener {
                setLoading(true)
                runAction(
                    dialogTitle = "Memory Leaks Analysis",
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
