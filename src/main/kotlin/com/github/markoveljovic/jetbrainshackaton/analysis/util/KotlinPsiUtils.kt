package com.github.markoveljovic.jetbrainshackaton.analysis.util

import com.github.markoveljovic.jetbrainshackaton.analysis.model.CodeLocation
import com.intellij.psi.PsiElement
import org.jetbrains.kotlin.psi.*

fun PsiElement.isInsideLoop(): Boolean {
    var p = parent
    while (p != null) {
        if (p is KtForExpression || p is KtWhileExpression || p is KtDoWhileExpression) {
            return true
        }
        p = p.parent
    }
    return false
}

fun PsiElement.location(): CodeLocation {
    val file = containingFile
    val doc = file.viewProvider.document
    val line = doc?.getLineNumber(textOffset)?.plus(1) ?: -1

    return CodeLocation(
        filePath = file.virtualFile?.path ?: "<unknown>",
        line = line
    )
}
