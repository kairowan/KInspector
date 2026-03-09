package org.kairowan.kinspector.core

import kotlinx.serialization.Serializable

/** kariowan: Supported output formats produced by KInspector renderers. */
enum class ReportFormat {
    TERMINAL,
    JSON,
    HTML,
    MARKDOWN,
    SARIF,
}

/** kariowan: Human-readable report locale shared by terminal, Markdown, HTML, and SARIF renderers. */
@Serializable
enum class ReportLocale(
    val optionValue: String,
    val htmlLang: String,
) {
    EN("en", "en"),
    ZH_CN("zh-cn", "zh-CN");

    companion object {
        fun parse(value: String): ReportLocale {
            return when (normalize(value)) {
                "EN" -> EN
                "ZH_CN", "ZH" -> ZH_CN
                else -> throw IllegalArgumentException("Unsupported report locale: $value")
            }
        }

        fun normalizedConfigValue(value: String): String {
            return normalize(value)
        }

        private fun normalize(value: String): String {
            return value.trim().replace('-', '_').uppercase()
        }
    }
}

/** kariowan: High-level verbosity modes for PR-oriented Markdown summaries. */
@Serializable
enum class MarkdownSummaryMode {
    FULL,
    COMPACT,
}

/** kariowan: Overflow strategies used when compact Markdown sections exceed their item budget. */
@Serializable
enum class MarkdownOverflowStrategy {
    COLLAPSE,
    TRUNCATE,
}

/** kariowan: Ordering strategies for visible issues inside compact Markdown output. */
@Serializable
enum class CompactIssueSortStrategy {
    DEFAULT,
    SEVERITY,
}

/** kariowan: Aggregated issue counts and dependency counts for one inspection run. */
@Serializable
data class InspectionSummary(
    val moduleCount: Int,
    val projectDependencyCount: Int,
    val externalDependencyCount: Int,
    val issueCount: Int,
    val errorCount: Int,
    val warningCount: Int,
    val infoCount: Int,
)

/** kariowan: Summary counts derived from comparing the current issue set with a baseline. */
@Serializable
data class BaselineComparisonSummary(
    val baselineIssueCount: Int,
    val currentIssueCount: Int,
    val newIssueCount: Int,
    val unchangedIssueCount: Int,
    val fixedIssueCount: Int,
)

/** kariowan: Baseline comparison payload including fixed issues that disappeared in the current run. */
@Serializable
data class BaselineComparison(
    val baselinePath: String? = null,
    val summary: BaselineComparisonSummary,
    val fixedIssues: List<InspectionIssue> = emptyList(),
)

/** kariowan: Stable report object shared by every renderer and persistence format. */
@Serializable
data class InspectionReport(
    val toolName: String,
    val projectName: String,
    val projectRoot: String,
    val generatedAt: String,
    val summary: InspectionSummary,
    val rules: List<RuleDescriptor> = emptyList(),
    val modules: List<ModuleSnapshot>,
    val versionCatalogs: List<VersionCatalogSnapshot> = emptyList(),
    val includedBuilds: List<IncludedBuildSnapshot> = emptyList(),
    val issues: List<InspectionIssue>,
    val ownerCoverage: OwnerCoverageReport? = null,
    val ownerCoverageComparison: OwnerCoverageComparison? = null,
    val baselineComparison: BaselineComparison? = null,
)
