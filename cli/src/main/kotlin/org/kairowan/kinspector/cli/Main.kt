package org.kairowan.kinspector.cli

import org.kairowan.kinspector.core.ArtifactOutputWriter
import org.kairowan.kinspector.core.ExecutionPolicyResolver
import org.kairowan.kinspector.core.EffectiveGateConfiguration
import org.kairowan.kinspector.core.EffectivePrCommentConfiguration
import org.kairowan.kinspector.core.GateFailureKind
import org.kairowan.kinspector.core.GateOverrides
import org.kairowan.kinspector.core.InspectionReport
import org.kairowan.kinspector.core.InspectionGateEvaluator
import org.kairowan.kinspector.core.InspectionReportFilter
import org.kairowan.kinspector.core.InspectionReportLoader
import org.kairowan.kinspector.core.IssueOutputMode
import org.kairowan.kinspector.core.KInspectorConfig
import org.kairowan.kinspector.core.KInspectorConfigLoader
import org.kairowan.kinspector.core.OwnerDriftStatus
import org.kairowan.kinspector.core.PrCommentOverrides
import org.kairowan.kinspector.core.ReportFormat
import org.kairowan.kinspector.core.ReportLocale
import org.kairowan.kinspector.core.ScanRequest
import org.kairowan.kinspector.core.StructuredArtifactRequest
import org.kairowan.kinspector.core.SupplementalMarkdownOutputs
import org.kairowan.kinspector.core.SupplementalOutputCoordinator
import org.kairowan.kinspector.core.TerminalReportRenderer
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
import kotlin.system.exitProcess

private data class CliExecution(
    val options: CliOptions,
    val config: KInspectorConfig,
    val baselinePath: Path?,
    val baselineReport: InspectionReport?,
    val report: InspectionReport,
    val outputReport: InspectionReport,
    val outputDir: Path,
    val reportLocale: ReportLocale,
    val gates: EffectiveGateConfiguration,
    val prComment: EffectivePrCommentConfiguration,
)

fun main(args: Array<String>) {
    val options = parseOptionsOrExit(args)
    if (options.showHelp) {
        println(CliParser.helpText())
        return
    }

    val execution = createExecution(options)
    val markdownOutputs = renderMarkdownOutputs(execution)
    val generatedFiles = writeOutputs(execution, markdownOutputs)
    printGeneratedFiles(generatedFiles)
    writeBaselineIfRequested(execution)
    enforceExitGates(execution)
}

private fun parseOptionsOrExit(args: Array<String>): CliOptions {
    return try {
        CliParser.parse(args)
    } catch (error: IllegalArgumentException) {
        System.err.println(error.message)
        System.err.println()
        System.err.println(CliParser.helpText())
        exitProcess(1)
    }
}

private fun createExecution(options: CliOptions): CliExecution {
    val projectDir = options.projectDir.toAbsolutePath().normalize()
    val config = KInspectorConfigLoader.load(options.configFile?.toAbsolutePath()?.normalize())
    val baselinePath = options.baselineFile?.toAbsolutePath()?.normalize()
    requireBaselineForDiffMode(options, baselinePath)
    val baselineReport = InspectionReportLoader.load(baselinePath)
    val report = createInspector().inspect(ScanRequest(projectDir), config, baselineReport, baselinePath)

    return CliExecution(
        options = options,
        config = config,
        baselinePath = baselinePath,
        baselineReport = baselineReport,
        report = report,
        outputReport = InspectionReportFilter.apply(report, options.issueOutputMode),
        outputDir = options.outputDir.toAbsolutePath().normalize(),
        reportLocale = options.reportLocale ?: config.reporting.locale,
        gates =
            ExecutionPolicyResolver.resolveGates(
                config = config,
                overrides =
                    GateOverrides(
                        failOnError = options.failOnError,
                        failOnNewError = options.failOnNewError,
                        failOnUnownedModule = options.failOnUnownedModule,
                        failOnOwnerDrift = options.failOnOwnerDrift,
                        failOnOwnerDriftStatuses = options.failOnOwnerDriftStatuses,
                    ),
            ),
        prComment =
            ExecutionPolicyResolver.resolvePrComment(
                config = config,
                overrides =
                    PrCommentOverrides(
                        mode = options.prCommentMode,
                        maxItems = options.prCommentMaxItems,
                        overflowStrategy = options.prCommentOverflowStrategy,
                        issueSortStrategy = options.prCommentIssueSortStrategy,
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

private fun requireBaselineForDiffMode(
    options: CliOptions,
    baselinePath: Path?,
) {
    if (options.issueOutputMode == IssueOutputMode.NEW_FIXED && baselinePath == null) {
        System.err.println("--diff-only requires --baseline.")
        exitProcess(1)
    }
}

private fun renderMarkdownOutputs(execution: CliExecution): SupplementalMarkdownOutputs {
    return SupplementalOutputCoordinator.renderMarkdownOutputs(
        shouldRenderReportMarkdown =
            SupplementalOutputCoordinator.needsSharedMarkdown(
                selectedFormats = execution.options.formats,
                writeGitHubStepSummary = execution.options.writeGitHubStepSummary,
                hasPrCommentFile = execution.options.prCommentFile != null,
            ),
        shouldRenderPrCommentMarkdown = execution.options.prCommentFile != null,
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
    execution: CliExecution,
    markdownOutputs: SupplementalMarkdownOutputs,
): List<Path> {
    writeTerminalOutputIfRequested(execution)
    val generatedFiles = mutableListOf<Path>()
    generatedFiles += writeStructuredReports(execution, markdownOutputs)
    writePrCommentIfRequested(execution, markdownOutputs, generatedFiles)
    emitGitHubAnnotationsIfRequested(execution)
    writeGitHubStepSummaryIfRequested(execution, markdownOutputs)
    return generatedFiles
}

private fun writeTerminalOutputIfRequested(execution: CliExecution) {
    if (ReportFormat.TERMINAL in execution.options.formats) {
        println(TerminalReportRenderer(locale = execution.reportLocale).render(execution.outputReport))
    }
}

private fun writeStructuredReports(
    execution: CliExecution,
    markdownOutputs: SupplementalMarkdownOutputs,
): List<Path> {
    return ArtifactOutputWriter.writeStructured(
        outputDir = execution.outputDir,
        selectedFormats = execution.options.formats,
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
                        category = execution.options.sarifCategory,
                        locale = execution.reportLocale,
                    ).render(execution.outputReport)
                },
            ),
    )
}

private fun writePrCommentIfRequested(
    execution: CliExecution,
    markdownOutputs: SupplementalMarkdownOutputs,
    generatedFiles: MutableList<Path>,
) {
    val prCommentFile = execution.options.prCommentFile?.toAbsolutePath()?.normalize() ?: return
    ArtifactOutputWriter.write(
        TextArtifact(
            path = prCommentFile,
            content = requireNotNull(markdownOutputs.prCommentMarkdown),
        ),
    )
    println("Wrote PR comment markdown:")
    println("  - $prCommentFile")
    generatedFiles.add(prCommentFile)
}

private fun emitGitHubAnnotationsIfRequested(execution: CliExecution) {
    SupplementalOutputCoordinator.emitGitHubAnnotations(
        enabled = execution.options.emitGitHubAnnotations,
        annotationRenderer = { GitHubChecksAnnotationRenderer(locale = execution.reportLocale).render(execution.outputReport) },
        emit = ::println,
    )
}

private fun writeGitHubStepSummaryIfRequested(
    execution: CliExecution,
    markdownOutputs: SupplementalMarkdownOutputs,
) {
    SupplementalOutputCoordinator.writeGitHubStepSummary(
        enabled = execution.options.writeGitHubStepSummary,
        reportMarkdown = markdownOutputs.reportMarkdown,
        onWritten = { summaryPath ->
            println("Updated GitHub step summary:")
            println("  - $summaryPath")
        },
        onSkipped = {
            System.err.println("GITHUB_STEP_SUMMARY is not set; skipped writing GitHub step summary.")
        },
    )
}

private fun printGeneratedFiles(generatedFiles: List<Path>) {
    if (generatedFiles.isEmpty()) return
    println("Generated reports:")
    generatedFiles.forEach { println("  - $it") }
}

private fun writeBaselineIfRequested(execution: CliExecution) {
    val baselineOutput = execution.options.writeBaselineFile?.toAbsolutePath()?.normalize() ?: return
    ArtifactOutputWriter.write(
        TextArtifact(
            path = baselineOutput,
            content = JsonReportRenderer().render(execution.report),
        ),
    )
    println("Wrote baseline:")
    println("  - $baselineOutput")
}

private fun enforceExitGates(execution: CliExecution) {
    val failure =
        InspectionGateEvaluator.evaluate(
            report = execution.report,
            baselinePath = execution.baselinePath,
            baselineReport = execution.baselineReport,
            gates = execution.gates,
        ) ?: return

    when (failure.kind) {
        GateFailureKind.ERROR_ISSUES -> exitProcess(2)
        GateFailureKind.NEW_ERROR_ISSUES -> exitProcess(3)
        GateFailureKind.UNOWNED_MODULES -> exitProcess(4)
        GateFailureKind.OWNER_DRIFT -> exitProcess(5)
        GateFailureKind.OWNER_MODE_REQUIRED_FOR_UNOWNED_MODULES,
        GateFailureKind.BASELINE_REQUIRED_FOR_OWNER_DRIFT,
        GateFailureKind.OWNER_MODE_REQUIRED_FOR_OWNER_DRIFT,
        GateFailureKind.BASELINE_OWNER_COVERAGE_REQUIRED,
        -> {
            System.err.println(cliGateFailureMessage(failure.kind))
            exitProcess(1)
        }
    }
}

private fun cliGateFailureMessage(kind: GateFailureKind): String {
    return when (kind) {
        GateFailureKind.OWNER_MODE_REQUIRED_FOR_UNOWNED_MODULES ->
            "--fail-on-unowned-module requires ownership mode to be configured in architecture.moduleOwners/packageOwners."

        GateFailureKind.BASELINE_REQUIRED_FOR_OWNER_DRIFT ->
            "--fail-on-owner-drift requires --baseline."

        GateFailureKind.OWNER_MODE_REQUIRED_FOR_OWNER_DRIFT ->
            "--fail-on-owner-drift requires ownership mode to be configured in the current run."

        GateFailureKind.BASELINE_OWNER_COVERAGE_REQUIRED ->
            "--fail-on-owner-drift requires the baseline report to include owner coverage data."

        else -> error("Unexpected CLI gate failure kind: $kind")
    }
}
