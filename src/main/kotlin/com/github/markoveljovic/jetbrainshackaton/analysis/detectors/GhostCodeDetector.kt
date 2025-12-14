package com.github.markoveljovic.jetbrainshackaton.analysis.detectors

import com.github.markoveljovic.jetbrainshackaton.analysis.model.*
import com.github.markoveljovic.jetbrainshackaton.analysis.util.lineNumber
import com.intellij.psi.PsiFile
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.*

class GhostCodeDetector : Detector {

    override fun detect(file: PsiFile): List<CandidateFinding> {
        if (file !is KtFile) return emptyList()

        val findings = mutableListOf<CandidateFinding>()

        file.accept(object : KtTreeVisitorVoid() {

            /* ---------------------------------------------------
             * 1️⃣ Unused local variables (heuristic)
             * --------------------------------------------------- */
            override fun visitProperty(property: KtProperty) {
                super.visitProperty(property)

                if (property.isLocal &&
                    property.initializer != null &&
                    property.nameIdentifier != null
                ) {
                    val name = property.name ?: return
                    val scopeText = property.parent.text

                    val occurrences = Regex("\\b$name\\b").findAll(scopeText).count()

                    if (occurrences <= 1) {
                        findings += finding(
                            file,
                            property,
                            "unused-local-variable",
                            Severity.LOW
                        )
                    }
                }
            }


            /* ---------------------------------------------------
             * 2️⃣ Unused private functions (heuristic)
             * --------------------------------------------------- */
            override fun visitNamedFunction(function: KtNamedFunction) {
                super.visitNamedFunction(function)

                if (!function.hasModifier(KtTokens.PRIVATE_KEYWORD)) return
                val name = function.name ?: return

                val fileText = file.text
                if (fileText.indexOf(name) == fileText.lastIndexOf(name)) {
                    findings += finding(
                        file,
                        function,
                        "unused-private-function",
                        Severity.MEDIUM
                    )
                }
            }

            /* ---------------------------------------------------
             * 3️⃣ Dead code blocks
             * --------------------------------------------------- */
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

            /* ---------------------------------------------------
             * 4️⃣ Abandoned listeners / callbacks
             * --------------------------------------------------- */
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

            /* ---------------------------------------------------
             * 5️⃣ Shadowed / legacy declarations
             * --------------------------------------------------- */
            override fun visitNamedDeclaration(declaration: KtNamedDeclaration) {
                super.visitNamedDeclaration(declaration)

                val name = declaration.name ?: return
                val parent = declaration.parent

                if (parent is KtBlockExpression) {
                    val sameNames = parent.statements
                        .filterIsInstance<KtNamedDeclaration>()
                        .count { it.name == name }

                    if (sameNames > 1) {
                        findings += finding(
                            file,
                            declaration,
                            "shadowed-declaration",
                            Severity.LOW
                        )
                    }
                }
            }

            /* ---------------------------------------------------
             * 6️⃣ Zombie references (long-lived objects)
             * --------------------------------------------------- */
            override fun visitObjectDeclaration(declaration: KtObjectDeclaration) {
                super.visitObjectDeclaration(declaration)

                if (declaration.isCompanion() || declaration.isObjectLiteral()) {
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
    ): CandidateFinding {
        return CandidateFinding(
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
}
