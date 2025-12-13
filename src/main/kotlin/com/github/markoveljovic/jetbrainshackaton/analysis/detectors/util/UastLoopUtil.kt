package com.github.markoveljovic.jetbrainshackaton.analysis.detectors.util

import org.jetbrains.uast.*

fun UElement.isInsideLoop(): Boolean {
    var p = this.uastParent
    while (p != null) {
        if (
            p is UForExpression ||
            p is UWhileExpression ||
            p is UDoWhileExpression ||
            p is UForEachExpression
        ) {
            return true
        }
        p = p.uastParent
    }
    return false
}
