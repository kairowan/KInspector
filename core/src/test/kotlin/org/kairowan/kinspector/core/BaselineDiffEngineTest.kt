package org.kairowan.kinspector.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BaselineDiffEngineTest {
    @Test
    fun `marks new unchanged and fixed issues against baseline`() {
        val project =
            ProjectSnapshot(
                name = "fixture",
                rootDirectory = "/tmp/fixture",
                modules = emptyList(),
            )

        val unchanged =
            InspectionIssue(
                ruleId = "dependency.circular",
                title = "Cycle",
                description = "cycle",
                severity = Severity.ERROR,
                location = IssueLocation(modulePath = ":feature"),
            )

        val fixed =
            InspectionIssue(
                ruleId = "gradle.missing-build-file",
                title = "Missing build file",
                description = "missing",
                severity = Severity.WARNING,
                location = IssueLocation(modulePath = ":missing"),
            )

        val baseline =
            InspectionReportFactory.create(
                project = project,
                issues = listOf(unchanged, fixed),
            )

        val current =
            listOf(
                unchanged,
                InspectionIssue(
                    ruleId = "kotlin.coroutines.antipattern",
                    title = "GlobalScope usage",
                    description = "global scope",
                    severity = Severity.WARNING,
                    location = IssueLocation(modulePath = ":domain"),
                ),
            )

        val diff = BaselineDiffEngine.apply(currentIssues = current, baselineReport = baseline)
        val comparison = assertNotNull(diff.comparison)

        assertEquals(1, comparison.summary.newIssueCount)
        assertEquals(1, comparison.summary.unchangedIssueCount)
        assertEquals(1, comparison.summary.fixedIssueCount)
        assertEquals(setOf(IssueDiffStatus.NEW, IssueDiffStatus.UNCHANGED), diff.issues.mapNotNull { it.diffStatus }.toSet())
        assertEquals(IssueDiffStatus.FIXED, comparison.fixedIssues.single().diffStatus)
    }

    @Test
    fun `compares owner coverage drift against baseline`() {
        val project =
            ProjectSnapshot(
                name = "fixture",
                rootDirectory = "/tmp/fixture",
                modules = emptyList(),
            )

        val baseline =
            InspectionReportFactory.create(
                project = project,
                issues = emptyList(),
                ownerCoverage =
                    OwnerCoverageReport(
                        summary =
                            OwnerCoverageSummary(
                                totalModules = 3,
                                ownedModuleCount = 1,
                                unownedModuleCount = 2,
                                ownerCount = 1,
                            ),
                        ownedModules = listOf(OwnedModuleSnapshot(":app", "shell", "moduleOwners")),
                        unownedModules =
                            listOf(
                                UnownedModuleSnapshot(":feature", "com.example.feature"),
                                UnownedModuleSnapshot(":legacy", "com.example.legacy"),
                            ),
                    ),
            )

        val diff =
            BaselineDiffEngine.apply(
                currentIssues = emptyList(),
                currentOwnerCoverage =
                    OwnerCoverageReport(
                        summary =
                            OwnerCoverageSummary(
                                totalModules = 4,
                                ownedModuleCount = 2,
                                unownedModuleCount = 2,
                                ownerCount = 2,
                            ),
                        ownedModules =
                            listOf(
                                OwnedModuleSnapshot(":app", "platform", "moduleOwners"),
                                OwnedModuleSnapshot(":feature", "feature-team", "packageOwners:com.example.feature"),
                            ),
                        unownedModules =
                            listOf(
                                UnownedModuleSnapshot(":legacy", "com.example.legacy"),
                                UnownedModuleSnapshot(":new", "com.example.new"),
                            ),
                    ),
                baselineReport = baseline,
            )

        val comparison = assertNotNull(diff.ownerCoverageComparison)

        assertEquals(1, comparison.summary.ownerChangedModuleCount)
        assertEquals(1, comparison.summary.resolvedUnownedModuleCount)
        assertEquals(1, comparison.summary.stillUnownedModuleCount)
        assertEquals(1, comparison.summary.newlyUnownedModuleCount)
        assertTrue(comparison.driftEntries.any { it.modulePath == ":app" && it.status == OwnerDriftStatus.OWNER_CHANGED })
        assertTrue(comparison.driftEntries.any { it.modulePath == ":feature" && it.status == OwnerDriftStatus.RESOLVED_UNOWNED })
        assertTrue(comparison.driftEntries.any { it.modulePath == ":legacy" && it.status == OwnerDriftStatus.STILL_UNOWNED })
        assertTrue(comparison.driftEntries.any { it.modulePath == ":new" && it.status == OwnerDriftStatus.NEWLY_UNOWNED })
    }
}
