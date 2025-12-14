package com.github.markoveljovic.jetbrainshackaton.analysis.detectors
import com.github.markoveljovic.jetbrainshackaton.ai.AIReasoner
import com.github.markoveljovic.jetbrainshackaton.analysis.model.CandidateFinding
import com.github.markoveljovic.jetbrainshackaton.analysis.model.CodeLocation
import com.github.markoveljovic.jetbrainshackaton.analysis.model.FindingType
import com.github.markoveljovic.jetbrainshackaton.analysis.model.Severity
import com.github.markoveljovic.jetbrainshackaton.toolWindow.MemoryAIOutputService
import com.intellij.codeInspection.*
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.wm.ToolWindowManager
import com.intellij.psi.*
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.PsiDocumentManager

class InnerClassOuterLeakInspection : LocalInspectionTool() {

    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        return object : JavaElementVisitor() {

            override fun visitNewExpression(expression: PsiNewExpression) {
                val cls = expression.classReference?.resolve() as? PsiClass ?: return
                if (cls.qualifiedName != "java.lang.Thread") return

                val runnableExpr = expression.argumentList?.expressions?.firstOrNull() ?: return
                val runnableClass = resolveRunnableClass(runnableExpr) ?: return

                if (capturesEnclosingInstance(runnableClass)) {
                    holder.registerProblem(
                        runnableExpr,
                        "Task captures enclosing instance; may leak in long-lived threads",
                        ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
                        MakeInnerRunnableStaticQuickFix(),
                        AskAIMemoryQuickFix()
                    )
                }
            }

            override fun visitMethodCallExpression(expression: PsiMethodCallExpression) {
                // Keep your simple executor detection for now
                val method = expression.resolveMethod() ?: return
                val owner = method.containingClass?.qualifiedName ?: return
                val name = method.name
                val isExecutorCall =
                    owner.startsWith("java.util.concurrent.") &&
                            (name == "submit" || name == "execute" || name == "schedule" || name == "scheduleAtFixedRate")

                if (!isExecutorCall) return

                val runnableExpr = expression.argumentList.expressions.firstOrNull() ?: return
                val runnableClass = resolveRunnableClass(runnableExpr) ?: return

                if (capturesEnclosingInstance(runnableClass)) {
                    holder.registerProblem(
                        runnableExpr,
                        "Task captures enclosing instance; may leak when submitted to an executor",
                        ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
                        MakeInnerRunnableStaticQuickFix(),
                        AskAIMemoryQuickFix()
                    )
                }
            }
        }
    }

    private fun resolveRunnableClass(expr: PsiExpression): PsiClass? {
        return when (expr) {
            is PsiNewExpression -> expr.anonymousClass ?: (expr.classReference?.resolve() as? PsiClass)

            is PsiReferenceExpression -> {
                when (val target = expr.resolve()) {
                    is PsiVariable -> {
                        val init = target.initializer
                        if (init is PsiNewExpression) init.anonymousClass ?: (init.classReference?.resolve() as? PsiClass)
                        else null
                    }
                    else -> null
                }
            }

            else -> null
        }
    }

    /**
     * True if this Runnable/Callable class will keep an enclosing instance alive.
     *
     * - Member inner classes: containingClass != null and not static => captures outer (classic Java this$0)
     * - Anonymous/local classes: may not have containingClass set => we detect capture by finding references
     *   to fields/methods of the nearest enclosing class.
     */
    private fun capturesEnclosingInstance(taskClass: PsiClass): Boolean {
        // Case 1: member inner class (your original logic)
        val containing = taskClass.containingClass
        if (containing != null && !taskClass.hasModifierProperty(PsiModifier.STATIC)) {
            return true
        }

        // Case 2: anonymous or local class: find nearest enclosing class *outside* the task class
        val enclosingClass = PsiTreeUtil.getParentOfType(taskClass, PsiClass::class.java, true) ?: return false

        // Scan references inside the task class and see if any resolve to members on enclosingClass
        val refs = PsiTreeUtil.findChildrenOfType(taskClass, PsiReferenceExpression::class.java)
        for (ref in refs) {
            when (val resolved = ref.resolve()) {
                is PsiField -> if (resolved.containingClass == enclosingClass) return true
                is PsiMethod -> if (resolved.containingClass == enclosingClass) return true
            }
        }

        return false
    }
}

class MakeInnerRunnableStaticQuickFix : LocalQuickFix {
    override fun getFamilyName() = "Make task not capture outer instance"

    override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
        val element = descriptor.psiElement

        // Find the class that implements Runnable/Callable (works for member, local, and anonymous)
        val taskClass = PsiTreeUtil.getParentOfType(element, PsiClass::class.java) ?: return

        // If it's anonymous, we can't just "make it static".
        // Suggesting a full refactor (extract to static nested class) is better.
        if (taskClass is PsiAnonymousClass) {
            // Minimal: show a hint via a problem description (no-op fix)
            // If you want an actual fix here, we can implement "Extract to named class" next.
            return
        }

        // For member inner classes, make it static (your original behavior)
        taskClass.containingClass ?: return
        if (taskClass.hasModifierProperty(PsiModifier.STATIC)) return

        val modifierList = taskClass.modifierList ?: return
        modifierList.setModifierProperty(PsiModifier.STATIC, true)

        // NOTE: After making it static, references to outer fields (e.g. "data") will break.
        // Next step (we can implement): detect captured outer fields + add constructor params + rewrite usages.
    }
}

class AskAIMemoryQuickFix : LocalQuickFix {
    override fun getFamilyName(): String = "Ask MemoryAI for guidance (prepare prompt)"

    override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
        val element = descriptor.psiElement ?: return

        // Build a CandidateFinding-like prompt as requested
        val file = element.containingFile?.virtualFile ?: return
        val (line, snippet) = computeLineAndSnippet(element)

        val finding = CandidateFinding(
            type = FindingType.MEMORY_RISK,
            severity = Severity.MEDIUM,
            patternId = "outer class reference overused",
            snippet = snippet,
            location = CodeLocation(
                filePath = file.path,
                line = line
            )
        )

        val reasoner = AIReasoner()

        // Prepare prompt preview for confirmation
        val preview = StringBuilder()
            .append("Pattern: ").append(finding.patternId).append('\n')
            .append("Severity: ").append(finding.severity).append('\n')
            .append("File: ").append(finding.location.filePath).append(":").append(finding.location.line).append('\n')
            .append("\nCode:\n").append(snippet.take(400)).toString()

        val result = Messages.showYesNoDialog(
            project,
            "Send this prompt to MemoryAI?\n\n$preview",
            "Confirm AI Prompt",
            Messages.getQuestionIcon()
        )

        if (result != Messages.YES) return

        // Run AI call off the EDT
        ApplicationManager.getApplication().executeOnPooledThread {
            val explanation = try {
                reasoner.explain(finding)
            } catch (t: Throwable) {
                "AI request failed: ${'$'}{t.message}"
            }

            // Show in MemoryAI tool window
            ApplicationManager.getApplication().invokeLater({
                val service = project.getService(MemoryAIOutputService::class.java)
                val header = "🔍 Pattern: ${'$'}{finding.patternId}\n\n"
                service?.setText(header + explanation)
                ToolWindowManager.getInstance(project).getToolWindow("MemoryAI")?.activate(null, true)
            }, ModalityState.NON_MODAL)
        }
    }

    private fun computeLineAndSnippet(element: PsiElement): Pair<Int, String> {
        val psiFile = element.containingFile ?: return Pair(0, element.text)
        val project = element.project
        val doc = PsiDocumentManager.getInstance(project).getDocument(psiFile)
        return if (doc != null) {
            val start = element.textRange.startOffset
            val line = doc.getLineNumber(start) + 1
            val text = element.text.trim().ifEmpty {
                val end = minOf(start + 200, psiFile.textLength)
                psiFile.text.substring(start, end)
            }
            Pair(line, text)
        } else Pair(0, element.text)
    }
}
