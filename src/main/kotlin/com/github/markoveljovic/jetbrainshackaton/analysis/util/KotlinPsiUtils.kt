package com.github.markoveljovic.jetbrainshackaton.analysis.util

import com.intellij.psi.PsiElement
import org.jetbrains.kotlin.psi.*

fun PsiElement.isInsideLoop(): Boolean {
    return generateSequence(this.parent) { it.parent }
        .any {
            it is KtForExpression ||
                    it is KtWhileExpression ||
                    it is KtDoWhileExpression
        }
}

fun PsiElement.lineNumber(): Int {
    val file = containingFile ?: return -1
    val document = file.viewProvider.document ?: return -1
    return document.getLineNumber(textOffset) + 1
}
