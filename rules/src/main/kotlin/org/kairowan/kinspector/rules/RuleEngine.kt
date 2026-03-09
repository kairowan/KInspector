package org.kairowan.kinspector.rules

import org.kairowan.kinspector.core.BaselineDiffEngine
import org.kairowan.kinspector.core.InspectionIssue
import org.kairowan.kinspector.core.InspectionReport
import org.kairowan.kinspector.core.InspectionReportFactory
import org.kairowan.kinspector.core.InspectionRule
import org.kairowan.kinspector.core.KInspectorConfig
import org.kairowan.kinspector.core.ProjectScanner
import org.kairowan.kinspector.core.ProjectSnapshot
import org.kairowan.kinspector.core.RuleDescriptor
import org.kairowan.kinspector.core.RuleContext
import org.kairowan.kinspector.core.ScanRequest
import java.nio.file.Path

/** kariowan: Captures the enabled rule descriptors alongside emitted issues for downstream renderers. */
data class RuleExecutionResult(
    val issues: List<InspectionIssue>,
    val rules: List<RuleDescriptor>,
)

/** kariowan: Executes the enabled rule set against one normalized project snapshot. */
class RuleEngine(
    private val rules: List<InspectionRule>,
) {
    fun execute(
        project: ProjectSnapshot,
        config: KInspectorConfig = KInspectorConfig(),
    ): RuleExecutionResult {
        val context = RuleContext(config)
        val enabledRules = enabledRules(context)
        return RuleExecutionResult(
            issues =
                enabledRules
                    .asSequence()
                    .flatMap { rule -> executeRule(rule, project, context) }
                    .toList(),
            rules = enabledRules.map { it.descriptor },
        )
    }

    private fun enabledRules(context: RuleContext): List<InspectionRule> =
        rules.filter(context::isEnabled)

    private fun executeRule(
        rule: InspectionRule,
        project: ProjectSnapshot,
        context: RuleContext,
    ): Sequence<InspectionIssue> {
        val resolvedSeverity = context.severity(rule)
        return rule.inspect(project, context)
            .asSequence()
            .map { issue -> issue.copy(severity = resolvedSeverity) }
    }
}

/** kariowan: High-level orchestrator that scans a project, runs rules, and assembles the final report. */
class ProjectInspector(
    private val scanner: ProjectScanner,
    private val ruleEngine: RuleEngine,
) {
    fun inspect(
        request: ScanRequest,
        config: KInspectorConfig = KInspectorConfig(),
        baselineReport: InspectionReport? = null,
        baselinePath: Path? = null,
    ): InspectionReport {
        val project = scanner.scan(request, config)
        val execution = ruleEngine.execute(project, config)
        val ownerCoverage = createOwnerCoverage(project, config)
        val diff = createDiff(execution.issues, ownerCoverage, baselineReport, baselinePath)
        return assembleReport(project, execution.rules, ownerCoverage, diff)
    }

    private fun createOwnerCoverage(
        project: ProjectSnapshot,
        config: KInspectorConfig,
    ) = OwnershipCoverageAnalyzer.createReport(project, config.architecture)

    private fun createDiff(
        issues: List<InspectionIssue>,
        ownerCoverage: org.kairowan.kinspector.core.OwnerCoverageReport?,
        baselineReport: InspectionReport?,
        baselinePath: Path?,
    ) = BaselineDiffEngine.apply(issues, ownerCoverage, baselineReport, baselinePath)

    private fun assembleReport(
        project: ProjectSnapshot,
        rules: List<RuleDescriptor>,
        ownerCoverage: org.kairowan.kinspector.core.OwnerCoverageReport?,
        diff: org.kairowan.kinspector.core.BaselineDiffResult,
    ): InspectionReport {
        return InspectionReportFactory.create(
            project = project,
            issues = diff.issues,
            rules = rules,
            ownerCoverage = ownerCoverage,
            ownerCoverageComparison = diff.ownerCoverageComparison,
            baselineComparison = diff.comparison,
        )
    }
}

/** kariowan: Default built-in rule registry shipped with the open-source KInspector distribution. */
object DefaultRuleSet {
    fun create(): List<InspectionRule> {
        return builtInRules()
    }

    private fun builtInRules(): List<InspectionRule> {
        return listOf(
            CircularDependencyRule(),
            ArchitectureBoundaryRule(),
            MissingBuildFileRule(),
            MissingPluginDeclarationRule(),
            JvmToolchainConsistencyRule(),
            AndroidCompileSdkConsistencyRule(),
            AndroidMinSdkConsistencyRule(),
            AndroidTargetSdkConsistencyRule(),
            KaptDependencyWithoutPluginRule(),
            KspDependencyWithoutPluginRule(),
            MixedAnnotationProcessingRule(),
            ComposeDependenciesWithoutComposeRule(),
            CoroutineAntiPatternRule(),
        )
    }
}
