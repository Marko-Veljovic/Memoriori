package com.github.markoveljovic.jetbrainshackaton.analysis.detectors

import com.github.markoveljovic.jetbrainshackaton.analysis.model.*
import com.github.markoveljovic.jetbrainshackaton.analysis.util.lineNumber
import com.intellij.psi.PsiFile
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.*
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import org.jetbrains.kotlin.psi.psiUtil.getParentOfType

class MemoryRiskDetector : Detector {

    override fun detect(file: PsiFile): List<CandidateFinding> {
        if (file !is KtFile) return emptyList()

        val findings = mutableListOf<CandidateFinding>()

        file.accept(object : KtTreeVisitorVoid() {

            override fun visitProperty(property: KtProperty) {
                super.visitProperty(property)

                if (property.isLocal) return

                val init = property.initializer
                val typeText = property.typeReference?.text.orEmpty()

                val isMutableCollection =
                    typeText.contains("Mutable") ||
                            typeText.contains("List") ||
                            typeText.contains("Map") ||
                            init is KtCallExpression &&
                            init.calleeExpression?.text in setOf(
                        "mutableListOf",
                        "arrayListOf",
                        "hashMapOf",
                        "mutableMapOf"
                    )

                if (isMutableCollection) {
                    findings += finding(
                        file,
                        property,
                        "growing-collection",
                        Severity.MEDIUM
                    )
                }

                if (init is KtNameReferenceExpression &&
                    init.getReferencedName() == "GlobalScope"
                ) {
                    findings += finding(
                        file,
                        property,
                        "unbounded-coroutine-scope",
                        Severity.HIGH
                    )
                }

                if (init is KtCallExpression &&
                    init.calleeExpression?.text == "CoroutineScope"
                ) {
                    findings += finding(
                        file,
                        property,
                        "unbounded-coroutine-scope",
                        Severity.HIGH
                    )
                }
            }

            override fun visitCallExpression(expression: KtCallExpression) {
                super.visitCallExpression(expression)

                val callee = expression.calleeExpression?.text ?: return
                val suspicious = listOf(
                    "addListener",
                    "addObserver",
                    "observe",
                    "register"
                )

                if (suspicious.any { callee.contains(it, ignoreCase = true) }) {
                    findings += finding(
                        file,
                        expression,
                        "listener-not-removed",
                        Severity.HIGH
                    )
                }
            }

            override fun visitObjectDeclaration(declaration: KtObjectDeclaration) {
                super.visitObjectDeclaration(declaration)

                // hvata: object X {}, companion object {}
                // ignoriše: object : Interface {}
                if (!declaration.isObjectLiteral()) {
                    findings += finding(
                        file,
                        declaration,
                        "static-reference",
                        Severity.HIGH
                    )
                }
            }

            override fun visitNamedFunction(function: KtNamedFunction) {
                super.visitNamedFunction(function)

                if (function.hasModifier(KtTokens.SUSPEND_KEYWORD)) return
                val body = function.bodyExpression ?: return

                val launches = body.collectDescendantsOfType<KtCallExpression> {
                    val callee = it.calleeExpression?.text
                    callee == "launch" || callee == "async"
                }

                if (launches.isNotEmpty()) {
                    findings += finding(
                        file,
                        function,
                        "background-task-without-lifecycle",
                        Severity.MEDIUM
                    )
                }
            }
        })

        return findings
    }

    private fun finding(
        file: KtFile,
        element: KtElement,
        patternId: String,
        severity: Severity
    ): CandidateFinding =
        CandidateFinding(
            type = FindingType.MEMORY_RISK,
            severity = severity,
            patternId = patternId,
            snippet = element.text,
            location = CodeLocation(
                filePath = file.virtualFile.path,
                line = element.lineNumber()
            )
        )
}