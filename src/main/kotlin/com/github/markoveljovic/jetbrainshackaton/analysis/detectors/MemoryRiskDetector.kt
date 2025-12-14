package com.github.markoveljovic.jetbrainshackaton.analysis.detectors

import com.github.markoveljovic.jetbrainshackaton.analysis.model.*
import com.github.markoveljovic.jetbrainshackaton.analysis.util.lineNumber
import com.intellij.psi.PsiFile
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.*

class MemoryRiskDetector : Detector {

    override fun detect(file: PsiFile): List<CandidateFinding> {
        if (file !is KtFile) return emptyList()

        val findings = mutableListOf<CandidateFinding>()

        file.accept(object : KtTreeVisitorVoid() {

            /* ---------------------------------------------------
             * 1️⃣ Growing collections
             * 4️⃣ Unbounded coroutine scopes
             * --------------------------------------------------- */
            override fun visitProperty(property: KtProperty) {
                super.visitProperty(property)

                val typeText = property.typeReference?.text ?: ""

                val riskyCollections = listOf(
                    "MutableList",
                    "ArrayList",
                    "MutableMap",
                    "HashMap"
                )

                if (riskyCollections.any { typeText.contains(it) } &&
                    !property.isLocal
                ) {
                    findings += finding(
                        file,
                        property,
                        "growing-collection",
                        Severity.MEDIUM
                    )
                }

                val initializer = property.initializer?.text ?: return

                if (initializer.contains("GlobalScope") ||
                    initializer.contains("CoroutineScope")
                ) {
                    findings += finding(
                        file,
                        property,
                        "unbounded-coroutine-scope",
                        Severity.HIGH
                    )
                }
            }

            /* ---------------------------------------------------
             * 2️⃣ Listeners / observers never removed
             * --------------------------------------------------- */
            override fun visitCallExpression(expression: KtCallExpression) {
                super.visitCallExpression(expression)

                val callee = expression.calleeExpression?.text ?: return
                val addCalls = listOf(
                    "addListener",
                    "addObserver",
                    "observe",
                    "register"
                )

                if (addCalls.any { callee.contains(it, ignoreCase = true) }) {
                    findings += finding(
                        file,
                        expression,
                        "listener-not-removed",
                        Severity.HIGH
                    )
                }
            }

            /* ---------------------------------------------------
             * 3️⃣ Static-like references
             * --------------------------------------------------- */
            override fun visitObjectDeclaration(declaration: KtObjectDeclaration) {
                super.visitObjectDeclaration(declaration)

                if (declaration.isCompanion() || declaration.isObjectLiteral()) {
                    findings += finding(
                        file,
                        declaration,
                        "static-reference",
                        Severity.HIGH
                    )
                }
            }

            /* ---------------------------------------------------
             * 5️⃣ Background tasks without lifecycle
             * --------------------------------------------------- */
            override fun visitNamedFunction(function: KtNamedFunction) {
                super.visitNamedFunction(function)

                val bodyText = function.bodyExpression?.text ?: return
                val riskyCalls = listOf(
                    "launch",
                    "async",
                    "thread",
                    "Timer"
                )

                if (riskyCalls.any { bodyText.contains(it) } &&
                    !function.hasModifier(KtTokens.SUSPEND_KEYWORD)
                ) {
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
    ): CandidateFinding {
        return CandidateFinding(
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
}
