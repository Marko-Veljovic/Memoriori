package com.github.markoveljovic.jetbrainshackaton.analysis.detectors

import com.github.markoveljovic.jetbrainshackaton.analysis.detectors.util.isInsideLoop
import com.github.markoveljovic.jetbrainshackaton.analysis.model.*
import org.jetbrains.uast.*

class HotAllocationDetector : CandidateDetector {

    override fun visit(node: UElement): List<CandidateFinding> {
        if (node !is UCallExpression) return emptyList()
        if (!node.isInsideLoop()) return emptyList()

        val psi = node.sourcePsi ?: return emptyList()
        val file = psi.containingFile ?: return emptyList()
        val doc = file.viewProvider.document ?: return emptyList()

        val line = doc.getLineNumber(psi.textOffset) + 1

        return listOf(
            CandidateFinding(
                type = FindingType.HOT_ALLOCATION,
                patternId = "NEW_IN_LOOP",
                snippet = node.asSourceString(),
                language = when (node.sourcePsi?.language?.id) {
                    "kotlin" -> Language.KOTLIN
                    else -> Language.JAVA
                }
                ,
                location = CodeLocation(
                    filePath = file.virtualFile?.path ?: "<unknown>",
                    line = line,
                    column = 0
                ),
                contextHint = "Object is created inside a loop body"
            )
        )
    }

    override fun supportedTypes() =
        setOf(FindingType.HOT_ALLOCATION)
}
