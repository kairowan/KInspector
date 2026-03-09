package org.kairowan.kinspector.reporter.html

import org.kairowan.kinspector.core.InspectionIssue
import org.kairowan.kinspector.core.InspectionReport
import org.kairowan.kinspector.core.IssueLocalization
import org.kairowan.kinspector.core.ModuleSnapshot
import org.kairowan.kinspector.core.OwnerCoverageComparison
import org.kairowan.kinspector.core.OwnerCoverageReport
import org.kairowan.kinspector.core.OwnerDriftEntry

/** kariowan: Section assembly is isolated so report structure changes do not bloat the renderer shell. */
internal object HtmlReportSections {
    fun summaryMetrics(
        report: InspectionReport,
        strings: HtmlReportStrings,
    ): List<HtmlSummaryMetric> {
        return buildList {
            add(HtmlSummaryMetric(strings.summaryMetric(SummaryLabel.MODULES), report.summary.moduleCount))
            add(HtmlSummaryMetric(strings.summaryMetric(SummaryLabel.DEPENDENCIES), report.summary.projectDependencyCount))
            add(HtmlSummaryMetric(strings.summaryMetric(SummaryLabel.ERRORS), report.summary.errorCount, "error"))
            add(HtmlSummaryMetric(strings.summaryMetric(SummaryLabel.WARNINGS), report.summary.warningCount, "warning"))
            add(HtmlSummaryMetric(strings.summaryMetric(SummaryLabel.INFO), report.summary.infoCount, "info"))
            report.baselineComparison?.let { baseline ->
                add(HtmlSummaryMetric(strings.summaryMetric(SummaryLabel.NEW), baseline.summary.newIssueCount, "error"))
                add(HtmlSummaryMetric(strings.summaryMetric(SummaryLabel.UNCHANGED), baseline.summary.unchangedIssueCount, "info"))
                add(HtmlSummaryMetric(strings.summaryMetric(SummaryLabel.FIXED), baseline.summary.fixedIssueCount, "success"))
            }
            report.ownerCoverage?.let { ownerCoverage ->
                add(HtmlSummaryMetric(strings.summaryMetric(SummaryLabel.OWNED), ownerCoverage.summary.ownedModuleCount, "success"))
                add(HtmlSummaryMetric(strings.summaryMetric(SummaryLabel.UNOWNED), ownerCoverage.summary.unownedModuleCount, "warning"))
                add(HtmlSummaryMetric(strings.summaryMetric(SummaryLabel.OWNERS), ownerCoverage.summary.ownerCount, "info"))
            }
            report.ownerCoverageComparison?.let { comparison ->
                add(HtmlSummaryMetric(strings.summaryMetric(SummaryLabel.OWNER_CHANGED), comparison.summary.ownerChangedModuleCount, "info"))
                add(HtmlSummaryMetric(strings.summaryMetric(SummaryLabel.BECAME_UNOWNED), comparison.summary.becameUnownedModuleCount, "warning"))
                add(HtmlSummaryMetric(strings.summaryMetric(SummaryLabel.NEWLY_UNOWNED), comparison.summary.newlyUnownedModuleCount, "warning"))
                add(HtmlSummaryMetric(strings.summaryMetric(SummaryLabel.RESOLVED_UNOWNED), comparison.summary.resolvedUnownedModuleCount, "success"))
            }
        }
    }

    fun buildPanels(
        report: InspectionReport,
        strings: HtmlReportStrings,
    ): List<HtmlPanel> {
        return buildList {
            add(HtmlPanel(strings.issuesPanelTitle, renderIssues(report.issues, strings)))
            report.baselineComparison?.fixedIssues
                ?.takeIf { it.isNotEmpty() }
                ?.let { add(HtmlPanel(strings.fixedIssuesPanelTitle, renderIssues(it, strings))) }
            if (report.versionCatalogs.isNotEmpty()) {
                add(HtmlPanel(strings.versionCatalogsPanelTitle, renderVersionCatalogs(report, strings)))
            }
            if (report.includedBuilds.isNotEmpty()) {
                add(HtmlPanel(strings.includedBuildsPanelTitle, renderIncludedBuilds(report, strings)))
            }
            report.ownerCoverage?.let { add(HtmlPanel(strings.ownerCoveragePanelTitle, renderOwnerCoverage(it, strings))) }
            report.ownerCoverageComparison?.let { add(HtmlPanel(strings.ownerDriftPanelTitle, renderOwnerCoverageComparison(it, strings))) }
            // kariowan: Modules come last because the module inventory is supporting context after issue triage.
            add(HtmlPanel(strings.modulesPanelTitle, renderModules(report.modules, strings)))
        }
    }

    private fun renderIssues(
        issues: List<InspectionIssue>,
        strings: HtmlReportStrings,
    ): String {
        if (issues.isEmpty()) {
            return HtmlRenderPrimitives.emptyMessage(strings.noIssuesFound)
        }

        // kariowan: HTML stays full-fidelity even when PR comments are compact because CI artifact viewers
        // need the complete issue context after a summary has already been posted elsewhere.
        return HtmlRenderPrimitives.renderTable(
            headers = listOf(
                strings.header(HeaderLabel.DIFF),
                strings.header(HeaderLabel.SEVERITY),
                strings.header(HeaderLabel.RULE),
                strings.header(HeaderLabel.TITLE),
                strings.header(HeaderLabel.LOCATION),
                strings.header(HeaderLabel.SUGGESTION),
            ),
            rows = issues.map { issue -> issueRow(issue, strings) },
        )
    }

    private fun issueRow(
        issue: InspectionIssue,
        strings: HtmlReportStrings,
    ): List<String> {
        val text = IssueLocalization.resolveIssue(issue, strings.locale)
        return listOf(
            HtmlRenderPrimitives.badge(strings.badge(issue.diffStatus), issue.diffStatus?.name?.lowercase() ?: "neutral"),
            HtmlRenderPrimitives.badge(strings.badge(issue.severity), issue.severity.name.lowercase()),
            HtmlRenderPrimitives.escape(issue.ruleId),
            "<strong>${HtmlRenderPrimitives.escape(text.title)}</strong><br><span class=\"muted\">${HtmlRenderPrimitives.escape(text.description)}</span>",
            HtmlRenderPrimitives.escape(locationText(issue, strings)),
            HtmlRenderPrimitives.escape(text.suggestion.orEmpty()),
        )
    }

    private fun renderModules(
        modules: List<ModuleSnapshot>,
        strings: HtmlReportStrings,
    ): String {
        return HtmlRenderPrimitives.renderTable(
            headers = listOf(
                strings.header(HeaderLabel.MODULE),
                strings.header(HeaderLabel.LAYER),
                strings.header(HeaderLabel.PLUGINS),
                strings.header(HeaderLabel.PROJECT_DEPS),
                strings.header(HeaderLabel.EXTERNAL_DEPS),
                strings.header(HeaderLabel.TOOLCHAIN),
                strings.header(HeaderLabel.ANDROID),
            ),
            rows = modules.map { module -> moduleRow(module) },
        )
    }

    private fun moduleRow(module: ModuleSnapshot): List<String> {
        return listOf(
            HtmlRenderPrimitives.escape(module.path),
            HtmlRenderPrimitives.escape(module.layer),
            HtmlRenderPrimitives.escape(module.pluginIds.joinToString()),
            HtmlRenderPrimitives.escape(module.projectDependencies.joinToString()),
            HtmlRenderPrimitives.escape(module.externalDependencies.joinToString()),
            HtmlRenderPrimitives.escape(module.jvmToolchain.orEmpty()),
            HtmlRenderPrimitives.escape(androidSummary(module)),
        )
    }

    private fun renderVersionCatalogs(
        report: InspectionReport,
        strings: HtmlReportStrings,
    ): String {
        return HtmlRenderPrimitives.renderTable(
            headers = listOf(
                strings.header(HeaderLabel.NAME),
                strings.header(HeaderLabel.SOURCE),
                strings.header(HeaderLabel.LIBRARIES),
                strings.header(HeaderLabel.PLUGINS),
                strings.header(HeaderLabel.BUNDLES),
            ),
            rows = report.versionCatalogs.map { catalog ->
                listOf(
                    HtmlRenderPrimitives.escape(catalog.name),
                    HtmlRenderPrimitives.escape(catalog.sourceFile),
                    HtmlRenderPrimitives.escape(catalog.libraries.joinToString { it.alias }),
                    HtmlRenderPrimitives.escape(catalog.plugins.joinToString { it.pluginId }),
                    HtmlRenderPrimitives.escape(catalog.bundles.joinToString { it.alias }),
                )
            },
        )
    }

    private fun renderIncludedBuilds(
        report: InspectionReport,
        strings: HtmlReportStrings,
    ): String {
        return HtmlRenderPrimitives.renderTable(
            headers = listOf(
                strings.header(HeaderLabel.NAME),
                strings.header(HeaderLabel.DIRECTORY),
                strings.header(HeaderLabel.PRECOMPILED_PLUGINS),
            ),
            rows = report.includedBuilds.map { includedBuild ->
                listOf(
                    HtmlRenderPrimitives.escape(includedBuild.name),
                    HtmlRenderPrimitives.escape(includedBuild.directory),
                    HtmlRenderPrimitives.escape(includedBuild.precompiledScriptPlugins.joinToString { it.pluginId }),
                )
            },
        )
    }

    private fun renderOwnerCoverage(
        ownerCoverage: OwnerCoverageReport,
        strings: HtmlReportStrings,
    ): String {
        return listOf(
            renderOwnedModules(ownerCoverage, strings),
            "<h3>${HtmlRenderPrimitives.escape(strings.unownedModulesSubheading)}</h3>",
            renderUnownedModules(ownerCoverage, strings),
        ).joinToString("\n")
    }

    private fun renderOwnedModules(
        ownerCoverage: OwnerCoverageReport,
        strings: HtmlReportStrings,
    ): String {
        val rows =
            ownerCoverage.ownedModules
                .groupBy { it.owner }
                .toSortedMap()
                .map { (owner, modules) ->
                    listOf(
                        HtmlRenderPrimitives.escape(owner),
                        HtmlRenderPrimitives.escape(modules.joinToString { it.modulePath }),
                        HtmlRenderPrimitives.escape(modules.map { it.source }.distinct().joinToString()),
                    )
                }

        return HtmlRenderPrimitives.renderTable(
            headers = listOf(
                strings.header(HeaderLabel.OWNER),
                strings.header(HeaderLabel.MODULES),
                strings.header(HeaderLabel.RESOLUTION_SOURCE),
            ),
            rows = rows,
        )
    }

    private fun renderUnownedModules(
        ownerCoverage: OwnerCoverageReport,
        strings: HtmlReportStrings,
    ): String {
        if (ownerCoverage.unownedModules.isEmpty()) {
            return HtmlRenderPrimitives.emptyMessage(strings.allModulesOwned)
        }

        return HtmlRenderPrimitives.renderTable(
            headers = listOf(
                strings.header(HeaderLabel.MODULE),
                strings.header(HeaderLabel.PACKAGE_HINT),
            ),
            rows = ownerCoverage.unownedModules.map { module ->
                listOf(
                    HtmlRenderPrimitives.escape(module.modulePath),
                    HtmlRenderPrimitives.escape(module.packageHint.orEmpty()),
                )
            },
        )
    }

    private fun renderOwnerCoverageComparison(
        comparison: OwnerCoverageComparison,
        strings: HtmlReportStrings,
    ): String {
        return listOf(
            HtmlRenderPrimitives.renderMetricTable(
                headers = listOf(strings.header(HeaderLabel.METRIC), strings.header(HeaderLabel.VALUE)),
                metrics = ownerCoverageComparisonMetrics(comparison, strings),
            ),
            renderDriftEntries(comparison, strings),
        ).joinToString("\n")
    }

    private fun ownerCoverageComparisonMetrics(
        comparison: OwnerCoverageComparison,
        strings: HtmlReportStrings,
    ): List<Pair<String, Int>> {
        return listOf(
            strings.summaryMetric(SummaryLabel.BASELINE_OWNED) to comparison.summary.baselineOwnedModuleCount,
            strings.summaryMetric(SummaryLabel.BASELINE_UNOWNED) to comparison.summary.baselineUnownedModuleCount,
            strings.summaryMetric(SummaryLabel.CURRENT_OWNED) to comparison.summary.currentOwnedModuleCount,
            strings.summaryMetric(SummaryLabel.CURRENT_UNOWNED) to comparison.summary.currentUnownedModuleCount,
            strings.summaryMetric(SummaryLabel.NEWLY_OWNED) to comparison.summary.newlyOwnedModuleCount,
            strings.summaryMetric(SummaryLabel.RESOLVED_UNOWNED) to comparison.summary.resolvedUnownedModuleCount,
            strings.summaryMetric(SummaryLabel.OWNER_CHANGED) to comparison.summary.ownerChangedModuleCount,
            strings.summaryMetric(SummaryLabel.BECAME_UNOWNED) to comparison.summary.becameUnownedModuleCount,
            strings.summaryMetric(SummaryLabel.NEWLY_UNOWNED) to comparison.summary.newlyUnownedModuleCount,
            strings.summaryMetric(SummaryLabel.STILL_UNOWNED) to comparison.summary.stillUnownedModuleCount,
            strings.summaryMetric(SummaryLabel.REMOVED_MODULES) to comparison.summary.removedModuleCount,
        )
    }

    private fun renderDriftEntries(
        comparison: OwnerCoverageComparison,
        strings: HtmlReportStrings,
    ): String {
        if (comparison.driftEntries.isEmpty()) {
            return HtmlRenderPrimitives.emptyMessage(strings.noOwnerDriftDetected)
        }

        return HtmlRenderPrimitives.renderTable(
            headers = listOf(
                strings.header(HeaderLabel.STATUS),
                strings.header(HeaderLabel.MODULE),
                strings.header(HeaderLabel.PREVIOUS_OWNER),
                strings.header(HeaderLabel.CURRENT_OWNER),
                strings.header(HeaderLabel.DETAILS),
            ),
            rows = comparison.driftEntries.map { entry ->
                listOf(
                    HtmlRenderPrimitives.escape(strings.ownerDriftStatus(entry.status)),
                    HtmlRenderPrimitives.escape(entry.modulePath),
                    HtmlRenderPrimitives.escape(entry.previousOwner.orEmpty()),
                    HtmlRenderPrimitives.escape(entry.currentOwner.orEmpty()),
                    HtmlRenderPrimitives.escape(driftDetails(entry, strings)),
                )
            },
        )
    }

    private fun driftDetails(
        entry: OwnerDriftEntry,
        strings: HtmlReportStrings,
    ): String {
        return buildList {
            entry.previousSource?.let { add(strings.driftDetailPreviousSource(it)) }
            entry.currentSource?.let { add(strings.driftDetailCurrentSource(it)) }
            entry.previousPackageHint?.let { add(strings.driftDetailPreviousHint(it)) }
            entry.currentPackageHint?.let { add(strings.driftDetailCurrentHint(it)) }
        }.joinToString(", ")
    }

    private fun locationText(
        issue: InspectionIssue,
        strings: HtmlReportStrings,
    ): String {
        val location = issue.location ?: return "-"
        return listOfNotNull(location.modulePath, location.filePath, location.lineNumber?.let(strings::locationLine)).joinToString(" | ")
    }

    private fun androidSummary(module: ModuleSnapshot): String {
        val android = module.android ?: return ""
        return listOfNotNull(
            android.namespace?.let { "namespace=$it" },
            android.compileSdk?.let { "compileSdk=$it" },
            android.minSdk?.let { "minSdk=$it" },
            android.targetSdk?.let { "targetSdk=$it" },
            if (android.composeEnabled) "compose=true" else null,
        ).joinToString(", ")
    }
}
