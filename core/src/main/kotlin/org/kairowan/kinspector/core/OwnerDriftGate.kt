package org.kairowan.kinspector.core

/** kariowan: Shared owner-drift gating policy used by both CLI and Gradle plugin entrypoints. */
object OwnerDriftGate {
    val defaultFailureStatuses: Set<OwnerDriftStatus> =
        setOf(
            OwnerDriftStatus.OWNER_CHANGED,
            OwnerDriftStatus.BECAME_UNOWNED,
            OwnerDriftStatus.NEWLY_UNOWNED,
        )

    fun actionableEntries(
        report: InspectionReport,
        statuses: Set<OwnerDriftStatus> = defaultFailureStatuses,
    ): List<OwnerDriftEntry> {
        return report.ownerCoverageComparison
            ?.driftEntries
            ?.filter { it.status in statuses }
            .orEmpty()
    }
}
