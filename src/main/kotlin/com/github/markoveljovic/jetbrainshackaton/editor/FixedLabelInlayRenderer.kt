package com.github.markoveljovic.jetbrainshackaton.editor

import com.intellij.openapi.editor.EditorCustomElementRenderer
import com.intellij.openapi.editor.Inlay
import com.intellij.openapi.editor.colors.EditorFontType
import com.intellij.openapi.editor.markup.TextAttributes
import com.intellij.ui.JBColor
import java.awt.Color
import java.awt.Graphics
import java.awt.Rectangle

class FixedLabelInlayRenderer(
    private val label: String,
    private val type: IssueType
) : EditorCustomElementRenderer {

    override fun calcWidthInPixels(inlay: Inlay<*>): Int {
        val editor = inlay.editor
        val font = editor.colorsScheme.getFont(EditorFontType.PLAIN)
        val fm = editor.contentComponent.getFontMetrics(font)
        return fm.stringWidth("  $label  ")
    }

    override fun paint(
        inlay: Inlay<*>,
        g: Graphics,
        r: Rectangle,
        textAttributes: TextAttributes
    ) {
        val editor = inlay.editor
        val font = editor.colorsScheme.getFont(EditorFontType.PLAIN)

        g.font = font
        g.color = colorFor(type)

        g.drawString(label, r.x + 6, r.y + r.height - 4)
    }

    private fun colorFor(type: IssueType): Color = when (type) {
        IssueType.HOTSPOT -> JBColor(
            Color(221, 87, 28),   // light theme red
            Color(252, 106, 3)      // dark theme red
        )
        IssueType.LEAK -> JBColor(
            Color(30, 136, 229),  // light theme blue
            Color(100, 181, 246)    // dark theme blue
        )
        IssueType.GHOST -> JBColor(
            Color(171,255,50),    // dark theme green
            Color(140,255,50)       // light theme green
        )
    }
}
