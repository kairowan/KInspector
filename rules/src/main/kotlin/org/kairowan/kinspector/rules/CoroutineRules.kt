package org.kairowan.kinspector.rules

import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import org.jetbrains.kotlin.psi.psiUtil.getQualifiedExpressionForSelector
import org.kairowan.kinspector.core.InspectionIssue
import org.kairowan.kinspector.core.IssueLocation
import org.kairowan.kinspector.core.ModuleSnapshot
import org.kairowan.kinspector.core.RuleContext
import org.kairowan.kinspector.core.RuleDescriptor
import org.kairowan.kinspector.core.Severity
import org.kairowan.kinspector.core.issue
import org.kairowan.kinspector.core.localizedMessage

private data class CoroutineCallPattern(
    val title: String,
    val description: String,
    val suggestion: String,
    val titleMessageKey: String,
    val descriptionMessageKey: String,
    val suggestionMessageKey: String,
    val matches: (KtCallExpression) -> Boolean,
)

/** kariowan: Detects a small, intentionally high-signal set of coroutine anti-patterns using Kotlin PSI. */
class CoroutineAntiPatternRule : KotlinPsiInspectionRule() {
    override val descriptor =
        RuleDescriptor(
            id = "kotlin.coroutines.antipattern",
            title = "Coroutine anti-pattern",
            description = "Detect a small set of high-signal coroutine and Flow usage mistakes.",
            defaultSeverity = Severity.WARNING,
            titleMessageKey = "rule.kotlin.coroutines.antipattern.title",
            descriptionMessageKey = "rule.kotlin.coroutines.antipattern.description",
        )

    override fun inspectSource(
        module: ModuleSnapshot,
        source: ParsedKotlinSource,
        context: RuleContext,
    ): List<InspectionIssue> {
        return source.file
            .collectDescendantsOfType<KtCallExpression>()
            .mapNotNull { callExpression ->
                val pattern = coroutinePatterns.firstOrNull { it.matches(callExpression) } ?: return@mapNotNull null
                coroutineIssue(module, source, callExpression, pattern)
            }
    }

    private fun coroutineIssue(
        module: ModuleSnapshot,
        source: ParsedKotlinSource,
        callExpression: KtCallExpression,
        pattern: CoroutineCallPattern,
    ): InspectionIssue {
        return issue(
            title = pattern.title,
            description = pattern.description,
            location =
                IssueLocation(
                    modulePath = module.path,
                    filePath = source.source.path,
                    lineNumber = source.lineNumber(anchorOffset(callExpression)),
                ),
            suggestion = pattern.suggestion,
            titleMessage = localizedMessage(pattern.titleMessageKey),
            descriptionMessage = localizedMessage(pattern.descriptionMessageKey),
            suggestionMessage = localizedMessage(pattern.suggestionMessageKey),
        )
    }

    private fun anchorOffset(callExpression: KtCallExpression): Int {
        return callExpression.getQualifiedExpressionForSelector()?.textOffset ?: callExpression.textOffset
    }

    private companion object {
        val coroutinePatterns =
            listOf(
                CoroutineCallPattern(
                    title = "GlobalScope usage",
                    description = "GlobalScope launches work outside structured concurrency and is hard to cancel safely.",
                    suggestion = "Inject a managed CoroutineScope or use a lifecycle-aware scope instead of GlobalScope.",
                    titleMessageKey = "issue.coroutines.globalscope.title",
                    descriptionMessageKey = "issue.coroutines.globalscope.description",
                    suggestionMessageKey = "issue.coroutines.globalscope.suggestion",
                    matches = { callExpression ->
                        val callName = callExpression.calleeExpression?.text
                        val qualifiedExpression = callExpression.getQualifiedExpressionForSelector()
                        val receiverText = qualifiedExpression?.receiverExpression?.text
                        receiverText == "GlobalScope" && (callName == "launch" || callName == "async")
                    },
                ),
                CoroutineCallPattern(
                    title = "Flow launched in GlobalScope",
                    description = "launchIn(GlobalScope) detaches the Flow collection lifecycle from application logic.",
                    suggestion = "Launch Flow collection in an owned scope and cancel it with the surrounding component.",
                    titleMessageKey = "issue.coroutines.flow-launch-in-globalscope.title",
                    descriptionMessageKey = "issue.coroutines.flow-launch-in-globalscope.description",
                    suggestionMessageKey = "issue.coroutines.flow-launch-in-globalscope.suggestion",
                    matches = { callExpression ->
                        callExpression.calleeExpression?.text == "launchIn" &&
                            callExpression.valueArguments.singleOrNull()?.getArgumentExpression()?.text == "GlobalScope"
                    },
                ),
                CoroutineCallPattern(
                    title = "runBlocking in production source",
                    description = "runBlocking can block threads in production code and usually indicates a boundary problem.",
                    suggestion = "Move the suspend boundary outward or wrap the blocking call in a clearly isolated integration layer.",
                    titleMessageKey = "issue.coroutines.run-blocking.title",
                    descriptionMessageKey = "issue.coroutines.run-blocking.description",
                    suggestionMessageKey = "issue.coroutines.run-blocking.suggestion",
                    matches = { callExpression ->
                        callExpression.calleeExpression?.text == "runBlocking"
                    },
                ),
            )
    }
}
