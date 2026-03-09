package org.kairowan.kinspector.reporter.markdown

import org.kairowan.kinspector.core.CompactIssueSortStrategy
import org.kairowan.kinspector.core.InspectionIssue
import org.kairowan.kinspector.core.InspectionReport
import org.kairowan.kinspector.core.MarkdownOverflowStrategy
import org.kairowan.kinspector.core.OwnerCoverageComparison
import org.kairowan.kinspector.core.OwnerCoverageReport
import org.kairowan.kinspector.core.OwnerDriftEntry
import org.kairowan.kinspector.core.OwnerDriftGate
import org.kairowan.kinspector.core.IssueLocalization
import org.kairowan.kinspector.core.Severity

/** kariowan: Markdown section assembly stays isolated so full and compact modes evolve without bloating the renderer shell. */
internal object MarkdownReportSections {
    fun renderFull(
        report: InspectionReport,
        strings: MarkdownReportStrings,
    ): String {
        return MarkdownRenderPrimitives.document(
            strings,
            MarkdownRenderPrimitives.renderSummaryTable(fullSummaryMetrics(report, strings), strings),
            report.ownerCoverage?.let {
                MarkdownRenderPrimitives.renderSection(strings.ownerCoverageSectionTitle, renderOwnerCoverage(it, strings))
            },
            report.ownerCoverageComparison?.let { comparison ->
                MarkdownRenderPrimitives.renderSection(strings.ownerDriftSectionTitle, renderOwnerCoverageComparison(comparison, strings))
            },
            MarkdownRenderPrimitives.renderSection(
                strings.issueSectionTitle(report.baselineComparison != null),
                renderIssues(
                    issues = report.issues,
                    overflowLabel = localizedOverflowLabel(strings, "issue", "问题"),
                    strings = strings,
                ),
            ),
            report.baselineComparison?.fixedIssues
                ?.takeIf { it.isNotEmpty() }
                ?.let { fixedIssues ->
                    MarkdownRenderPrimitives.renderSection(
                        strings.fixedIssuesSectionTitle,
                        renderIssues(
                            issues = fixedIssues,
                            overflowLabel = localizedOverflowLabel(strings, "issue", "问题"),
                            strings = strings,
                        ),
                    )
                },
        )
    }

    fun renderCompact(
        report: InspectionReport,
        itemLimit: Int,
        overflowStrategy: MarkdownOverflowStrategy,
        issueSortStrategy: CompactIssueSortStrategy,
        strings: MarkdownReportStrings,
    ): String {
        // kariowan: Compact mode is optimized for PR review signal. It keeps only summary data,
        // owner drift, and issue deltas so large repositories do not spam reviewers with full tables.
        val actionableOwnerDrift = OwnerDriftGate.actionableEntries(report)
        val sortedCurrentIssues = sortIssuesForCompact(report.issues, issueSortStrategy)
        val sortedFixedIssues = sortIssuesForCompact(report.baselineComparison?.fixedIssues.orEmpty(), issueSortStrategy)

        return MarkdownRenderPrimitives.document(
            strings,
            MarkdownRenderPrimitives.renderSummaryTable(compactSummaryMetrics(report, strings), strings),
            MarkdownRenderPrimitives.renderSection(
                strings.ownerDriftSummarySectionTitle,
                renderCompactOwnerDrift(
                    comparison = report.ownerCoverageComparison,
                    actionableEntries = actionableOwnerDrift,
                    itemLimit = itemLimit,
                    overflowStrategy = overflowStrategy,
                    strings = strings,
                ),
            ),
            MarkdownRenderPrimitives.renderSection(
                strings.compactIssueSectionTitle(report.baselineComparison != null),
                renderIssues(
                    issues = sortedCurrentIssues,
                    itemLimit = itemLimit,
                    overflowStrategy = overflowStrategy,
                    overflowLabel = localizedOverflowLabel(strings, "issue", "问题"),
                    strings = strings,
                ),
            ),
            sortedFixedIssues.takeIf { it.isNotEmpty() }?.let {
                MarkdownRenderPrimitives.renderSection(
                    strings.fixedIssuesSectionTitle,
                    renderIssues(
                        issues = it,
                        itemLimit = itemLimit,
                        overflowStrategy = overflowStrategy,
                        overflowLabel = localizedOverflowLabel(strings, "fixed issue", "已修复问题"),
                        strings = strings,
                    ),
                )
            },
        )
    }

    private fun fullSummaryMetrics(
        report: InspectionReport,
        strings: MarkdownReportStrings,
    ): List<SummaryMetric> {
        return buildList {
            addAll(baseSummaryMetrics(report, visibleIssueLabel = strings.issuesMetricLabel, strings = strings))
            report.baselineComparison?.let { baseline ->
                add(strings.metricNew(baseline.summary.newIssueCount))
                add(strings.metricUnchanged(baseline.summary.unchangedIssueCount))
                add(strings.metricFixed(baseline.summary.fixedIssueCount))
            }
            report.ownerCoverage?.let { ownerCoverage ->
                add(strings.metricOwnedModules(ownerCoverage.summary.ownedModuleCount))
                add(strings.metricUnownedModules(ownerCoverage.summary.unownedModuleCount))
                add(strings.metricOwners(ownerCoverage.summary.ownerCount))
            }
            report.ownerCoverageComparison?.let { comparison ->
                add(strings.metricOwnerChanged(comparison.summary.ownerChangedModuleCount))
                add(strings.metricBecameUnowned(comparison.summary.becameUnownedModuleCount))
                add(strings.metricNewlyUnowned(comparison.summary.newlyUnownedModuleCount))
                add(strings.metricResolvedUnowned(comparison.summary.resolvedUnownedModuleCount))
            }
        }
    }

    private fun compactSummaryMetrics(
        report: InspectionReport,
        strings: MarkdownReportStrings,
    ): List<SummaryMetric> {
        return buildList {
            addAll(baseSummaryMetrics(report, visibleIssueLabel = strings.visibleIssuesMetricLabel, strings = strings))
            report.baselineComparison?.let { baseline ->
                add(strings.metricNew(baseline.summary.newIssueCount))
                add(strings.metricFixed(baseline.summary.fixedIssueCount))
            }
            report.ownerCoverageComparison?.let { comparison ->
                add(strings.metricOwnerChanged(comparison.summary.ownerChangedModuleCount))
                add(strings.metricBecameUnowned(comparison.summary.becameUnownedModuleCount))
                add(strings.metricNewlyUnowned(comparison.summary.newlyUnownedModuleCount))
                add(strings.metricResolvedUnowned(comparison.summary.resolvedUnownedModuleCount))
            }
        }
    }

    private fun baseSummaryMetrics(
        report: InspectionReport,
        visibleIssueLabel: String,
        strings: MarkdownReportStrings,
    ): List<SummaryMetric> {
        return listOf(
            strings.metricProject("`${report.projectName}`"),
            strings.metricModules(report.summary.moduleCount),
            SummaryMetric(visibleIssueLabel, report.summary.issueCount),
            strings.metricErrors(report.summary.errorCount),
            strings.metricWarnings(report.summary.warningCount),
            strings.metricInfo(report.summary.infoCount),
        )
    }

    private fun renderOwnerCoverageComparison(
        comparison: OwnerCoverageComparison,
        strings: MarkdownReportStrings,
    ): String {
        return listOf(
            MarkdownRenderPrimitives.renderSummaryTable(ownerCoverageComparisonMetrics(comparison, strings), strings),
            renderOwnerDriftEntries(comparison.driftEntries, strings.noOwnerDriftDetected, strings),
        ).joinToString("\n\n")
    }

    private fun ownerCoverageComparisonMetrics(
        comparison: OwnerCoverageComparison,
        strings: MarkdownReportStrings,
    ): List<SummaryMetric> {
        return listOf(
            strings.metricBaselineOwned(comparison.summary.baselineOwnedModuleCount),
            strings.metricBaselineUnowned(comparison.summary.baselineUnownedModuleCount),
            strings.metricCurrentOwned(comparison.summary.currentOwnedModuleCount),
            strings.metricCurrentUnowned(comparison.summary.currentUnownedModuleCount),
            strings.metricNewlyOwned(comparison.summary.newlyOwnedModuleCount),
            strings.metricResolvedUnowned(comparison.summary.resolvedUnownedModuleCount),
            strings.metricOwnerChanged(comparison.summary.ownerChangedModuleCount),
            strings.metricBecameUnowned(comparison.summary.becameUnownedModuleCount),
            strings.metricNewlyUnowned(comparison.summary.newlyUnownedModuleCount),
            strings.metricStillUnowned(comparison.summary.stillUnownedModuleCount),
            strings.metricRemovedModules(comparison.summary.removedModuleCount),
        )
    }

    private fun renderCompactOwnerDrift(
        comparison: OwnerCoverageComparison?,
        actionableEntries: List<OwnerDriftEntry>,
        itemLimit: Int,
        overflowStrategy: MarkdownOverflowStrategy,
        strings: MarkdownReportStrings,
    ): String {
        if (comparison == null) {
            return strings.noOwnerDriftBaselineAvailable
        }

        val summary =
            MarkdownRenderPrimitives.renderSummaryTable(
                listOf(
                    strings.metricActionableDrift(actionableEntries.size),
                    strings.metricOwnerChanged(comparison.summary.ownerChangedModuleCount),
                    strings.metricBecameUnowned(comparison.summary.becameUnownedModuleCount),
                    strings.metricNewlyUnowned(comparison.summary.newlyUnownedModuleCount),
                    strings.metricResolvedUnowned(comparison.summary.resolvedUnownedModuleCount),
                ),
                strings,
            )

        val details =
            if (actionableEntries.isEmpty()) {
                strings.noActionableOwnerDriftDetected
            } else {
                MarkdownRenderPrimitives.renderLimitedTable(
                    rows = actionableEntries,
                    itemLimit = itemLimit,
                    overflowStrategy = overflowStrategy,
                    overflowLabel = localizedOverflowLabel(strings, "owner drift entry", "owner 漂移条目"),
                    strings = strings,
                    header = strings.ownerDriftHeader,
                    rowRenderer = { ownerDriftRow(it, strings) },
                )
            }

        return listOf(summary, details).joinToString("\n\n")
    }

    private fun renderOwnerCoverage(
        ownerCoverage: OwnerCoverageReport,
        strings: MarkdownReportStrings,
    ): String {
        return listOf(
            "### ${strings.ownersSubsectionTitle}",
            renderOwnerCoverageOwners(ownerCoverage, strings),
            "### ${strings.unownedModulesSubsectionTitle}",
            renderUnownedModules(ownerCoverage, strings),
        ).joinToString("\n\n")
    }

    private fun renderOwnerCoverageOwners(
        ownerCoverage: OwnerCoverageReport,
        strings: MarkdownReportStrings,
    ): String {
        if (ownerCoverage.ownedModules.isEmpty()) {
            return strings.noOwnedModules
        }

        val rows =
            ownerCoverage.ownedModules
                .groupBy { it.owner }
                .toSortedMap()
                .map { (owner, modules) ->
                    "| `$owner` | ${modules.joinToString("<br>") { "`${it.modulePath}`" }} | ${modules.map { it.source }.distinct().joinToString("<br>")} |"
                }

        return markdownTable(
            header = strings.ownerTableHeader,
            rows = rows,
        )
    }

    private fun renderUnownedModules(
        ownerCoverage: OwnerCoverageReport,
        strings: MarkdownReportStrings,
    ): String {
        if (ownerCoverage.unownedModules.isEmpty()) {
            return strings.noUnownedModules
        }

        val rows =
            ownerCoverage.unownedModules.map { module ->
                "| `${module.modulePath}` | ${module.packageHint?.let { "`$it`" } ?: "-"} |"
            }

        return markdownTable(
            header = strings.unownedModuleHeader,
            rows = rows,
        )
    }

    private fun renderOwnerDriftEntries(
        driftEntries: List<OwnerDriftEntry>,
        emptyMessage: String,
        strings: MarkdownReportStrings,
    ): String {
        if (driftEntries.isEmpty()) {
            return emptyMessage
        }

        return markdownTable(
            header = strings.ownerDriftHeader,
            rows = driftEntries.map { ownerDriftRow(it, strings) },
        )
    }

    private fun ownerDriftRow(
        entry: OwnerDriftEntry,
        strings: MarkdownReportStrings,
    ): String {
        return "| `${strings.ownerDriftStatus(entry.status)}` | `${entry.modulePath}` | ${MarkdownRenderPrimitives.valueCell(entry.previousOwner)} | ${MarkdownRenderPrimitives.valueCell(entry.currentOwner)} | ${driftDetails(entry, strings)} |"
    }

    private fun driftDetails(
        entry: OwnerDriftEntry,
        strings: MarkdownReportStrings,
    ): String {
        return buildList {
            entry.previousSource?.let { add(strings.driftDetailPreviousSource(it)) }
            entry.currentSource?.let { add(strings.driftDetailCurrentSource(it)) }
            entry.previousPackageHint?.let { add(strings.driftDetailPreviousHint(it)) }
            entry.currentPackageHint?.let { add(strings.driftDetailCurrentHint(it)) }
        }.joinToString("<br>").ifBlank { "-" }
    }

    private fun renderIssues(
        issues: List<InspectionIssue>,
        itemLimit: Int? = null,
        overflowStrategy: MarkdownOverflowStrategy? = null,
        overflowLabel: String,
        strings: MarkdownReportStrings,
    ): String {
        if (issues.isEmpty()) {
            return strings.noIssuesFound
        }

        return MarkdownRenderPrimitives.renderLimitedTable(
            rows = issues,
            itemLimit = itemLimit,
            overflowStrategy = overflowStrategy,
            overflowLabel = overflowLabel,
            strings = strings,
            header = strings.issueHeader,
        ) { issue ->
            val text = IssueLocalization.resolveIssue(issue, strings.locale)
            "| ${strings.severity(issue.severity)} | `${issue.ruleId}` | ${MarkdownRenderPrimitives.escape(text.title)} | ${MarkdownRenderPrimitives.escape(MarkdownRenderPrimitives.location(issue, strings))} |"
        }
    }

    private fun markdownTable(
        header: List<String>,
        rows: List<String>,
    ): String {
        return buildString {
            header.forEach(::appendLine)
            rows.forEach(::appendLine)
        }.trimEnd()
    }

    private fun sortIssuesForCompact(
        issues: List<InspectionIssue>,
        issueSortStrategy: CompactIssueSortStrategy,
    ): List<InspectionIssue> {
        return when (issueSortStrategy) {
            CompactIssueSortStrategy.DEFAULT -> issues
            CompactIssueSortStrategy.SEVERITY ->
                // kariowan: Severity-first ordering is only applied in compact mode because the full
                // renderer should preserve the stable report order produced by the inspection pipeline.
                issues.sortedWith(
                    compareByDescending<InspectionIssue> { severityRank(it.severity) }
                        .thenBy { it.ruleId }
                        .thenBy { it.title },
                )
        }
    }

    private fun severityRank(severity: Severity): Int {
        return when (severity) {
            Severity.ERROR -> 3
            Severity.WARNING -> 2
            Severity.INFO -> 1
        }
    }

    private fun localizedOverflowLabel(
        strings: MarkdownReportStrings,
        english: String,
        chinese: String,
    ): String {
        return when (strings.locale) {
            org.kairowan.kinspector.core.ReportLocale.ZH_CN -> chinese
            else -> english
        }
    }
}
