package com.github.markoveljovic.jetbrainshackaton.editor

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.Inlay
import com.intellij.openapi.editor.event.EditorMouseEvent
import com.intellij.openapi.editor.event.EditorMouseMotionListener
import com.intellij.openapi.ui.popup.Balloon
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.openapi.util.Key
import com.intellij.ui.awt.RelativePoint
import java.awt.Point

object AIAnnotationManager {

    /** map: inlay -> detaljan AI opis (za hover) */
    private val DETAILS_KEY =
        Key.create<MutableMap<Inlay<*>, String>>("ai.annotation.details")

    /** da hover listener instaliramo samo jednom po editoru */
    private val INSTALLED_KEY =
        Key.create<Boolean>("ai.annotation.installed")

    /** trenutno prikazan hover overlay */
    private var currentBalloon: Balloon? = null
    private var lastInlay: Inlay<*>? = null
    private var lastText: String? = null

    /**
     * GLAVNI ENTRY POINT
     * ToolWindow zove samo ovo.
     */
    fun showIssues(editor: Editor, issues: List<AIIssue>) {
        installHover(editor)

        ApplicationManager.getApplication().invokeLater {
            val document = editor.document
            val inlayModel = editor.inlayModel

            val detailsMap = editor.getUserData(DETAILS_KEY)
                ?: mutableMapOf<Inlay<*>, String>().also {
                    editor.putUserData(DETAILS_KEY, it)
                }

            // 🧹 ukloni stare anotacije
            detailsMap.keys.forEach { it.dispose() }
            detailsMap.clear()

            // ➕ dodaj nove anotacije
            for (issue in issues) {
                if (issue.line <= 0 || issue.line > document.lineCount) continue

                val offset = document.getLineEndOffset(issue.line - 1)

                val inlay = inlayModel.addInlineElement(
                    offset,
                    FixedLabelInlayRenderer(labelFor(issue.type), issue.type)
                )

                if (inlay != null) {
                    detailsMap[inlay] = issue.detail
                }
            }
        }
    }

    /**
     * Hover listener – editor-native, bez modala i bez novih prozora
     */
    private fun installHover(editor: Editor) {
        if (editor.getUserData(INSTALLED_KEY) == true) return
        editor.putUserData(INSTALLED_KEY, true)

        editor.addEditorMouseMotionListener(object : EditorMouseMotionListener {

            override fun mouseMoved(e: EditorMouseEvent) {
                val detailsMap = editor.getUserData(DETAILS_KEY) ?: return
                val point = e.mouseEvent.point

                val hit = findInlayAt(detailsMap.keys, point)

                // ako nismo iznad anotacije – skloni overlay
                if (hit == null) {
                    clearBalloon()
                    lastInlay = null
                    lastText = null
                    return
                }

                val detail = detailsMap[hit] ?: return

                // debounce – ne prikazuj isto iznova
                if (hit == lastInlay && detail == lastText) return

                lastInlay = hit
                lastText = detail

                showBalloon(editor, point, detail)
            }
        })
    }

    /**
     * Pronađi inlay ispod misa
     */
    private fun findInlayAt(
        inlays: Set<Inlay<*>>,
        point: Point
    ): Inlay<*>? {
        return inlays.firstOrNull {
            it.isValid && it.bounds?.contains(point) == true
        }
    }

    /**
     * Editor overlay (nije dialog, nije modal, nije novi prozor)
     */
    private fun showBalloon(editor: Editor, point: Point, text: String) {
        clearBalloon()

        val html = "<html>${text.replace("\n", "<br>")}</html>"

        val balloon = JBPopupFactory.getInstance()
            .createHtmlTextBalloonBuilder(html, null, null, null)
            .setHideOnAction(true)
            .setHideOnClickOutside(true)
            .setHideOnKeyOutside(true)
            .setHideOnFrameResize(true)
            .setCloseButtonEnabled(false)
            .createBalloon()

        currentBalloon = balloon
        balloon.show(
            RelativePoint(editor.contentComponent, point),
            Balloon.Position.below
        )
    }

    private fun clearBalloon() {
        currentBalloon?.hide()
        currentBalloon = null
    }
}
