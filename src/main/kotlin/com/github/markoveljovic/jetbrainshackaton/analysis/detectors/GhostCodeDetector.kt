package com.github.markoveljovic.jetbrainshackaton.analysis.detectors

import com.github.markoveljovic.jetbrainshackaton.analysis.model.*
import com.github.markoveljovic.jetbrainshackaton.analysis.util.lineNumber
import com.intellij.psi.PsiFile
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.*
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import org.jetbrains.kotlin.psi.psiUtil.getParentOfType

class GhostCodeDetector : Detector {

    override fun detect(file: PsiFile): List<CandidateFinding> {
        if (file !is KtFile) return emptyList()

        val findings = mutableListOf<CandidateFinding>()

        file.accept(object : KtTreeVisitorVoid() {

            override fun visitProperty(property: KtProperty) {
                super.visitProperty(property)

                if (!property.isLocal) return
                val name = property.name ?: return
                val block = property.getParentOfType<KtBlockExpression>(true) ?: return

                val usages = block.collectDescendantsOfType<KtNameReferenceExpression> { ref ->
                    ref.getReferencedName() == name &&
                            ref.getParentOfType<KtProperty>(true) != property
                }

                if (usages.isEmpty()) {
                    findings += finding(
                        file,
                        property,
                        "unused-local-variable",
                        Severity.LOW
                    )
                }

                var outer = block.getParentOfType<KtBlockExpression>(true)
                while (outer != null) {
                    val shadowed = outer.statements
                        .filterIsInstance<KtProperty>()
                        .any { it.isLocal && it.name == name }

                    if (shadowed) {
                        findings += finding(
                            file,
                            property,
                            "shadowed-declaration",
                            Severity.LOW
                        )
                        break
                    }
                    outer = outer.getParentOfType(true)
                }
            }

            override fun visitNamedFunction(function: KtNamedFunction) {
                super.visitNamedFunction(function)

                if (!function.hasModifier(KtTokens.PRIVATE_KEYWORD)) return
                val name = function.name ?: return

                val calls = file.collectDescendantsOfType<KtCallExpression> {
                    it.calleeExpression?.text == name
                }

                if (calls.isEmpty()) {
                    findings += finding(
                        file,
                        function,
                        "unused-private-function",
                        Severity.MEDIUM
                    )
                }
            }

            override fun visitIfExpression(expression: KtIfExpression) {
                super.visitIfExpression(expression)

                val condition = expression.condition?.text ?: return

                if (condition == "false") {
                    findings += finding(
                        file,
                        expression,
                        "dead-code-if-false",
                        Severity.HIGH
                    )
                }

                if (condition == "true" && expression.`else` != null) {
                    findings += finding(
                        file,
                        expression,
                        "dead-code-else-branch",
                        Severity.MEDIUM
                    )
                }
            }

            override fun visitCallExpression(expression: KtCallExpression) {
                super.visitCallExpression(expression)

                val callee = expression.calleeExpression?.text ?: return
                val suspicious = listOf(
                    "addListener",
                    "addCallback",
                    "observe",
                    "register"
                )

                if (suspicious.any { callee.contains(it, ignoreCase = true) }) {
                    findings += finding(
                        file,
                        expression,
                        "potential-abandoned-listener",
                        Severity.MEDIUM
                    )
                }
            }

            override fun visitObjectDeclaration(declaration: KtObjectDeclaration) {
                super.visitObjectDeclaration(declaration)

                if (!declaration.isObjectLiteral()) {
                    findings += finding(
                        file,
                        declaration,
                        "long-lived-object-reference",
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
            type = FindingType.GHOST_CODE,
            severity = severity,
            patternId = patternId,
            snippet = element.text,
            location = CodeLocation(
                filePath = file.virtualFile.path,
                line = element.lineNumber()
            )
        )
}