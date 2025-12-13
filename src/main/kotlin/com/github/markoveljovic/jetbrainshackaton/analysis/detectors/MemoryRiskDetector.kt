package com.github.markoveljovic.jetbrainshackaton.analysis.detectors

import com.github.markoveljovic.jetbrainshackaton.analysis.model.CandidateFinding
import com.intellij.psi.PsiFile

class MemoryRiskDetector : Detector {
    override fun detect(file: PsiFile): List<CandidateFinding> = emptyList()
}
