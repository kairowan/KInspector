package org.kairowan.kinspector.core

private data class TerminalSection(
    val title: String,
    val body: String,
)

/** kariowan: Human-readable terminal renderer for local development and quick inspection. */
class TerminalReportRenderer(
    private val locale: ReportLocale = ReportLocale.EN,
) : ReportRenderer {
    override val format: ReportFormat = ReportFormat.TERMINAL
    private val strings = TerminalReportStrings(locale)

    override fun render(report: InspectionReport): String {
        val sections = buildSections(report)
        return buildString {
            appendLine(renderHeader(report))
            sections.forEachIndexed { index, section ->
                if (index > 0) appendLine()
                appendLine(section.title)
                appendLine(section.body)
            }
        }
    }

    private fun renderHeader(report: InspectionReport): String {
        return buildString {
            appendLine("KInspector :: ${report.projectName}")
            appendLine("${strings.rootLabel.padEnd(10)} :: ${report.projectRoot}")
            appendLine("${strings.generatedLabel.padEnd(10)} :: ${report.generatedAt}")
            appendLine()
            appendLine(renderSummary(report))
            report.baselineComparison?.let { baseline ->
                appendLine(
                    "${strings.baselineLabel.padEnd(10)} :: " +
                        strings.baselineLine(
                            baselineIssueCount = baseline.summary.baselineIssueCount,
                            newIssueCount = baseline.summary.newIssueCount,
                            unchangedIssueCount = baseline.summary.unchangedIssueCount,
                            fixedIssueCount = baseline.summary.fixedIssueCount,
                        ),
                )
            }
        }
    }

    private fun renderSummary(report: InspectionReport): String {
        return "${strings.summaryLabel.padEnd(10)} :: " +
            strings.summaryLine(
                moduleCount = report.summary.moduleCount,
                projectDependencyCount = report.summary.projectDependencyCount,
                issueCount = report.summary.issueCount,
                errorCount = report.summary.errorCount,
                warningCount = report.summary.warningCount,
                infoCount = report.summary.infoCount,
            )
    }

    private fun buildSections(report: InspectionReport): List<TerminalSection> {
        return buildList {
            add(TerminalSection(strings.modulesSectionTitle, renderModules(report.modules)))
            if (report.versionCatalogs.isNotEmpty()) {
                add(TerminalSection(strings.versionCatalogsSectionTitle, renderVersionCatalogs(report.versionCatalogs)))
            }
            if (report.includedBuilds.isNotEmpty()) {
                add(TerminalSection(strings.includedBuildsSectionTitle, renderIncludedBuilds(report.includedBuilds)))
            }
            report.ownerCoverage?.let { ownerCoverage ->
                add(TerminalSection(strings.ownerCoverageSectionTitle, renderOwnerCoverage(ownerCoverage)))
            }
            report.ownerCoverageComparison?.let { comparison ->
                add(TerminalSection(strings.ownerDriftSectionTitle, renderOwnerCoverageComparison(comparison)))
            }
            add(TerminalSection(strings.issuesSectionTitle, renderIssues(report.issues)))
            report.baselineComparison?.fixedIssues
                ?.takeIf { it.isNotEmpty() }
                ?.let { fixedIssues ->
                    add(TerminalSection(strings.fixedIssuesSectionTitle, renderIssues(fixedIssues)))
                }
        }
    }

    private fun renderOwnerCoverageComparison(comparison: OwnerCoverageComparison): String {
        val driftLines =
            comparison.driftEntries.joinToString(separator = "\n") { entry ->
                buildString {
                    append("  - ${strings.ownerDriftStatus(entry.status)} ${entry.modulePath}")
                    entry.previousOwner?.let { append(" ${strings.ownerDriftPreviousOwner(it)}") }
                    entry.currentOwner?.let { append(" ${strings.ownerDriftCurrentOwner(it)}") }
                    entry.currentPackageHint?.let { append(" ${strings.ownerDriftHint(it)}") }
                }
            }

        return buildString {
            appendLine(
                "  ${strings.summaryDetailsLabel} :: " +
                    strings.ownerDriftSummary(
                        baselineOwned = comparison.summary.baselineOwnedModuleCount,
                        baselineUnowned = comparison.summary.baselineUnownedModuleCount,
                        currentOwned = comparison.summary.currentOwnedModuleCount,
                        currentUnowned = comparison.summary.currentUnownedModuleCount,
                    ),
            )
            appendLine(
                "  ${strings.changesLabel} :: " +
                    strings.ownerDriftChanges(
                        newlyOwned = comparison.summary.newlyOwnedModuleCount,
                        resolvedUnowned = comparison.summary.resolvedUnownedModuleCount,
                        ownerChanged = comparison.summary.ownerChangedModuleCount,
                        becameUnowned = comparison.summary.becameUnownedModuleCount,
                        newlyUnowned = comparison.summary.newlyUnownedModuleCount,
                        stillUnowned = comparison.summary.stillUnownedModuleCount,
                        removed = comparison.summary.removedModuleCount,
                    ),
            )
            appendLine("  ${strings.driftLabel}:")
            append(driftLines.ifBlank { "  ${strings.none}" })
        }
    }

    private fun renderModules(modules: List<ModuleSnapshot>): String {
        if (modules.isEmpty()) return "  ${strings.none}"

        return modules.joinToString(separator = "\n") { module ->
            val androidSummary =
                module.android?.let { android ->
                    " android=[namespace=${android.namespace ?: "-"}, compileSdk=${android.compileSdk ?: "-"}]"
                }.orEmpty()
            "  - ${module.path} [layer=${module.layer}, toolchain=${module.jvmToolchain ?: "-"}] " +
                "deps=${module.projectDependencies.joinToString(prefix = "[", postfix = "]")}$androidSummary"
        }
    }

    private fun renderVersionCatalogs(catalogs: List<VersionCatalogSnapshot>): String {
        return catalogs.joinToString(separator = "\n") { catalog ->
            "  - ${catalog.name} [libraries=${catalog.libraries.size}, plugins=${catalog.plugins.size}, bundles=${catalog.bundles.size}]"
        }
    }

    private fun renderIncludedBuilds(includedBuilds: List<IncludedBuildSnapshot>): String {
        return includedBuilds.joinToString(separator = "\n") { includedBuild ->
            "  - ${includedBuild.name} [precompiledPlugins=${includedBuild.precompiledScriptPlugins.joinToString { it.pluginId }}]"
        }
    }

    private fun renderOwnerCoverage(ownerCoverage: OwnerCoverageReport): String {
        val ownerLines =
            ownerCoverage.ownedModules
                .groupBy { it.owner }
                .entries
                .sortedBy { it.key }
                .joinToString(separator = "\n") { (owner, modules) ->
                    "  - $owner [modules=${modules.size}] ${modules.joinToString { it.modulePath }}"
                }

        val unresolvedLines =
            ownerCoverage.unownedModules
                .joinToString(separator = "\n") { module ->
                    val hint = module.packageHint?.let { " ${strings.ownerCoverageHint(it)}" }.orEmpty()
                    "  - ${module.modulePath}$hint"
                }

        return buildString {
            appendLine(
                "  ${strings.summaryDetailsLabel} :: " +
                    strings.ownerCoverageSummary(
                        totalModules = ownerCoverage.summary.totalModules,
                        ownedModules = ownerCoverage.summary.ownedModuleCount,
                        unownedModules = ownerCoverage.summary.unownedModuleCount,
                        ownerCount = ownerCoverage.summary.ownerCount,
                    ),
            )
            if (ownerLines.isNotBlank()) {
                appendLine("  ${strings.ownersLabel}:")
                appendLine(ownerLines)
            }
            appendLine("  ${strings.unresolvedLabel}:")
            append(unresolvedLines.ifBlank { "  ${strings.none}" })
        }
    }

    private fun renderIssues(issues: List<InspectionIssue>): String {
        if (issues.isEmpty()) return "  ${strings.noIssuesFound}"

        return issues.joinToString(separator = "\n\n") { issue ->
            val text = IssueLocalization.resolveIssue(issue, locale)
            buildString {
                val diffPrefix = issue.diffStatus?.let { "[${strings.issueDiffStatus(it)}]" }.orEmpty()
                append("  $diffPrefix[${strings.severity(issue.severity)}] ${issue.ruleId} :: ${text.title}")
                append("\n")
                append("  ${text.description}")
                issue.location?.let { location ->
                    val formattedLocation =
                        listOfNotNull(
                            location.modulePath,
                            location.filePath,
                            location.lineNumber?.let(strings::lineNumber),
                        ).joinToString(" | ")
                    if (formattedLocation.isNotBlank()) {
                        append("\n  ${strings.issueLocationLabel(formattedLocation)}")
                    }
                }
                text.suggestion?.takeIf { it.isNotBlank() }?.let {
                    append("\n  ${strings.issueSuggestionLabel(it)}")
                }
            }
        }
    }
}
