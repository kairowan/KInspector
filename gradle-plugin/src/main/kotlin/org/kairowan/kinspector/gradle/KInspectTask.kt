package org.kairowan.kinspector.gradle

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.kairowan.kinspector.core.CompactIssueSortStrategy
import org.kairowan.kinspector.core.ArtifactOutputWriter
import org.kairowan.kinspector.core.InspectionReport
import org.kairowan.kinspector.core.EffectiveGateConfiguration
import org.kairowan.kinspector.core.EffectivePrCommentConfiguration
import org.kairowan.kinspector.core.ExecutionPolicyResolver
import org.kairowan.kinspector.core.GateFailureKind
import org.kairowan.kinspector.core.GateOverrides
import org.kairowan.kinspector.core.InspectionGateEvaluator
import org.kairowan.kinspector.core.InspectionReportFilter
import org.kairowan.kinspector.core.InspectionReportLoader
import org.kairowan.kinspector.core.IssueOutputMode
import org.kairowan.kinspector.core.KInspectorConfig
import org.kairowan.kinspector.core.KInspectorConfigLoader
import org.kairowan.kinspector.core.MarkdownOverflowStrategy
import org.kairowan.kinspector.core.MarkdownSummaryMode
import org.kairowan.kinspector.core.OwnerDriftStatus
import org.kairowan.kinspector.core.PrCommentOverrides
import org.kairowan.kinspector.core.ReportFormat
import org.kairowan.kinspector.core.ReportLocale
import org.kairowan.kinspector.core.ScanRequest
import org.kairowan.kinspector.core.StructuredArtifactRequest
import org.kairowan.kinspector.core.SupplementalMarkdownOutputs
import org.kairowan.kinspector.core.SupplementalOutputCoordinator
import org.kairowan.kinspector.core.TextArtifact
import org.kairowan.kinspector.reporter.github.GitHubChecksAnnotationRenderer
import org.kairowan.kinspector.reporter.html.HtmlReportRenderer
import org.kairowan.kinspector.reporter.json.JsonReportRenderer
import org.kairowan.kinspector.reporter.markdown.MarkdownSummaryRenderer
import org.kairowan.kinspector.reporter.sarif.SarifReportRenderer
import org.kairowan.kinspector.rules.DefaultRuleSet
import org.kairowan.kinspector.rules.ProjectInspector
import org.kairowan.kinspector.rules.RuleEngine
import org.kairowan.kinspector.scanner.GradleProjectScanner
import java.nio.file.Path

private data class TaskExecution(
    val config: KInspectorConfig,
    val baselinePath: Path?,
    val baselineReport: InspectionReport?,
    val report: InspectionReport,
    val outputReport: InspectionReport,
    val reportDirectory: Path,
    val selectedFormats: Set<ReportFormat>,
    val reportLocale: ReportLocale,
    val gates: EffectiveGateConfiguration,
    val prComment: EffectivePrCommentConfiguration,
)

/** kariowan: Gradle task wrapper around the same scanner, rules, and renderers used by the CLI. */
abstract class KInspectTask : DefaultTask() {
    @get:InputDirectory
    abstract val projectDirectory: DirectoryProperty

    @get:Optional
    @get:InputFile
    abstract val configFile: RegularFileProperty

    @get:Optional
    @get:InputFile
    abstract val baselineFile: RegularFileProperty

    @get:Optional
    @get:OutputFile
    abstract val writeBaselineFile: RegularFileProperty

    @get:Input
    abstract val formats: ListProperty<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Input
    @get:Optional
    abstract val reportLocale: Property<String>

    @get:Input
    @get:Optional
    abstract val sarifCategory: Property<String>

    @get:Optional
    @get:OutputFile
    abstract val prCommentFile: RegularFileProperty

    @get:Input
    @get:Optional
    abstract val prCommentMode: Property<String>

    @get:Input
    @get:Optional
    abstract val prCommentMaxItems: Property<Int>

    @get:Input
    @get:Optional
    abstract val prCommentOverflowStrategy: Property<String>

    @get:Input
    @get:Optional
    abstract val prCommentIssueSortStrategy: Property<String>

    @get:Input
    abstract val writeGitHubStepSummary: Property<Boolean>

    @get:Input
    abstract val emitGitHubAnnotations: Property<Boolean>

    @get:Input
    abstract val diffOnly: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val failOnError: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val failOnNewError: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val failOnUnownedModule: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val failOnOwnerDrift: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val failOnOwnerDriftStatuses: ListProperty<String>

    @TaskAction
    fun inspectProject() {
        val execution = createExecution()
        val markdownOutputs = renderMarkdownOutputs(execution)
        val generatedFiles = writeOutputs(execution, markdownOutputs)
        writeBaselineIfRequested(execution)?.let(generatedFiles::add)
        logGeneratedFiles(generatedFiles)
        enforceTaskGates(execution)
    }

    private fun createExecution(): TaskExecution {
        val config = KInspectorConfigLoader.load(configFile.orNull?.asFile?.toPath())
        val baselinePath = baselineFile.orNull?.asFile?.toPath()
        requireBaselineForDiffMode(baselinePath)
        val baselineReport = InspectionReportLoader.load(baselinePath)
        val report =
            createInspector().inspect(
                request = ScanRequest(projectDirectory.get().asFile.toPath()),
                config = config,
                baselineReport = baselineReport,
                baselinePath = baselinePath,
            )

        return TaskExecution(
            config = config,
            baselinePath = baselinePath,
            baselineReport = baselineReport,
            report = report,
            outputReport = InspectionReportFilter.apply(report, issueOutputMode()),
            reportDirectory = outputDir.get().asFile.toPath(),
            selectedFormats = formats.get().map(::toFormat).toSet(),
            reportLocale = reportLocale.orNull?.let(::toReportLocale) ?: config.reporting.locale,
            gates =
                ExecutionPolicyResolver.resolveGates(
                    config = config,
                    overrides =
                        GateOverrides(
                            failOnError = failOnError.orNull,
                            failOnNewError = failOnNewError.orNull,
                            failOnUnownedModule = failOnUnownedModule.orNull,
                            failOnOwnerDrift = failOnOwnerDrift.orNull,
                            failOnOwnerDriftStatuses = resolveOwnerDriftStatusOverrides(),
                        ),
                ),
            prComment =
                ExecutionPolicyResolver.resolvePrComment(
                    config = config,
                    overrides =
                        PrCommentOverrides(
                            mode = prCommentMode.orNull?.let(::toMarkdownSummaryMode),
                            maxItems = prCommentMaxItems.orNull,
                            overflowStrategy = prCommentOverflowStrategy.orNull?.let(::toMarkdownOverflowStrategy),
                            issueSortStrategy = prCommentIssueSortStrategy.orNull?.let(::toCompactIssueSortStrategy),
                        ),
                ),
        )
    }

    private fun createInspector(): ProjectInspector {
        return ProjectInspector(
            scanner = GradleProjectScanner(),
            ruleEngine = RuleEngine(DefaultRuleSet.create()),
        )
    }

    private fun issueOutputMode(): IssueOutputMode {
        return if (diffOnly.get()) IssueOutputMode.NEW_FIXED else IssueOutputMode.ALL
    }

    private fun requireBaselineForDiffMode(baselinePath: Path?) {
        if (diffOnly.get() && baselinePath == null) {
            throw GradleException("KInspector diffOnly requires baselineFile to be configured.")
        }
    }

    private fun renderMarkdownOutputs(execution: TaskExecution): SupplementalMarkdownOutputs {
        return SupplementalOutputCoordinator.renderMarkdownOutputs(
            shouldRenderReportMarkdown =
                SupplementalOutputCoordinator.needsSharedMarkdown(
                    selectedFormats = execution.selectedFormats,
                    writeGitHubStepSummary = writeGitHubStepSummary.get(),
                    hasPrCommentFile = prCommentFile.isPresent,
                ),
            shouldRenderPrCommentMarkdown = prCommentFile.isPresent,
            reportMarkdownRenderer = {
                MarkdownSummaryRenderer(locale = execution.reportLocale).render(execution.outputReport)
            },
            prCommentMarkdownRenderer = {
                MarkdownSummaryRenderer(
                    mode = execution.prComment.mode,
                    compactItemLimit = execution.prComment.maxItems,
                    compactOverflowStrategy = execution.prComment.overflowStrategy,
                    compactIssueSortStrategy = execution.prComment.issueSortStrategy,
                    locale = execution.reportLocale,
                ).render(execution.outputReport)
            },
        )
    }

    private fun writeOutputs(
        execution: TaskExecution,
        markdownOutputs: SupplementalMarkdownOutputs,
    ): MutableList<Path> {
        val generatedFiles = mutableListOf<Path>()
        writeTerminalOutputIfRequested(execution)
        generatedFiles += writeStructuredReports(execution, markdownOutputs)
        writePrCommentIfRequested(markdownOutputs, generatedFiles)
        emitGitHubAnnotationsIfRequested(execution)
        writeGitHubStepSummaryIfRequested(markdownOutputs)
        return generatedFiles
    }

    private fun writeTerminalOutputIfRequested(execution: TaskExecution) {
        if (ReportFormat.TERMINAL in execution.selectedFormats) {
            logger.lifecycle(renderTerminalSummary(execution.outputReport, execution.reportLocale))
        }
    }

    private fun writeStructuredReports(
        execution: TaskExecution,
        markdownOutputs: SupplementalMarkdownOutputs,
    ): List<Path> {
        return ArtifactOutputWriter.writeStructured(
            outputDir = execution.reportDirectory,
            selectedFormats = execution.selectedFormats,
            requests =
                listOf(
                    StructuredArtifactRequest(ReportFormat.JSON, "kinspector-report.json") {
                        JsonReportRenderer().render(execution.outputReport)
                    },
                    StructuredArtifactRequest(ReportFormat.HTML, "kinspector-report.html") {
                        HtmlReportRenderer(locale = execution.reportLocale).render(execution.outputReport)
                    },
                    StructuredArtifactRequest(ReportFormat.MARKDOWN, "kinspector-report.md") {
                        requireNotNull(markdownOutputs.reportMarkdown)
                    },
                    StructuredArtifactRequest(ReportFormat.SARIF, "kinspector-report.sarif") {
                        SarifReportRenderer(
                            category = sarifCategory.orNull,
                            locale = execution.reportLocale,
                        ).render(execution.outputReport)
                    },
                ),
        )
    }

    private fun writePrCommentIfRequested(
        markdownOutputs: SupplementalMarkdownOutputs,
        generatedFiles: MutableList<Path>,
    ) {
        val commentOutput = prCommentFile.orNull?.asFile?.toPath() ?: return
        ArtifactOutputWriter.write(
            TextArtifact(
                path = commentOutput,
                content = requireNotNull(markdownOutputs.prCommentMarkdown),
            ),
        )
        logger.lifecycle("KInspector PR comment markdown written to {}", commentOutput.toAbsolutePath().normalize())
        generatedFiles.add(commentOutput)
    }

    private fun emitGitHubAnnotationsIfRequested(execution: TaskExecution) {
        SupplementalOutputCoordinator.emitGitHubAnnotations(
            enabled = emitGitHubAnnotations.get(),
            annotationRenderer = { GitHubChecksAnnotationRenderer(locale = execution.reportLocale).render(execution.outputReport) },
            emit = { annotations -> annotations.lineSequence().forEach(logger::lifecycle) },
        )
    }

    private fun writeGitHubStepSummaryIfRequested(markdownOutputs: SupplementalMarkdownOutputs) {
        SupplementalOutputCoordinator.writeGitHubStepSummary(
            enabled = writeGitHubStepSummary.get(),
            reportMarkdown = markdownOutputs.reportMarkdown,
            onWritten = { summaryPath ->
                logger.lifecycle("KInspector GitHub step summary updated at {}", summaryPath)
            },
            onSkipped = {
                logger.warn("GITHUB_STEP_SUMMARY is not set; skipped writing GitHub step summary.")
            },
        )
    }

    private fun writeBaselineIfRequested(execution: TaskExecution): Path? {
        val baselineOutput = writeBaselineFile.orNull?.asFile?.toPath() ?: return null
        ArtifactOutputWriter.write(
            TextArtifact(
                path = baselineOutput,
                content = JsonReportRenderer().render(execution.report),
            ),
        )
        logger.lifecycle("KInspector baseline written to {}", baselineOutput.toAbsolutePath().normalize())
        return baselineOutput
    }

    private fun logGeneratedFiles(generatedFiles: List<Path>) {
        generatedFiles.forEach { file ->
            logger.lifecycle("KInspector generated {}", file.toAbsolutePath().normalize())
        }
        logger.lifecycle("KInspector report directory: {}", outputDir.get().asFile.toPath().toAbsolutePath().normalize())
    }

    private fun enforceTaskGates(execution: TaskExecution) {
        val failure =
            InspectionGateEvaluator.evaluate(
                report = execution.report,
                baselinePath = execution.baselinePath,
                baselineReport = execution.baselineReport,
                gates = execution.gates,
            ) ?: return

        throw GradleException(taskGateFailureMessage(failure.kind, failure.message))
    }

    private fun toFormat(value: String): ReportFormat {
        return when (value.lowercase()) {
            "terminal" -> ReportFormat.TERMINAL
            "json" -> ReportFormat.JSON
            "html" -> ReportFormat.HTML
            "markdown" -> ReportFormat.MARKDOWN
            "sarif" -> ReportFormat.SARIF
            else -> throw GradleException("Unsupported KInspector format: $value")
        }
    }

    private fun toMarkdownSummaryMode(value: String): MarkdownSummaryMode {
        return when (value.lowercase()) {
            "full" -> MarkdownSummaryMode.FULL
            "compact" -> MarkdownSummaryMode.COMPACT
            else -> throw GradleException("Unsupported KInspector prCommentMode: $value")
        }
    }

    private fun toMarkdownOverflowStrategy(value: String): MarkdownOverflowStrategy {
        return when (value.lowercase()) {
            "collapse" -> MarkdownOverflowStrategy.COLLAPSE
            "truncate" -> MarkdownOverflowStrategy.TRUNCATE
            else -> throw GradleException("Unsupported KInspector prCommentOverflowStrategy: $value")
        }
    }

    private fun toCompactIssueSortStrategy(value: String): CompactIssueSortStrategy {
        return when (value.lowercase()) {
            "default" -> CompactIssueSortStrategy.DEFAULT
            "severity" -> CompactIssueSortStrategy.SEVERITY
            else -> throw GradleException("Unsupported KInspector prCommentIssueSortStrategy: $value")
        }
    }

    private fun toReportLocale(value: String): ReportLocale {
        return try {
            ReportLocale.parse(value)
        } catch (_: IllegalArgumentException) {
            throw GradleException("Unsupported KInspector reportLocale: $value")
        }
    }

    private fun resolveOwnerDriftStatusOverrides(): Set<OwnerDriftStatus>? {
        val configured =
            failOnOwnerDriftStatuses.orNull.orEmpty()
                .map { token ->
                    try {
                        OwnerDriftStatus.valueOf(token.trim().uppercase())
                    } catch (_: IllegalArgumentException) {
                        throw GradleException("Unsupported KInspector owner drift status: $token")
                    }
                }
                .toSet()

        return configured.takeIf { it.isNotEmpty() }
    }

    private fun taskGateFailureMessage(
        kind: GateFailureKind,
        fallbackMessage: String,
    ): String {
        return when (kind) {
            GateFailureKind.BASELINE_REQUIRED_FOR_OWNER_DRIFT ->
                "KInspector failOnOwnerDrift requires baselineFile to be configured."

            GateFailureKind.OWNER_MODE_REQUIRED_FOR_UNOWNED_MODULES ->
                "KInspector failOnUnownedModule requires ownership mode to be configured."

            GateFailureKind.OWNER_MODE_REQUIRED_FOR_OWNER_DRIFT ->
                "KInspector failOnOwnerDrift requires ownership mode to be configured in the current run."

            GateFailureKind.BASELINE_OWNER_COVERAGE_REQUIRED ->
                "KInspector failOnOwnerDrift requires the baseline report to include owner coverage data."

            else -> fallbackMessage
        }
    }

    private fun renderTerminalSummary(
        report: InspectionReport,
        locale: ReportLocale,
    ): String {
        return buildString {
            appendLine("KInspector :: ${report.projectName}")
            appendLine(summaryLine(report, locale))
            report.baselineComparison?.let { baseline ->
                appendLine(baselineLine(baseline.summary, locale))
            }
            report.ownerCoverage?.let { ownerCoverage ->
                appendLine(ownerCoverageLine(ownerCoverage.summary, locale))
            }
            report.ownerCoverageComparison?.let { comparison ->
                appendLine(ownerDriftLine(comparison.summary, locale))
            }
            report.issues.take(20).forEach { issue ->
                appendLine("- [${issue.severity}] ${issue.ruleId} :: ${issue.title}")
            }
            if (report.issues.size > 20) {
                appendLine("- ... ${report.issues.size - 20} more issue(s)")
            }
        }
    }

    private fun summaryLine(
        report: InspectionReport,
        locale: ReportLocale,
    ): String {
        return when (locale) {
            ReportLocale.EN ->
                "summary :: modules=${report.summary.moduleCount}, issues=${report.summary.issueCount}, " +
                    "errors=${report.summary.errorCount}, warnings=${report.summary.warningCount}, info=${report.summary.infoCount}"

            ReportLocale.ZH_CN ->
                "摘要 :: 模块数=${report.summary.moduleCount}, 问题数=${report.summary.issueCount}, " +
                    "错误数=${report.summary.errorCount}, 警告数=${report.summary.warningCount}, 信息数=${report.summary.infoCount}"
        }
    }

    private fun baselineLine(
        summary: org.kairowan.kinspector.core.BaselineComparisonSummary,
        locale: ReportLocale,
    ): String {
        return when (locale) {
            ReportLocale.EN ->
                "baseline :: baseline=${summary.baselineIssueCount}, new=${summary.newIssueCount}, " +
                    "unchanged=${summary.unchangedIssueCount}, fixed=${summary.fixedIssueCount}"

            ReportLocale.ZH_CN ->
                "baseline :: baseline=${summary.baselineIssueCount}, 新增=${summary.newIssueCount}, " +
                    "未变更=${summary.unchangedIssueCount}, 已修复=${summary.fixedIssueCount}"
        }
    }

    private fun ownerCoverageLine(
        summary: org.kairowan.kinspector.core.OwnerCoverageSummary,
        locale: ReportLocale,
    ): String {
        return when (locale) {
            ReportLocale.EN ->
                "owners :: owned=${summary.ownedModuleCount}, " +
                    "unowned=${summary.unownedModuleCount}, owners=${summary.ownerCount}"

            ReportLocale.ZH_CN ->
                "owners :: 已归属=${summary.ownedModuleCount}, " +
                    "未归属=${summary.unownedModuleCount}, owner 数=${summary.ownerCount}"
        }
    }

    private fun ownerDriftLine(
        summary: org.kairowan.kinspector.core.OwnerCoverageComparisonSummary,
        locale: ReportLocale,
    ): String {
        return when (locale) {
            ReportLocale.EN ->
                "owner-drift :: changed=${summary.ownerChangedModuleCount}, " +
                    "becameUnowned=${summary.becameUnownedModuleCount}, " +
                    "newlyUnowned=${summary.newlyUnownedModuleCount}, " +
                    "resolvedUnowned=${summary.resolvedUnownedModuleCount}"

            ReportLocale.ZH_CN ->
                "owner-drift :: owner 已变更=${summary.ownerChangedModuleCount}, " +
                    "变为未归属=${summary.becameUnownedModuleCount}, " +
                    "新未归属=${summary.newlyUnownedModuleCount}, " +
                    "未归属已解决=${summary.resolvedUnownedModuleCount}"
        }
    }
}
