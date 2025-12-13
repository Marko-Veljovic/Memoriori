package com.github.markoveljovic.jetbrainshackaton.analysis.detectors

import com.github.markoveljovic.jetbrainshackaton.analysis.model.CandidateFinding
import com.github.markoveljovic.jetbrainshackaton.analysis.model.FindingType
import org.jetbrains.uast.UElement

interface CandidateDetector {

    /**
     * Called for each visited UAST node.
     * Returns zero or more candidate findings.
     */
    fun visit(node: UElement): List<CandidateFinding>

    /**
     * Declares which high-level finding types this detector produces.
     */
    fun supportedTypes(): Set<FindingType>
}
