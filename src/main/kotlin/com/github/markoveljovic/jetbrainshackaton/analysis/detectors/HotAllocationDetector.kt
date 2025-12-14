package com.github.markoveljovic.jetbrainshackaton.analysis.detectors

import com.github.markoveljovic.jetbrainshackaton.analysis.model.*
import com.github.markoveljovic.jetbrainshackaton.analysis.util.isInsideLoop
import com.github.markoveljovic.jetbrainshackaton.analysis.util.lineNumber
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.*

class HotAllocationDetector : Detector {

    override fun detect(file: PsiFile): List<CandidateFinding> {
        // Radi samo za Kotlin fajlove
        if (file !is KtFile) return emptyList()

        val findings = mutableListOf<CandidateFinding>()

        file.accept(object : KtTreeVisitorVoid() {

            /* 1️⃣ Object creation inside loop
               5️⃣ Temporary objects (Pair / Triple) */
            override fun visitCallExpression(expression: KtCallExpression) {
                super.visitCallExpression(expression)

                if (expression.isInsideLoop()) {
                    findings += finding(
                        file,
                        expression,
                        "object-allocation-in-loop",
                        Severity.MEDIUM
                    )
                }

                val callee = expression.calleeExpression?.text
                if (callee == "Pair" || callee == "Triple") {
                    findings += finding(
                        file,
                        expression,
                        "temporary-object",
                        Severity.LOW
                    )
                }
            }

            /* 3️⃣ String concatenation in loop */
            override fun visitBinaryExpression(expression: KtBinaryExpression) {
                super.visitBinaryExpression(expression)

                if (expression.operationToken == KtTokens.PLUS &&
                    expression.isInsideLoop()
                ) {
                    findings += finding(
                        file,
                        expression,
                        "string-concatenation-in-loop",
                        Severity.HIGH
                    )
                }
            }

            /* 2️⃣ Heavy collections for small workloads */
            override fun visitProperty(property: KtProperty) {
                super.visitProperty(property)

                val typeText = property.typeReference?.text ?: return
                val heavyTypes = listOf(
                    "ArrayList",
                    "HashMap",
                    "MutableList",
                    "MutableMap"
                )

                if (heavyTypes.any { typeText.contains(it) } &&
                    property.isInsideLoop()
                ) {
                    findings += finding(
                        file,
                        property,
                        "heavy-collection-in-loop",
                        Severity.MEDIUM
                    )
                }
            }

            /* 4️⃣ Boxing / unboxing */
            override fun visitTypeReference(typeReference: KtTypeReference) {
                super.visitTypeReference(typeReference)

                val boxedTypes = setOf(
                    "Int?",
                    "Long?",
                    "Double?",
                    "Float?",
                    "Boolean?"
                )

                if (boxedTypes.contains(typeReference.text)) {
                    findings += finding(
                        file,
                        typeReference,
                        "boxing-unboxing",
                        Severity.LOW
                    )
                }
            }
        })

        return findings
    }

    private fun finding(
        file: KtFile,
        element: PsiElement,
        patternId: String,
        severity: Severity
    ): CandidateFinding {
        return CandidateFinding(
            type = FindingType.HOT_ALLOCATION,
            severity = severity,
            patternId = patternId,
            snippet = element.text,
            location = CodeLocation(
                filePath = file.virtualFile.path,
                line = element.lineNumber()
            )
        )
    }
}
