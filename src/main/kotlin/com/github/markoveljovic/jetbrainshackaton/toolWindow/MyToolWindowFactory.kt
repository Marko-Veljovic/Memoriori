package com.github.markoveljovic.jetbrainshackaton.toolWindow

import com.github.markoveljovic.jetbrainshackaton.DetectMemoryLeaksAction
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBPanel
import com.intellij.ui.content.ContentFactory
import com.github.markoveljovic.jetbrainshackaton.SpotHotAllocationsAction
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.ui.Messages
import javax.swing.BoxLayout
import javax.swing.JButton


class MyToolWindowFactory : ToolWindowFactory {

    init {
        thisLogger().warn("Don't forget to remove all non-needed sample code files with their corresponding registration entries in `plugin.xml`.")
    }

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val myToolWindow = MyToolWindow(toolWindow)
        val content = ContentFactory.getInstance().createContent(myToolWindow.getContent(), null, false)
        toolWindow.contentManager.addContent(content)
    }

    override fun shouldBeAvailable(project: Project) = true

    class MyToolWindow(private val toolWindow: ToolWindow) {

        private fun runAction(action: AnAction) {
            val project = toolWindow.project

            val editor = EditorFactory.getInstance().allEditors
                .firstOrNull { it.project == project }

            if (editor == null) {
                Messages.showErrorDialog(project, "No active editor.", "Error")
                return
            }

            val dataContext = DataContext { dataId ->
                when (dataId) {
                    CommonDataKeys.PROJECT.name -> project
                    CommonDataKeys.EDITOR.name -> editor
                    else -> null
                }
            }

            val event = AnActionEvent.createFromDataContext(
                "MyToolWindow",
                action.templatePresentation,
                dataContext
            )

            action.actionPerformed(event)
        }



        fun getContent() = JBPanel<JBPanel<*>>().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)

            add(JBLabel("Memory AI Analyzer"))

            add(JButton("Spot Hot Allocations").apply {
                addActionListener {
                    runAction(SpotHotAllocationsAction())
                }
            })

            add(JButton("Detect Memory Leaks").apply {
                addActionListener {
                    runAction(DetectMemoryLeaksAction())
                }
            })


            add(JButton("Clear results"))
        }
    }



}