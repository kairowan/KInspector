package org.kairowan.kinspector.cli

import org.kairowan.kinspector.core.IssueOutputMode
import org.kairowan.kinspector.core.CompactIssueSortStrategy
import org.kairowan.kinspector.core.MarkdownOverflowStrategy
import org.kairowan.kinspector.core.MarkdownSummaryMode
import org.kairowan.kinspector.core.OwnerDriftStatus
import org.kairowan.kinspector.core.ReportFormat
import org.kairowan.kinspector.core.ReportLocale
import kotlin.test.Test
import kotlin.test.assertEquals

class CliParserTest {
    @Test
    fun `parses diff-only and sarif category options`() {
        val options =
            CliParser.parse(
                arrayOf(
                    "--project",
                    ".",
                    "--baseline",
                    "baseline.json",
                    "--diff-only",
                    "--formats",
                    "terminal,markdown,sarif",
                    "--report-locale",
                    "zh-cn",
                    "--sarif-category",
                    "android-main",
                    "--pr-comment-file",
                    "build/reports/kinspector/comment.md",
                    "--pr-comment-mode",
                    "compact",
                    "--pr-comment-max-items",
                    "10",
                    "--pr-comment-overflow",
                    "truncate",
                    "--pr-comment-sort",
                    "severity",
                    "--write-github-step-summary",
                    "--emit-github-annotations",
                    "--fail-on-unowned-module",
                    "--fail-on-owner-drift",
                    "--fail-on-owner-drift-statuses",
                    "BECAME_UNOWNED,OWNER_CHANGED",
                ),
            )

        assertEquals(IssueOutputMode.NEW_FIXED, options.issueOutputMode)
        assertEquals(ReportLocale.ZH_CN, options.reportLocale)
        assertEquals("android-main", options.sarifCategory)
        assertEquals(setOf(ReportFormat.TERMINAL, ReportFormat.MARKDOWN, ReportFormat.SARIF), options.formats)
        assertEquals("build/reports/kinspector/comment.md", options.prCommentFile?.toString())
        assertEquals(MarkdownSummaryMode.COMPACT, options.prCommentMode)
        assertEquals(10, options.prCommentMaxItems)
        assertEquals(MarkdownOverflowStrategy.TRUNCATE, options.prCommentOverflowStrategy)
        assertEquals(CompactIssueSortStrategy.SEVERITY, options.prCommentIssueSortStrategy)
        assertEquals(true, options.writeGitHubStepSummary)
        assertEquals(true, options.emitGitHubAnnotations)
        assertEquals(true, options.failOnUnownedModule)
        assertEquals(true, options.failOnOwnerDrift)
        assertEquals(setOf(OwnerDriftStatus.BECAME_UNOWNED, OwnerDriftStatus.OWNER_CHANGED), options.failOnOwnerDriftStatuses)
    }
}
