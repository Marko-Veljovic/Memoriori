package com.github.markoveljovic.jetbrainshackaton.editor

import com.github.markoveljovic.jetbrainshackaton.ai.AIReasoner
import com.github.markoveljovic.jetbrainshackaton.analysis.model.CandidateFinding
import com.github.markoveljovic.jetbrainshackaton.analysis.model.FindingType
import com.github.markoveljovic.jetbrainshackaton.toolWindow.MemoryAIOutputService
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.Inlay
import com.intellij.openapi.editor.event.EditorMouseEvent
import com.intellij.openapi.editor.event.EditorMouseListener
import com.intellij.openapi.editor.event.EditorMouseMotionListener
import com.intellij.openapi.util.Key
import java.awt.Point

object AIAnnotationManager {

    private val DETAILS_KEY =
        Key.create<MutableMap<Inlay<*>, String>>("ai.annotation.details")

    private val FINDING_KEY =
        Key.create<MutableMap<Inlay<*>, CandidateFinding>>("ai.annotation.findings")

    private val INSTALLED_KEY =
        Key.create<Boolean>("ai.annotation.installed")

    fun showIssues(editor: Editor, findings: List<CandidateFinding>) {
        installListeners(editor)

        ApplicationManager.getApplication().invokeLater {
            val document = editor.document
            val inlayModel = editor.inlayModel

            val detailsMap = editor.getUserData(DETAILS_KEY)
                ?: mutableMapOf<Inlay<*>, String>().also {
                    editor.putUserData(DETAILS_KEY, it)
                }

            val findingMap = editor.getUserData(FINDING_KEY)
                ?: mutableMapOf<Inlay<*>, CandidateFinding>().also {
                    editor.putUserData(FINDING_KEY, it)
                }

            // cleanup
            detailsMap.keys.forEach { it.dispose() }
            detailsMap.clear()
            findingMap.clear()

            for (f in findings) {
                val line = f.location.line
                if (line <= 0 || line > document.lineCount) continue

                val offset = document.getLineEndOffset(line - 1)

                val issueType = when (f.type) {
                    FindingType.HOT_ALLOCATION -> IssueType.HOTSPOT
                    FindingType.MEMORY_RISK -> IssueType.LEAK
                    FindingType.GHOST_CODE -> IssueType.GHOST
                }

                val inlay = inlayModel.addInlineElement(
                    offset,
                    FixedLabelInlayRenderer(labelFor(issueType), issueType)
                )

                if (inlay != null) {
                    detailsMap[inlay] =
                        "${f.patternId}\n${f.snippet}"
                    findingMap[inlay] = f
                }
            }
        }
    }

    private fun installListeners(editor: Editor) {
        if (editor.getUserData(INSTALLED_KEY) == true) return
        editor.putUserData(INSTALLED_KEY, true)

        // HOVER
        editor.addEditorMouseMotionListener(object : EditorMouseMotionListener {
            override fun mouseMoved(e: EditorMouseEvent) {
                val map = editor.getUserData(DETAILS_KEY) ?: return
                val hit = findInlayAt(map.keys, e.mouseEvent.point) ?: return
                val text = map[hit] ?: return
                // (tvoj postojeći balloon hover može ostati ovde)
            }
        })

        // CLICK → AI
        editor.addEditorMouseListener(object : EditorMouseListener {
            override fun mouseClicked(e: EditorMouseEvent) {
                val map = editor.getUserData(FINDING_KEY) ?: return
                val hit = findInlayAt(map.keys, e.mouseEvent.point) ?: return
                val finding = map[hit] ?: return
                invokeReasoner(editor, finding)
            }
        })
    }

    private fun invokeReasoner(editor: Editor, finding: CandidateFinding) {
        val project = editor.project ?: return
        val output = project.getService(MemoryAIOutputService::class.java) ?: return

        output.append(
            "\n──────────────────────────────\n" +
                    "Pattern: ${finding.patternId}\n" +
                    "Type: ${finding.type}\n" +
                    "Line: ${finding.location.line}\n\n"
        )

        ApplicationManager.getApplication().executeOnPooledThread {
            try {
                val response = AIReasoner().explain(finding)
                ApplicationManager.getApplication().invokeLater {
                    output.append("AI Analysis:\n$response\n")
                }
            } catch (e: Exception) {
                ApplicationManager.getApplication().invokeLater {
                    output.append("❌ AI failed: ${e.message}\n")
                }
            }
        }
    }

    private fun findInlayAt(
        inlays: Set<Inlay<*>>,
        point: Point
    ): Inlay<*>? =
        inlays.firstOrNull { it.isValid && it.bounds?.contains(point) == true }
}
