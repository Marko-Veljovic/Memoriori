package com.github.markoveljovic.jetbrainshackaton.analysis.detectors

import com.github.markoveljovic.jetbrainshackaton.analysis.model.*
import com.github.markoveljovic.jetbrainshackaton.analysis.util.lineNumber
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.*
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import org.jetbrains.kotlin.psi.psiUtil.getParentOfType

class HotAllocationDetector : Detector {

    override fun detect(file: PsiFile): List<CandidateFinding> {
        if (file !is KtFile) return emptyList()

        val findings = mutableListOf<CandidateFinding>()

        file.accept(object : KtTreeVisitorVoid() {

            override fun visitCallExpression(expression: KtCallExpression) {
                super.visitCallExpression(expression)

                val callee = expression.calleeExpression?.text ?: return

                // Temporary objects
                if (callee == "Pair" || callee == "Triple") {
                    findings += finding(
                        file,
                        expression,
                        "temporary-object",
                        Severity.LOW
                    )
                }

                // Allocation inside loop (classic + lambda loops)
                if (isInKotlinLoop(expression) && isLikelyAllocation(expression)) {
                    findings += finding(
                        file,
                        expression,
                        "object-allocation-in-loop",
                        Severity.HIGH
                    )
                }
            }

            override fun visitBinaryExpression(expression: KtBinaryExpression) {
                super.visitBinaryExpression(expression)

                if (!isInKotlinLoop(expression)) return

                if (expression.operationToken == KtTokens.PLUS ||
                    expression.operationToken == KtTokens.PLUSEQ
                ) {
                    if (looksLikeStringConcat(expression)) {
                        findings += finding(
                            file,
                            expression,
                            "string-concatenation-in-loop",
                            Severity.HIGH
                        )
                    }
                }
            }

            override fun visitProperty(property: KtProperty) {
                super.visitProperty(property)

                if (!property.isLocal) return
                val name = property.name ?: return

                val initializer = property.initializer as? KtCallExpression ?: return
                val callee = initializer.calleeExpression?.text ?: return

                if (callee !in HEAVY_COLLECTION_CTORS) return

                val block = property.getParentOfType<KtBlockExpression>(true) ?: return
                val writes = countCollectionWrites(block, name)

                if (writes in 1..3) {
                    findings += finding(
                        file,
                        property,
                        "heavy-collection-for-small-workload",
                        Severity.MEDIUM
                    )
                }
            }

            override fun visitTypeReference(typeReference: KtTypeReference) {
                super.visitTypeReference(typeReference)

                if (typeReference.text in BOXED_NULLABLE_PRIMITIVES) {
                    val sev =
                        if (isInKotlinLoop(typeReference)) Severity.MEDIUM else Severity.LOW

                    findings += finding(
                        file,
                        typeReference,
                        "boxing-unboxing",
                        sev
                    )
                }
            }

            override fun visitDotQualifiedExpression(expression: KtDotQualifiedExpression) {
                super.visitDotQualifiedExpression(expression)

                if (looksLikeTempCollectionChain(expression)) {
                    val sev =
                        if (isInKotlinLoop(expression)) Severity.HIGH else Severity.MEDIUM

                    findings += finding(
                        file,
                        expression,
                        "temporary-collections-chain",
                        sev
                    )
                }
            }
        })

        return findings
    }


     // ===== HEURISTICS =====

    private fun isInKotlinLoop(element: PsiElement): Boolean {
        if (element.getParentOfType<KtLoopExpression>(true) != null) return true

        val call = element.getParentOfType<KtCallExpression>(true) ?: return false
        val callee = call.calleeExpression?.text ?: return false
        return callee in LAMBDA_LOOP_CALLS
    }

    private fun isLikelyAllocation(call: KtCallExpression): Boolean {
        val callee = call.calleeExpression?.text ?: return false
        if (callee in NON_ALLOCATING_CALLS) return false
        if (callee.firstOrNull()?.isUpperCase() == true) return true
        return callee in COMMON_ALLOCATORS
    }

    private fun looksLikeStringConcat(expr: KtBinaryExpression): Boolean {
        val l = expr.left?.text.orEmpty()
        val r = expr.right?.text.orEmpty()
        return l.contains("\"") || r.contains("\"") || l.contains("\$") || r.contains("\$")
    }

    private fun looksLikeTempCollectionChain(expr: KtDotQualifiedExpression): Boolean {
        val text = expr.text
        if (text.contains(".asSequence()")) return false
        return CHAIN_OPS.any { text.contains(".$it(") } &&
                MATERIALIZE_OPS.any { text.contains(".$it(") || text.endsWith(".$it()") }
    }

    private fun countCollectionWrites(block: KtBlockExpression, name: String): Int {
        var count = 0

        count += block.collectDescendantsOfType<KtBinaryExpression> {
            it.operationToken == KtTokens.EQ &&
                    it.left?.text?.startsWith("$name[") == true
        }.size

        count += block.collectDescendantsOfType<KtCallExpression> {
            val callee = it.calleeExpression?.text ?: return@collectDescendantsOfType false
            val receiver =
                (it.parent as? KtDotQualifiedExpression)?.receiverExpression?.text
            receiver == name && callee in COLLECTION_WRITE_CALLS
        }.size

        return count
    }

    private fun finding(
        file: KtFile,
        element: PsiElement,
        patternId: String,
        severity: Severity
    ): CandidateFinding =
        CandidateFinding(
            type = FindingType.HOT_ALLOCATION,
            severity = severity,
            patternId = patternId,
            snippet = element.text,
            location = CodeLocation(
                filePath = file.virtualFile.path,
                line = element.lineNumber()
            )
        )

    private companion object {
        private val BOXED_NULLABLE_PRIMITIVES =
            setOf("Int?", "Long?", "Double?", "Float?", "Boolean?")

        private val LAMBDA_LOOP_CALLS =
            setOf("forEach", "repeat")

        private val COMMON_ALLOCATORS =
            setOf(
                "Regex", "StringBuilder",
                "listOf", "mapOf", "setOf",
                "mutableListOf", "mutableMapOf",
                "hashMapOf", "arrayListOf"
            )

        private val NON_ALLOCATING_CALLS =
            setOf("println", "print", "require", "check", "error")

        private val HEAVY_COLLECTION_CTORS =
            setOf("HashMap", "ArrayList", "LinkedHashMap", "MutableMap", "MutableList")

        private val COLLECTION_WRITE_CALLS =
            setOf("put", "add", "addAll", "getOrPut")

        private val CHAIN_OPS =
            setOf("map", "filter", "flatMap", "mapNotNull", "distinct", "sorted")

        private val MATERIALIZE_OPS =
            setOf("toList", "toMutableList")
    }
}