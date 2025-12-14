package com.github.markoveljovic.jetbrainshackaton.analysis.detectors

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.psi.PsiElementVisitor
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.*

class MemoryRiskInspection : LocalInspectionTool() {
    override fun getShortName() = "MemoryRisk"
    override fun getDisplayName() = "Potential memory risk"
    override fun getGroupDisplayName() = "Memory Safety"

    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        return object : KtVisitorVoid() {

            // 1) Growing collections (non-local)
            override fun visitProperty(property: KtProperty) {
                super.visitProperty(property)
                val typeText = property.typeReference?.text ?: ""
                val risky = listOf("MutableList", "ArrayList", "MutableMap", "HashMap")
                if (!property.isLocal && risky.any { it in typeText }) {
                    holder.registerProblem(
                        property.nameIdentifier ?: property,
                        "Growing collection stored in a long-lived property",
                        ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
                        AskAIMemoryQuickFix()
                    )
                }

                // 4) Unbounded coroutine scopes in initializers
                val initText = property.initializer?.text
                if (initText != null && (initText.contains("GlobalScope") || initText.contains("CoroutineScope"))) {
                    holder.registerProblem(
                        property.nameIdentifier ?: property,
                        "Unbounded coroutine scope kept as a property",
                        ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
                        AskAIMemoryQuickFix()
                    )
                }
            }

            // 2) Listeners/observers that may never be removed
            override fun visitCallExpression(expression: KtCallExpression) {
                super.visitCallExpression(expression)
                val callee = expression.calleeExpression?.text ?: return
                val addCalls = listOf("addListener", "addObserver", "observe", "register")
                if (addCalls.any { callee.contains(it, ignoreCase = true) }) {
                    holder.registerProblem(
                        expression.calleeExpression ?: expression,
                        "Listener/observer registration may not be removed",
                        ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
                        AskAIMemoryQuickFix()
                    )
                }
            }

            // 3) Static-like references (objects/companions)
            override fun visitObjectDeclaration(declaration: KtObjectDeclaration) {
                super.visitObjectDeclaration(declaration)
                if (declaration.isCompanion() || declaration.isObjectLiteral()) {
                    holder.registerProblem(
                        declaration.nameIdentifier ?: declaration,
                        "Static-like object may hold long-lived references",
                        ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
                        AskAIMemoryQuickFix()
                    )
                }
            }

            // 5) Background tasks without lifecycle (non-suspend)
            override fun visitNamedFunction(function: KtNamedFunction) {
                super.visitNamedFunction(function)
                val bodyText = function.bodyExpression?.text ?: return
                val riskyCalls = listOf("launch", "async", "thread", "Timer")
                if (!function.hasModifier(KtTokens.SUSPEND_KEYWORD) && riskyCalls.any { it in bodyText }) {
                    holder.registerProblem(
                        function.nameIdentifier ?: function,
                        "Background task without lifecycle management",
                        ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
                        AskAIMemoryQuickFix()
                    )
                }
            }
        }
    }
}
