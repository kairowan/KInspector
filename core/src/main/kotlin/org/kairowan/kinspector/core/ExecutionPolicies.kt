package org.kairowan.kinspector.core

import java.nio.file.Path

/** kariowan: Nullable overrides model caller intent without forcing CLI and Gradle integrations into one option type. */
data class GateOverrides(
    val failOnError: Boolean? = null,
    val failOnNewError: Boolean? = null,
    val failOnUnownedModule: Boolean? = null,
    val failOnOwnerDrift: Boolean? = null,
    val failOnOwnerDriftStatuses: Set<OwnerDriftStatus>? = null,
)

/** kariowan: Runtime gate settings after config defaults and caller overrides are merged. */
data class EffectiveGateConfiguration(
    val failOnError: Boolean,
    val failOnNewError: Boolean,
    val failOnUnownedModule: Boolean,
    val ownerDriftStatuses: Set<OwnerDriftStatus>,
)

/** kariowan: Markdown PR comment overrides stay separate so output tuning can evolve without polluting config models. */
data class PrCommentOverrides(
    val mode: MarkdownSummaryMode? = null,
    val maxItems: Int? = null,
    val overflowStrategy: MarkdownOverflowStrategy? = null,
    val issueSortStrategy: CompactIssueSortStrategy? = null,
)

/** kariowan: Resolved PR comment settings are shared by CLI and Gradle task so comment rendering stays consistent. */
data class EffectivePrCommentConfiguration(
    val mode: MarkdownSummaryMode,
    val maxItems: Int,
    val overflowStrategy: MarkdownOverflowStrategy,
    val issueSortStrategy: CompactIssueSortStrategy,
)

/** kariowan: Shared configuration resolution avoids subtle precedence drift between CLI runs and Gradle task execution. */
object ExecutionPolicyResolver {
    fun resolveGates(
        config: KInspectorConfig,
        overrides: GateOverrides,
    ): EffectiveGateConfiguration {
        return EffectiveGateConfiguration(
            failOnError = overrides.failOnError ?: config.gates.failOnError,
            failOnNewError = overrides.failOnNewError ?: config.gates.failOnNewError,
            failOnUnownedModule = overrides.failOnUnownedModule ?: config.gates.failOnUnownedModule,
            ownerDriftStatuses = resolveOwnerDriftStatuses(config, overrides),
        )
    }

    fun resolvePrComment(
        config: KInspectorConfig,
        overrides: PrCommentOverrides,
    ): EffectivePrCommentConfiguration {
        return EffectivePrCommentConfiguration(
            mode = overrides.mode ?: config.reporting.prComment.mode,
            maxItems = (overrides.maxItems ?: config.reporting.prComment.maxItems).coerceAtLeast(1),
            overflowStrategy = overrides.overflowStrategy ?: config.reporting.prComment.overflowStrategy,
            issueSortStrategy = overrides.issueSortStrategy ?: config.reporting.prComment.issueSortStrategy,
        )
    }

    private fun resolveOwnerDriftStatuses(
        config: KInspectorConfig,
        overrides: GateOverrides,
    ): Set<OwnerDriftStatus> {
        return when {
            // kariowan: Explicit status lists are the narrowest override and therefore beat the coarse boolean gate.
            overrides.failOnOwnerDriftStatuses != null -> overrides.failOnOwnerDriftStatuses
            config.gates.failOnOwnerDriftStatuses.isNotEmpty() -> config.gates.failOnOwnerDriftStatuses.toSet()
            overrides.failOnOwnerDrift == true -> OwnerDriftGate.defaultFailureStatuses
            config.gates.failOnOwnerDrift -> OwnerDriftGate.defaultFailureStatuses
            else -> emptySet()
        }
    }
}

enum class GateFailureKind {
    ERROR_ISSUES,
    NEW_ERROR_ISSUES,
    OWNER_MODE_REQUIRED_FOR_UNOWNED_MODULES,
    UNOWNED_MODULES,
    BASELINE_REQUIRED_FOR_OWNER_DRIFT,
    OWNER_MODE_REQUIRED_FOR_OWNER_DRIFT,
    BASELINE_OWNER_COVERAGE_REQUIRED,
    OWNER_DRIFT,
}

/** kariowan: Gate evaluation returns typed failures so each host can decide whether to exit, throw, or summarize. */
data class GateFailure(
    val kind: GateFailureKind,
    val message: String,
)

/** kariowan: Gate evaluation is centralized so CI semantics remain identical across CLI and Gradle plugin entrypoints. */
object InspectionGateEvaluator {
    fun evaluate(
        report: InspectionReport,
        baselinePath: Path?,
        baselineReport: InspectionReport?,
        gates: EffectiveGateConfiguration,
    ): GateFailure? {
        if (gates.failOnError && report.summary.errorCount > 0) {
            return GateFailure(
                kind = GateFailureKind.ERROR_ISSUES,
                message = "KInspector found ${report.summary.errorCount} error issue(s).",
            )
        }

        if (gates.failOnNewError && hasNewErrorIssues(report)) {
            return GateFailure(
                kind = GateFailureKind.NEW_ERROR_ISSUES,
                message = "KInspector found new error issues compared to the baseline.",
            )
        }

        evaluateUnownedModuleGate(report, gates)?.let { return it }
        return evaluateOwnerDriftGate(report, baselinePath, baselineReport, gates)
    }

    private fun evaluateUnownedModuleGate(
        report: InspectionReport,
        gates: EffectiveGateConfiguration,
    ): GateFailure? {
        if (!gates.failOnUnownedModule) return null

        val ownerCoverage = report.ownerCoverage ?: return GateFailure(
            kind = GateFailureKind.OWNER_MODE_REQUIRED_FOR_UNOWNED_MODULES,
            message = "KInspector failOnUnownedModule requires ownership mode to be configured.",
        )

        if (ownerCoverage.summary.unownedModuleCount == 0) return null
        return GateFailure(
            kind = GateFailureKind.UNOWNED_MODULES,
            message = "KInspector found ${ownerCoverage.summary.unownedModuleCount} unowned module(s).",
        )
    }

    private fun evaluateOwnerDriftGate(
        report: InspectionReport,
        baselinePath: Path?,
        baselineReport: InspectionReport?,
        gates: EffectiveGateConfiguration,
    ): GateFailure? {
        if (gates.ownerDriftStatuses.isEmpty()) return null

        when {
            baselinePath == null -> {
                return GateFailure(
                    kind = GateFailureKind.BASELINE_REQUIRED_FOR_OWNER_DRIFT,
                    message = "KInspector failOnOwnerDrift requires a baseline to be configured.",
                )
            }

            report.ownerCoverage == null -> {
                return GateFailure(
                    kind = GateFailureKind.OWNER_MODE_REQUIRED_FOR_OWNER_DRIFT,
                    message = "KInspector failOnOwnerDrift requires ownership mode to be configured in the current run.",
                )
            }

            baselineReport?.ownerCoverage == null || report.ownerCoverageComparison == null -> {
                return GateFailure(
                    kind = GateFailureKind.BASELINE_OWNER_COVERAGE_REQUIRED,
                    message = "KInspector failOnOwnerDrift requires the baseline report to include owner coverage data.",
                )
            }
        }

        val actionableOwnerDrift = OwnerDriftGate.actionableEntries(report, gates.ownerDriftStatuses)
        if (actionableOwnerDrift.isEmpty()) return null

        return GateFailure(
            kind = GateFailureKind.OWNER_DRIFT,
            message = "KInspector found ${actionableOwnerDrift.size} owner drift change(s) matching ${gates.ownerDriftStatuses.joinToString()}: " +
                actionableOwnerDrift.joinToString { "${it.status}:${it.modulePath}" },
        )
    }

    private fun hasNewErrorIssues(report: InspectionReport): Boolean {
        return report.issues.any { issue ->
            issue.diffStatus == IssueDiffStatus.NEW && issue.severity == Severity.ERROR
        }
    }
}
