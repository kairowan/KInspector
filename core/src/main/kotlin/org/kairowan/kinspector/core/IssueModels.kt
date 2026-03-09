package org.kairowan.kinspector.core

import kotlinx.serialization.Serializable

/** kariowan: Normalized severity model shared by rules, reports, and CI gates. */
enum class Severity {
    INFO,
    WARNING,
    ERROR,
}

/** kariowan: Controls whether the visible report includes all issues or only diff-facing entries. */
enum class IssueOutputMode {
    ALL,
    NEW_FIXED,
}

/** kariowan: Diff state assigned to an issue after comparing the current run with a baseline report. */
@Serializable
enum class IssueDiffStatus {
    NEW,
    UNCHANGED,
    FIXED,
}

/** kariowan: Portable location payload that can be rendered consistently in terminal, HTML, JSON, and SARIF. */
@Serializable
data class IssueLocation(
    val modulePath: String? = null,
    val filePath: String? = null,
    val lineNumber: Int? = null,
)

/** kariowan: Stable message key plus string parameters for built-in issue text localization. */
@Serializable
data class LocalizedMessageRef(
    val key: String,
    val params: Map<String, String> = emptyMap(),
)

/** kariowan: Canonical issue shape emitted by rules and consumed by every renderer. */
@Serializable
data class InspectionIssue(
    val ruleId: String,
    val title: String,
    val description: String,
    val severity: Severity,
    val fingerprint: String? = null,
    val diffStatus: IssueDiffStatus? = null,
    val location: IssueLocation? = null,
    val suggestion: String? = null,
    val relatedModules: List<String> = emptyList(),
    val titleMessage: LocalizedMessageRef? = null,
    val descriptionMessage: LocalizedMessageRef? = null,
    val suggestionMessage: LocalizedMessageRef? = null,
)
