package org.kairowan.kinspector.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InspectionReportFilterTest {
    @Test
    fun `diff-only output keeps new current issues and fixed baseline issues`() {
        val project =
            ProjectSnapshot(
                name = "fixture",
                rootDirectory = "/tmp/fixture",
                modules = emptyList(),
            )

        val report =
            InspectionReportFactory.create(
                project = project,
                issues =
                    listOf(
                        issue("new-error", Severity.ERROR, IssueDiffStatus.NEW),
                        issue("unchanged-warning", Severity.WARNING, IssueDiffStatus.UNCHANGED),
                    ),
                baselineComparison =
                    BaselineComparison(
                        summary =
                            BaselineComparisonSummary(
                                baselineIssueCount = 2,
                                currentIssueCount = 2,
                                newIssueCount = 1,
                                unchangedIssueCount = 1,
                                fixedIssueCount = 1,
                            ),
                        fixedIssues = listOf(issue("fixed-warning", Severity.WARNING, IssueDiffStatus.FIXED)),
                    ),
                ownerCoverageComparison =
                    OwnerCoverageComparison(
                        summary =
                            OwnerCoverageComparisonSummary(
                                baselineOwnedModuleCount = 1,
                                baselineUnownedModuleCount = 1,
                                currentOwnedModuleCount = 1,
                                currentUnownedModuleCount = 1,
                                newlyOwnedModuleCount = 0,
                                resolvedUnownedModuleCount = 0,
                                ownerChangedModuleCount = 0,
                                becameUnownedModuleCount = 0,
                                newlyUnownedModuleCount = 0,
                                stillUnownedModuleCount = 1,
                                removedModuleCount = 0,
                            ),
                        driftEntries = listOf(OwnerDriftEntry(":missing", OwnerDriftStatus.STILL_UNOWNED)),
                    ),
            )

        val filtered = InspectionReportFilter.apply(report, IssueOutputMode.NEW_FIXED)

        assertEquals(listOf("new-error"), filtered.issues.map { it.title })
        assertEquals(listOf("fixed-warning"), filtered.baselineComparison?.fixedIssues?.map { it.title })
        assertEquals(1, filtered.summary.issueCount)
        assertEquals(1, filtered.summary.errorCount)
        assertEquals(0, filtered.summary.warningCount)
        assertEquals(1, filtered.ownerCoverageComparison?.driftEntries?.size)
    }

    @Test
    fun `all output mode leaves report untouched`() {
        val report =
            InspectionReport(
                toolName = "KInspector",
                projectName = "fixture",
                projectRoot = "/tmp/fixture",
                generatedAt = "2026-03-06T00:00:00+08:00",
                summary =
                    InspectionSummary(
                        moduleCount = 1,
                        projectDependencyCount = 0,
                        externalDependencyCount = 0,
                        issueCount = 1,
                        errorCount = 0,
                        warningCount = 1,
                        infoCount = 0,
                    ),
                modules = emptyList(),
                issues = listOf(issue("unchanged-warning", Severity.WARNING, IssueDiffStatus.UNCHANGED)),
            )

        val filtered = InspectionReportFilter.apply(report, IssueOutputMode.ALL)

        assertTrue(filtered === report)
    }

    private fun issue(
        title: String,
        severity: Severity,
        diffStatus: IssueDiffStatus,
    ): InspectionIssue {
        return InspectionIssue(
            ruleId = "rule",
            title = title,
            description = title,
            severity = severity,
            diffStatus = diffStatus,
        )
    }
}
