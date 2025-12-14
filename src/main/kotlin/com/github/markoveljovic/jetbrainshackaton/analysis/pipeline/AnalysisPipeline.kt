package com.github.markoveljovic.jetbrainshackaton.analysis.pipeline

import com.github.markoveljovic.jetbrainshackaton.analysis.detectors.*
import com.github.markoveljovic.jetbrainshackaton.analysis.model.CandidateFinding
import com.intellij.psi.PsiFile

class AnalysisPipeline {

    private val detectors = listOf(
        HotAllocationDetector(),
        GhostCodeDetector(),
        MemoryRiskDetector()
    )

    fun run(file: PsiFile): List<CandidateFinding> {
        return detectors.flatMap { detector ->
            detector.detect(file)
        }
    }
}
