package com.github.markoveljovic.jetbrainshackaton.toolWindow

import com.intellij.openapi.components.Service
import com.intellij.openapi.project.Project
import com.intellij.ui.components.JBTextArea
import javax.swing.SwingUtilities

@Service(Service.Level.PROJECT)
class MemoryAIOutputService(private val project: Project) {

    @Volatile
    private var outputArea: JBTextArea? = null

    fun attach(area: JBTextArea) {
        this.outputArea = area
    }

    fun append(text: String) {
        val area = outputArea ?: return

        if (SwingUtilities.isEventDispatchThread()) {
            area.append(text)
        } else {
            SwingUtilities.invokeLater {
                area.append(text)
            }
        }
    }


    fun setText(text: String) {
        val area = outputArea
        if (area == null) {
            return
        }
        if (SwingUtilities.isEventDispatchThread()) {
            area.text = text
        } else {
            SwingUtilities.invokeLater { area.text = text }
        }
    }
}
