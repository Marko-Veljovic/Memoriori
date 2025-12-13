package com.github.markoveljovic.jetbrainshackaton.analysis.detectors

import com.github.markoveljovic.jetbrainshackaton.analysis.model.*
import com.github.markoveljovic.jetbrainshackaton.analysis.util.isInsideLoop
import com.github.markoveljovic.jetbrainshackaton.analysis.util.location
import com.intellij.psi.PsiFile
import org.jetbrains.kotlin.psi.*

class HotAllocationDetector : Detector {

    override fun detect(file: PsiFile): List<CandidateFinding> {
        if (file !is KtFile) return emptyList()

        val findings = mutableListOf<CandidateFinding>()

        file.accept(object : KtTreeVisitorVoid() {
            override fun visitCallExpression(expression: KtCallExpression) {
                super.visitCallExpression(expression)

                if (expression.isInsideLoop()) {
                    findings += CandidateFinding(
                        type = FindingType.HOT_ALLOCATION,
                        severity = Severity.MEDIUM,
                        patternId = "ALLOCATION_IN_LOOP",
                        snippet = expression.text,
                        location = expression.location()
                    )
                }
            }
        })

        return findings
    }
}
