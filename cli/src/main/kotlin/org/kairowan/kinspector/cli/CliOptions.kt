package org.kairowan.kinspector.cli

import org.kairowan.kinspector.core.IssueOutputMode
import org.kairowan.kinspector.core.CompactIssueSortStrategy
import org.kairowan.kinspector.core.MarkdownOverflowStrategy
import org.kairowan.kinspector.core.MarkdownSummaryMode
import org.kairowan.kinspector.core.OwnerDriftStatus
import org.kairowan.kinspector.core.ReportFormat
import org.kairowan.kinspector.core.ReportLocale
import java.nio.file.Path

/** kariowan: Parsed CLI options after command-line arguments are normalized into typed values. */
data class CliOptions(
    val projectDir: Path = Path.of("."),
    val configFile: Path? = null,
    val baselineFile: Path? = null,
    val writeBaselineFile: Path? = null,
    val formats: Set<ReportFormat> = setOf(ReportFormat.TERMINAL, ReportFormat.JSON, ReportFormat.HTML),
    val outputDir: Path = Path.of("build/reports/kinspector"),
    val issueOutputMode: IssueOutputMode = IssueOutputMode.ALL,
    val reportLocale: ReportLocale? = null,
    val sarifCategory: String? = null,
    val prCommentFile: Path? = null,
    val prCommentMode: MarkdownSummaryMode? = null,
    val prCommentMaxItems: Int? = null,
    val prCommentOverflowStrategy: MarkdownOverflowStrategy? = null,
    val prCommentIssueSortStrategy: CompactIssueSortStrategy? = null,
    val writeGitHubStepSummary: Boolean = false,
    val emitGitHubAnnotations: Boolean = false,
    val failOnError: Boolean? = null,
    val failOnNewError: Boolean? = null,
    val failOnUnownedModule: Boolean? = null,
    val failOnOwnerDrift: Boolean? = null,
    val failOnOwnerDriftStatuses: Set<OwnerDriftStatus>? = null,
    val showHelp: Boolean = false,
)
