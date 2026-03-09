package org.kairowan.kinspector.reporter.markdown

import org.kairowan.kinspector.core.CompactIssueSortStrategy
import org.kairowan.kinspector.core.InspectionReport
import org.kairowan.kinspector.core.MarkdownOverflowStrategy
import org.kairowan.kinspector.core.MarkdownSummaryMode
import org.kairowan.kinspector.core.ReportFormat
import org.kairowan.kinspector.core.ReportLocale
import org.kairowan.kinspector.core.ReportRenderer

/** kariowan: Markdown renderer optimized for PR comments and GitHub step summaries. */
class MarkdownSummaryRenderer(
    private val mode: MarkdownSummaryMode = MarkdownSummaryMode.FULL,
    private val compactItemLimit: Int = 20,
    private val compactOverflowStrategy: MarkdownOverflowStrategy = MarkdownOverflowStrategy.COLLAPSE,
    private val compactIssueSortStrategy: CompactIssueSortStrategy = CompactIssueSortStrategy.DEFAULT,
    private val locale: ReportLocale = ReportLocale.EN,
) : ReportRenderer {
    override val format: ReportFormat = ReportFormat.MARKDOWN

    override fun render(report: InspectionReport): String {
        return when (mode) {
            MarkdownSummaryMode.FULL -> MarkdownReportSections.renderFull(report, MarkdownReportStrings(locale))
            MarkdownSummaryMode.COMPACT ->
                MarkdownReportSections.renderCompact(
                    report = report,
                    itemLimit = compactItemLimit,
                    overflowStrategy = compactOverflowStrategy,
                    issueSortStrategy = compactIssueSortStrategy,
                    strings = MarkdownReportStrings(locale),
                )
        }
    }
}
