package org.kairowan.kinspector.core

/** kariowan: Filters a full report down to the issue subset that should stay visible in diff mode. */
object InspectionReportFilter {
    fun apply(
        report: InspectionReport,
        mode: IssueOutputMode,
    ): InspectionReport {
        if (mode == IssueOutputMode.ALL) return report

        val filteredIssues = report.issues.filter { it.diffStatus == IssueDiffStatus.NEW }
        val filteredFixedIssues =
            report.baselineComparison
                ?.fixedIssues
                ?.filter { it.diffStatus == IssueDiffStatus.FIXED }
                .orEmpty()

        return report.copy(
            summary = summarize(report, filteredIssues),
            issues = filteredIssues,
            baselineComparison =
                report.baselineComparison?.copy(
                    fixedIssues = filteredFixedIssues,
                ),
        )
    }

    private fun summarize(
        report: InspectionReport,
        visibleIssues: List<InspectionIssue>,
    ): InspectionSummary {
        return report.summary.copy(
            issueCount = visibleIssues.size,
            errorCount = visibleIssues.count { it.severity == Severity.ERROR },
            warningCount = visibleIssues.count { it.severity == Severity.WARNING },
            infoCount = visibleIssues.count { it.severity == Severity.INFO },
        )
    }
}
