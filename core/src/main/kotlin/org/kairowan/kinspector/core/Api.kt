package org.kairowan.kinspector.core

import kotlinx.serialization.Serializable
import java.nio.file.Path
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

/** kariowan: Minimal request object passed into scanners so invocation context stays explicit. */
data class ScanRequest(
    val projectDir: Path,
)

/** kariowan: Stable metadata that identifies and describes one inspection rule. */
@Serializable
data class RuleDescriptor(
    val id: String,
    val title: String,
    val description: String,
    val defaultSeverity: Severity,
    val titleMessageKey: String? = null,
    val descriptionMessageKey: String? = null,
)

/** kariowan: Typed view over config that rules use to resolve enablement, severity, and architecture policy. */
class RuleContext(
    private val config: KInspectorConfig,
) {
    fun isEnabled(rule: InspectionRule): Boolean = config.rules[rule.descriptor.id]?.enabled ?: true

    fun severity(rule: InspectionRule): Severity = config.rules[rule.descriptor.id]?.severity ?: rule.descriptor.defaultSeverity

    fun params(ruleId: String): Map<String, String> = config.rules[ruleId]?.params.orEmpty()

    fun architecture(): ArchitectureConfiguration = config.architecture
}

/** kariowan: Scanner contract that turns a project directory into normalized project facts. */
interface ProjectScanner {
    fun scan(request: ScanRequest, config: KInspectorConfig = KInspectorConfig()): ProjectSnapshot
}

/** kariowan: Rule contract that inspects normalized project facts and emits normalized issues. */
interface InspectionRule {
    val descriptor: RuleDescriptor

    fun inspect(project: ProjectSnapshot, context: RuleContext): List<InspectionIssue>
}

fun InspectionRule.issue(
    title: String,
    description: String,
    location: IssueLocation? = null,
    suggestion: String? = null,
    relatedModules: List<String> = emptyList(),
    severity: Severity = descriptor.defaultSeverity,
    titleMessage: LocalizedMessageRef? = null,
    descriptionMessage: LocalizedMessageRef? = null,
    suggestionMessage: LocalizedMessageRef? = null,
): InspectionIssue {
    return InspectionIssue(
        ruleId = descriptor.id,
        title = title,
        description = description,
        severity = severity,
        location = location,
        suggestion = suggestion,
        relatedModules = relatedModules,
        titleMessage = titleMessage,
        descriptionMessage = descriptionMessage,
        suggestionMessage = suggestionMessage,
    )
}

fun localizedMessage(
    key: String,
    vararg params: Pair<String, Any?>,
): LocalizedMessageRef {
    return LocalizedMessageRef(
        key = key,
        params =
            params.associate { (name, value) ->
                name to value.toString()
            },
    )
}

/** kariowan: Renderer contract used by CLI, Gradle plugin, and tests to produce output formats. */
interface ReportRenderer {
    val format: ReportFormat

    fun render(report: InspectionReport): String
}

/** kariowan: Central report builder that applies stable sorting and summary aggregation to raw issues. */
object InspectionReportFactory {
    fun create(
        project: ProjectSnapshot,
        issues: List<InspectionIssue>,
        rules: List<RuleDescriptor> = emptyList(),
        toolName: String = "KInspector",
        ownerCoverage: OwnerCoverageReport? = null,
        ownerCoverageComparison: OwnerCoverageComparison? = null,
        baselineComparison: BaselineComparison? = null,
    ): InspectionReport {
        val summary =
            InspectionSummary(
                moduleCount = project.modules.size,
                projectDependencyCount = project.modules.sumOf { it.projectDependencies.size },
                externalDependencyCount = project.modules.sumOf { it.externalDependencies.size },
                issueCount = issues.size,
                errorCount = issues.count { it.severity == Severity.ERROR },
                warningCount = issues.count { it.severity == Severity.WARNING },
                infoCount = issues.count { it.severity == Severity.INFO },
            )

        return InspectionReport(
            toolName = toolName,
            projectName = project.name,
            projectRoot = project.rootDirectory,
            generatedAt = OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
            summary = summary,
            rules = rules.sortedBy { it.id },
            modules = project.modules.sortedBy { it.path },
            versionCatalogs = project.versionCatalogs.sortedBy { it.name },
            includedBuilds = project.includedBuilds.sortedBy { it.name },
            issues =
                issues.sortedWith(
                    compareByDescending<InspectionIssue> { severityRank(it.severity) }
                        .thenByDescending { diffRank(it.diffStatus) }
                        .thenBy { it.ruleId }
                        .thenBy { it.title },
                ),
            ownerCoverage = ownerCoverage,
            ownerCoverageComparison = ownerCoverageComparison,
            baselineComparison = baselineComparison,
        )
    }

    private fun severityRank(severity: Severity): Int {
        return when (severity) {
            Severity.ERROR -> 3
            Severity.WARNING -> 2
            Severity.INFO -> 1
        }
    }

    private fun diffRank(status: IssueDiffStatus?): Int {
        return when (status) {
            IssueDiffStatus.NEW -> 2
            IssueDiffStatus.UNCHANGED -> 1
            IssueDiffStatus.FIXED, null -> 0
        }
    }
}
