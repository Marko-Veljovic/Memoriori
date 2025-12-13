package com.github.markoveljovic.jetbrainshackaton.analysis.controller

import com.github.markoveljovic.jetbrainshackaton.analysis.pipeline.AnalysisPipeline
import com.intellij.psi.PsiFile

class AnalysisController {

    private val pipeline = AnalysisPipeline()

    fun analyze(file: PsiFile) = pipeline.analyze(file)
}
