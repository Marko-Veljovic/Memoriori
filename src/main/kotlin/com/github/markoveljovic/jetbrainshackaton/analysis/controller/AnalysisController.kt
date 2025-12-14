package com.github.markoveljovic.jetbrainshackaton.analysis.controller

import com.github.markoveljovic.jetbrainshackaton.ai.AIReasoner
import com.github.markoveljovic.jetbrainshackaton.analysis.pipeline.AnalysisPipeline
import com.github.markoveljovic.jetbrainshackaton.analysis.model.CandidateFinding
import com.github.markoveljovic.jetbrainshackaton.analysis.model.FindingType
import com.github.markoveljovic.jetbrainshackaton.editor.IssueType
import com.intellij.openapi.application.ReadAction
import com.intellij.psi.PsiFile

class AnalysisController {

    private val pipeline = AnalysisPipeline()
    private val ai = AIReasoner()

    fun analyze(
        file: PsiFile,
        enabled: Set<IssueType>
    ): List<CandidateFinding> {

        return ReadAction.compute<List<CandidateFinding>, Throwable> {
            pipeline.run(file)
                .filter { finding ->
                    isEnabled(finding, enabled)
                }
        }
    }

    private fun isEnabled(
        finding: CandidateFinding,
        enabled: Set<IssueType>
    ): Boolean =
        when (finding.type) {
            FindingType.HOT_ALLOCATION ->
                IssueType.HOTSPOT in enabled

            FindingType.MEMORY_RISK ->
                IssueType.LEAK in enabled

            FindingType.GHOST_CODE ->
                IssueType.GHOST in enabled
        }
}
