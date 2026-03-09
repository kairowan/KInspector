package org.kairowan.kinspector.core

import kotlinx.serialization.Serializable

/** kariowan: One module that resolved to an owner and the source of that resolution. */
@Serializable
data class OwnedModuleSnapshot(
    val modulePath: String,
    val owner: String,
    val source: String,
)

/** kariowan: One module that still lacks an owner, optionally with a package hint for remediation. */
@Serializable
data class UnownedModuleSnapshot(
    val modulePath: String,
    val packageHint: String? = null,
)

/** kariowan: Owner coverage counts used by reports and gates. */
@Serializable
data class OwnerCoverageSummary(
    val totalModules: Int,
    val ownedModuleCount: Int,
    val unownedModuleCount: Int,
    val ownerCount: Int,
)

/** kariowan: Owner coverage report for the current project snapshot. */
@Serializable
data class OwnerCoverageReport(
    val summary: OwnerCoverageSummary,
    val ownedModules: List<OwnedModuleSnapshot> = emptyList(),
    val unownedModules: List<UnownedModuleSnapshot> = emptyList(),
)

/** kariowan: Ownership drift states produced when comparing current and baseline owner coverage. */
@Serializable
enum class OwnerDriftStatus {
    NEWLY_OWNED,
    RESOLVED_UNOWNED,
    OWNER_CHANGED,
    BECAME_UNOWNED,
    NEWLY_UNOWNED,
    STILL_UNOWNED,
    REMOVED,
}

/** kariowan: One module-level ownership transition between baseline and current state. */
@Serializable
data class OwnerDriftEntry(
    val modulePath: String,
    val status: OwnerDriftStatus,
    val previousOwner: String? = null,
    val currentOwner: String? = null,
    val previousSource: String? = null,
    val currentSource: String? = null,
    val previousPackageHint: String? = null,
    val currentPackageHint: String? = null,
)

/** kariowan: Summary metrics for ownership drift between baseline and current runs. */
@Serializable
data class OwnerCoverageComparisonSummary(
    val baselineOwnedModuleCount: Int,
    val baselineUnownedModuleCount: Int,
    val currentOwnedModuleCount: Int,
    val currentUnownedModuleCount: Int,
    val newlyOwnedModuleCount: Int,
    val resolvedUnownedModuleCount: Int,
    val ownerChangedModuleCount: Int,
    val becameUnownedModuleCount: Int,
    val newlyUnownedModuleCount: Int,
    val stillUnownedModuleCount: Int,
    val removedModuleCount: Int,
)

/** kariowan: Full ownership diff payload used by gates and human-facing reports. */
@Serializable
data class OwnerCoverageComparison(
    val baselinePath: String? = null,
    val summary: OwnerCoverageComparisonSummary,
    val driftEntries: List<OwnerDriftEntry> = emptyList(),
)
