package org.kairowan.kinspector.core

import kotlin.test.Test
import kotlin.test.assertEquals

class OwnerDriftGateTest {
    @Test
    fun `returns only actionable owner drift statuses`() {
        val report =
            InspectionReport(
                toolName = "KInspector",
                projectName = "fixture",
                projectRoot = "/tmp/fixture",
                generatedAt = "2026-03-06T00:00:00+08:00",
                summary =
                    InspectionSummary(
                        moduleCount = 1,
                        projectDependencyCount = 0,
                        externalDependencyCount = 0,
                        issueCount = 0,
                        errorCount = 0,
                        warningCount = 0,
                        infoCount = 0,
                    ),
                modules = emptyList(),
                issues = emptyList(),
                ownerCoverageComparison =
                    OwnerCoverageComparison(
                        summary =
                            OwnerCoverageComparisonSummary(
                                baselineOwnedModuleCount = 2,
                                baselineUnownedModuleCount = 1,
                                currentOwnedModuleCount = 1,
                                currentUnownedModuleCount = 2,
                                newlyOwnedModuleCount = 1,
                                resolvedUnownedModuleCount = 0,
                                ownerChangedModuleCount = 1,
                                becameUnownedModuleCount = 1,
                                newlyUnownedModuleCount = 1,
                                stillUnownedModuleCount = 1,
                                removedModuleCount = 0,
                            ),
                        driftEntries =
                            listOf(
                                OwnerDriftEntry(":a", OwnerDriftStatus.NEWLY_OWNED),
                                OwnerDriftEntry(":b", OwnerDriftStatus.OWNER_CHANGED),
                                OwnerDriftEntry(":c", OwnerDriftStatus.BECAME_UNOWNED),
                                OwnerDriftEntry(":d", OwnerDriftStatus.NEWLY_UNOWNED),
                                OwnerDriftEntry(":e", OwnerDriftStatus.STILL_UNOWNED),
                            ),
                    ),
            )

        val actionable = OwnerDriftGate.actionableEntries(report)

        assertEquals(
            listOf(OwnerDriftStatus.OWNER_CHANGED, OwnerDriftStatus.BECAME_UNOWNED, OwnerDriftStatus.NEWLY_UNOWNED),
            actionable.map { it.status },
        )
    }
}
