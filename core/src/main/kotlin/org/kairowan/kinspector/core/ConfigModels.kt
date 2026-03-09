package org.kairowan.kinspector.core

import kotlinx.serialization.Serializable

/** kariowan: Rule-level configuration overrides loaded from kinspector.yaml or kinspector.json. */
@Serializable
data class RuleConfiguration(
    val enabled: Boolean? = null,
    val severity: Severity? = null,
    val params: Map<String, String> = emptyMap(),
)

/** kariowan: Reusable source or target selector for explicit architecture dependency policies. */
@Serializable
data class ArchitectureSelector(
    val modules: List<String> = emptyList(),
    val layers: List<String> = emptyList(),
    val owners: List<String> = emptyList(),
)

/** kariowan: Small DSL for explicitly constraining dependency targets from a matched source set. */
@Serializable
data class ArchitectureDependencyRule(
    val name: String? = null,
    val from: ArchitectureSelector,
    val allow: ArchitectureSelector? = null,
    val deny: ArchitectureSelector? = null,
)

/** kariowan: Architecture policy model combining layer rules, ownership, and explicit allowlists. */
@Serializable
data class ArchitectureConfiguration(
    val allowedDependencies: Map<String, List<String>> = emptyMap(),
    val moduleLayerOverrides: Map<String, String> = emptyMap(),
    val moduleOwners: Map<String, String> = emptyMap(),
    val packageOwners: Map<String, String> = emptyMap(),
    val ownerAllowlist: Map<String, List<String>> = emptyMap(),
    val moduleAllowlist: Map<String, List<String>> = emptyMap(),
    val dependencyRules: List<ArchitectureDependencyRule> = emptyList(),
)

/** kariowan: CI gate configuration that decides which findings should fail a run. */
@Serializable
data class GateConfiguration(
    val failOnError: Boolean = false,
    val failOnNewError: Boolean = false,
    val failOnUnownedModule: Boolean = false,
    val failOnOwnerDrift: Boolean = false,
    val failOnOwnerDriftStatuses: List<OwnerDriftStatus> = emptyList(),
)

/** kariowan: Rendering options specific to PR comment style Markdown output. */
@Serializable
data class PrCommentConfiguration(
    val mode: MarkdownSummaryMode = MarkdownSummaryMode.FULL,
    val maxItems: Int = 20,
    val overflowStrategy: MarkdownOverflowStrategy = MarkdownOverflowStrategy.COLLAPSE,
    val issueSortStrategy: CompactIssueSortStrategy = CompactIssueSortStrategy.DEFAULT,
)

/** kariowan: Reporting-specific configuration root for output customization. */
@Serializable
data class ReportingConfiguration(
    val locale: ReportLocale = ReportLocale.EN,
    val prComment: PrCommentConfiguration = PrCommentConfiguration(),
)

/** kariowan: Root typed configuration object consumed across scanner, rules, and outputs. */
@Serializable
data class KInspectorConfig(
    val rules: Map<String, RuleConfiguration> = emptyMap(),
    val architecture: ArchitectureConfiguration = ArchitectureConfiguration(),
    val gates: GateConfiguration = GateConfiguration(),
    val reporting: ReportingConfiguration = ReportingConfiguration(),
)
