package com.github.markoveljovic.jetbrainshackaton.analysis.controller

import com.github.markoveljovic.jetbrainshackaton.ai.AIReasoner
import com.github.markoveljovic.jetbrainshackaton.analysis.pipeline.AnalysisPipeline
import com.intellij.psi.PsiFile

class AnalysisController {

    private val pipeline = AnalysisPipeline()
    private val ai = AIReasoner()

    fun analyze(file: PsiFile): List<Pair<String, String>> {
        val findings = pipeline.run(file)

        return findings.map { finding ->
            val explanation = ai.explain(finding)
            finding.patternId to explanation
        }
    }
}
