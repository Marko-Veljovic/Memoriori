package com.github.markoveljovic.jetbrainshackaton.analysis.pipeline

import com.github.markoveljovic.jetbrainshackaton.analysis.detectors.*
import com.github.markoveljovic.jetbrainshackaton.analysis.model.CandidateFinding
import com.intellij.psi.PsiFile

class AnalysisPipeline {

    private val detectors: List<Detector> = listOf(
        HotAllocationDetector(),
        GhostCodeDetector(),
        MemoryRiskDetector()
    )

    fun analyze(file: PsiFile): List<CandidateFinding> =
        detectors.flatMap { it.detect(file) }
}
