package org.kairowan.kinspector.reporter.markdown

import org.kairowan.kinspector.core.BaselineComparison
import org.kairowan.kinspector.core.BaselineComparisonSummary
import org.kairowan.kinspector.core.CompactIssueSortStrategy
import org.kairowan.kinspector.core.InspectionIssue
import org.kairowan.kinspector.core.InspectionReport
import org.kairowan.kinspector.core.InspectionSummary
import org.kairowan.kinspector.core.IssueDiffStatus
import org.kairowan.kinspector.core.IssueLocation
import org.kairowan.kinspector.core.MarkdownOverflowStrategy
import org.kairowan.kinspector.core.MarkdownSummaryMode
import org.kairowan.kinspector.core.OwnerCoverageReport
import org.kairowan.kinspector.core.OwnerCoverageComparison
import org.kairowan.kinspector.core.OwnerCoverageComparisonSummary
import org.kairowan.kinspector.core.OwnerDriftEntry
import org.kairowan.kinspector.core.OwnerDriftStatus
import org.kairowan.kinspector.core.OwnerCoverageSummary
import org.kairowan.kinspector.core.OwnedModuleSnapshot
import org.kairowan.kinspector.core.ReportLocale
import org.kairowan.kinspector.core.Severity
import org.kairowan.kinspector.core.UnownedModuleSnapshot
import org.kairowan.kinspector.core.localizedMessage
import kotlin.test.Test
import kotlin.test.assertTrue

class MarkdownSummaryRendererTest {
    @Test
    fun `renders chinese locale headings when requested`() {
        val report =
            InspectionReport(
                toolName = "KInspector",
                projectName = "fixture",
                projectRoot = "/workspace/project",
                generatedAt = "2026-03-06T00:00:00+08:00",
                summary =
                    InspectionSummary(
                        moduleCount = 1,
                        projectDependencyCount = 0,
                        externalDependencyCount = 0,
                        issueCount = 1,
                        errorCount = 1,
                        warningCount = 0,
                        infoCount = 0,
                    ),
                modules = emptyList(),
                issues =
                    listOf(
                        InspectionIssue(
                            ruleId = "architecture.boundary",
                            title = "Module owner is unresolved",
                            description = "owner missing",
                            severity = Severity.ERROR,
                            location = IssueLocation(modulePath = ":feature:feed", lineNumber = 42),
                            titleMessage = localizedMessage("issue.architecture.missing-owner.title"),
                            descriptionMessage =
                                localizedMessage(
                                    "issue.architecture.missing-owner.description",
                                    "modulePath" to ":feature:feed",
                                    "packageHint" to "com.example.feature",
                                ),
                        ),
                    ),
            )

        val markdown = MarkdownSummaryRenderer(locale = ReportLocale.ZH_CN).render(report)

        assertTrue(markdown.contains("# KInspector PR 摘要"))
        assertTrue(markdown.contains("## 问题列表"))
        assertTrue(markdown.contains("| 严重级别 | 规则 | 标题 | 位置 |"))
        assertTrue(markdown.contains("模块 Owner 未解析"))
        assertTrue(markdown.contains("错误"))
        assertTrue(markdown.contains("第 42 行"))
    }

    @Test
    fun `renders unowned modules and new issues for PR summary`() {
        val report =
            InspectionReport(
                toolName = "KInspector",
                projectName = "fixture",
                projectRoot = "/workspace/project",
                generatedAt = "2026-03-06T00:00:00+08:00",
                summary =
                    InspectionSummary(
                        moduleCount = 3,
                        projectDependencyCount = 2,
                        externalDependencyCount = 0,
                        issueCount = 1,
                        errorCount = 1,
                        warningCount = 0,
                        infoCount = 0,
                    ),
                modules = emptyList(),
                issues =
                    listOf(
                        InspectionIssue(
                            ruleId = "architecture.boundary",
                            title = "Disallowed owner dependency",
                            description = "owner violation",
                            severity = Severity.ERROR,
                            diffStatus = IssueDiffStatus.NEW,
                            location = IssueLocation(modulePath = ":feature:feed"),
                        ),
                    ),
                ownerCoverage =
                    OwnerCoverageReport(
                        summary =
                            OwnerCoverageSummary(
                                totalModules = 2,
                                ownedModuleCount = 1,
                                unownedModuleCount = 1,
                                ownerCount = 1,
                            ),
                        ownedModules = listOf(OwnedModuleSnapshot(":app", "shell", "moduleOwners")),
                        unownedModules = listOf(UnownedModuleSnapshot(":missing", "com.example.missing")),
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
                        driftEntries = listOf(OwnerDriftEntry(":missing", OwnerDriftStatus.STILL_UNOWNED, currentPackageHint = "com.example.missing")),
                    ),
                baselineComparison =
                    BaselineComparison(
                        summary =
                            BaselineComparisonSummary(
                                baselineIssueCount = 1,
                                currentIssueCount = 1,
                                newIssueCount = 1,
                                unchangedIssueCount = 0,
                                fixedIssueCount = 0,
                            ),
                    ),
            )

        val markdown = MarkdownSummaryRenderer().render(report)

        assertTrue(markdown.contains("# KInspector PR Summary"))
        assertTrue(markdown.contains("## Owner Coverage"))
        assertTrue(markdown.contains("## Owner Drift"))
        assertTrue(markdown.contains("`STILL_UNOWNED`"))
        assertTrue(markdown.contains("`:missing`"))
        assertTrue(markdown.contains("## New Issues"))
        assertTrue(markdown.contains("`architecture.boundary`"))
    }

    @Test
    fun `compact mode keeps only new fixed and owner drift summary sections`() {
        val report =
            InspectionReport(
                toolName = "KInspector",
                projectName = "fixture",
                projectRoot = "/workspace/project",
                generatedAt = "2026-03-06T00:00:00+08:00",
                summary =
                    InspectionSummary(
                        moduleCount = 3,
                        projectDependencyCount = 2,
                        externalDependencyCount = 0,
                        issueCount = 1,
                        errorCount = 0,
                        warningCount = 1,
                        infoCount = 0,
                    ),
                modules = emptyList(),
                issues =
                    listOf(
                        InspectionIssue(
                            ruleId = "architecture.boundary",
                            title = "Module owner is unresolved",
                            description = "owner missing",
                            severity = Severity.WARNING,
                            diffStatus = IssueDiffStatus.NEW,
                            location = IssueLocation(modulePath = ":feature:feed"),
                        ),
                    ),
                ownerCoverage =
                    OwnerCoverageReport(
                        summary =
                            OwnerCoverageSummary(
                                totalModules = 2,
                                ownedModuleCount = 1,
                                unownedModuleCount = 1,
                                ownerCount = 1,
                            ),
                        ownedModules = listOf(OwnedModuleSnapshot(":app", "shell", "moduleOwners")),
                        unownedModules = listOf(UnownedModuleSnapshot(":missing", "com.example.missing")),
                    ),
                ownerCoverageComparison =
                    OwnerCoverageComparison(
                        summary =
                            OwnerCoverageComparisonSummary(
                                baselineOwnedModuleCount = 2,
                                baselineUnownedModuleCount = 0,
                                currentOwnedModuleCount = 1,
                                currentUnownedModuleCount = 1,
                                newlyOwnedModuleCount = 0,
                                resolvedUnownedModuleCount = 0,
                                ownerChangedModuleCount = 0,
                                becameUnownedModuleCount = 2,
                                newlyUnownedModuleCount = 0,
                                stillUnownedModuleCount = 0,
                                removedModuleCount = 0,
                            ),
                        driftEntries =
                            listOf(
                                OwnerDriftEntry(":missing", OwnerDriftStatus.BECAME_UNOWNED, previousOwner = "feature-team", currentPackageHint = "com.example.missing"),
                                OwnerDriftEntry(":legacy", OwnerDriftStatus.BECAME_UNOWNED, previousOwner = "legacy-team", currentPackageHint = "com.example.legacy"),
                            ),
                    ),
                baselineComparison =
                    BaselineComparison(
                        summary =
                            BaselineComparisonSummary(
                                baselineIssueCount = 2,
                                currentIssueCount = 1,
                                newIssueCount = 1,
                                unchangedIssueCount = 0,
                                fixedIssueCount = 1,
                            ),
                        fixedIssues =
                            listOf(
                                InspectionIssue(
                                    ruleId = "dependency.circular",
                                    title = "Cycle fixed",
                                    description = "fixed",
                                    severity = Severity.WARNING,
                                    diffStatus = IssueDiffStatus.FIXED,
                                ),
                            ),
                    ),
            )

        val markdown =
            MarkdownSummaryRenderer(
                mode = MarkdownSummaryMode.COMPACT,
                compactItemLimit = 1,
                compactOverflowStrategy = MarkdownOverflowStrategy.COLLAPSE,
            ).render(report)

        assertTrue(markdown.contains("## Owner Drift Summary"))
        assertTrue(markdown.contains("## New Issues"))
        assertTrue(markdown.contains("## Fixed Issues"))
        assertTrue(markdown.contains("`BECAME_UNOWNED`"))
        assertTrue(!markdown.contains("## Owner Coverage"))
        assertTrue(markdown.contains("<details>"))
        assertTrue(markdown.contains("Show 1 more owner drift entry"))
    }

    @Test
    fun `compact mode can truncate overflow instead of collapsing`() {
        val report =
            InspectionReport(
                toolName = "KInspector",
                projectName = "fixture",
                projectRoot = "/workspace/project",
                generatedAt = "2026-03-06T00:00:00+08:00",
                summary =
                    InspectionSummary(
                        moduleCount = 2,
                        projectDependencyCount = 0,
                        externalDependencyCount = 0,
                        issueCount = 2,
                        errorCount = 0,
                        warningCount = 2,
                        infoCount = 0,
                    ),
                modules = emptyList(),
                issues =
                    listOf(
                        InspectionIssue(ruleId = "r1", title = "Issue 1", description = "d1", severity = Severity.WARNING, diffStatus = IssueDiffStatus.NEW),
                        InspectionIssue(ruleId = "r2", title = "Issue 2", description = "d2", severity = Severity.WARNING, diffStatus = IssueDiffStatus.NEW),
                    ),
                ownerCoverageComparison =
                    OwnerCoverageComparison(
                        summary =
                            OwnerCoverageComparisonSummary(
                                baselineOwnedModuleCount = 1,
                                baselineUnownedModuleCount = 0,
                                currentOwnedModuleCount = 1,
                                currentUnownedModuleCount = 0,
                                newlyOwnedModuleCount = 0,
                                resolvedUnownedModuleCount = 0,
                                ownerChangedModuleCount = 0,
                                becameUnownedModuleCount = 0,
                                newlyUnownedModuleCount = 0,
                                stillUnownedModuleCount = 0,
                                removedModuleCount = 0,
                            ),
                    ),
                baselineComparison =
                    BaselineComparison(
                        summary =
                            BaselineComparisonSummary(
                                baselineIssueCount = 2,
                                currentIssueCount = 2,
                                newIssueCount = 2,
                                unchangedIssueCount = 0,
                                fixedIssueCount = 0,
                            ),
                    ),
            )

        val markdown =
            MarkdownSummaryRenderer(
                mode = MarkdownSummaryMode.COMPACT,
                compactItemLimit = 1,
                compactOverflowStrategy = MarkdownOverflowStrategy.TRUNCATE,
            ).render(report)

        assertTrue(markdown.contains("_Truncated. 1 more issue omitted._"))
        assertTrue(!markdown.contains("<details>"))
    }

    @Test
    fun `compact mode can prioritize higher severity issues`() {
        val report =
            InspectionReport(
                toolName = "KInspector",
                projectName = "fixture",
                projectRoot = "/workspace/project",
                generatedAt = "2026-03-06T00:00:00+08:00",
                summary =
                    InspectionSummary(
                        moduleCount = 2,
                        projectDependencyCount = 0,
                        externalDependencyCount = 0,
                        issueCount = 2,
                        errorCount = 1,
                        warningCount = 1,
                        infoCount = 0,
                    ),
                modules = emptyList(),
                issues =
                    listOf(
                        InspectionIssue(ruleId = "warning.rule", title = "Warning first", description = "warn", severity = Severity.WARNING, diffStatus = IssueDiffStatus.NEW),
                        InspectionIssue(ruleId = "error.rule", title = "Error second", description = "error", severity = Severity.ERROR, diffStatus = IssueDiffStatus.NEW),
                    ),
                baselineComparison =
                    BaselineComparison(
                        summary =
                            BaselineComparisonSummary(
                                baselineIssueCount = 2,
                                currentIssueCount = 2,
                                newIssueCount = 2,
                                unchangedIssueCount = 0,
                                fixedIssueCount = 0,
                            ),
                    ),
            )

        val markdown =
            MarkdownSummaryRenderer(
                mode = MarkdownSummaryMode.COMPACT,
                compactItemLimit = 1,
                compactOverflowStrategy = MarkdownOverflowStrategy.COLLAPSE,
                compactIssueSortStrategy = CompactIssueSortStrategy.SEVERITY,
            ).render(report)

        assertTrue(markdown.indexOf("`error.rule`") < markdown.indexOf("`warning.rule`"), markdown)
    }
}
