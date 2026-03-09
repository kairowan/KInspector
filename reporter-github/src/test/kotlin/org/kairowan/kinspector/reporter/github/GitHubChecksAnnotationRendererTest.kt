package org.kairowan.kinspector.reporter.github

import org.kairowan.kinspector.core.InspectionIssue
import org.kairowan.kinspector.core.InspectionReport
import org.kairowan.kinspector.core.InspectionSummary
import org.kairowan.kinspector.core.IssueDiffStatus
import org.kairowan.kinspector.core.IssueLocation
import org.kairowan.kinspector.core.ModuleSnapshot
import org.kairowan.kinspector.core.OwnerCoverageComparison
import org.kairowan.kinspector.core.OwnerCoverageComparisonSummary
import org.kairowan.kinspector.core.OwnerDriftEntry
import org.kairowan.kinspector.core.OwnerDriftStatus
import org.kairowan.kinspector.core.Severity
import kotlin.test.Test
import kotlin.test.assertTrue

class GitHubChecksAnnotationRendererTest {
    @Test
    fun `renders workflow commands for issues and owner drift`() {
        val report =
            InspectionReport(
                toolName = "KInspector",
                projectName = "fixture",
                projectRoot = "/workspace/project",
                generatedAt = "2026-03-06T00:00:00+08:00",
                summary =
                    InspectionSummary(
                        moduleCount = 2,
                        projectDependencyCount = 0,
                        externalDependencyCount = 0,
                        issueCount = 1,
                        errorCount = 1,
                        warningCount = 0,
                        infoCount = 0,
                    ),
                modules =
                    listOf(
                        ModuleSnapshot(
                            path = ":app",
                            name = "app",
                            directory = "/workspace/project/app",
                            buildFile = "/workspace/project/app/build.gradle.kts",
                            layer = "app",
                        ),
                    ),
                issues =
                    listOf(
                        InspectionIssue(
                            ruleId = "architecture.boundary",
                            title = "Boundary broken",
                            description = "feature reached shell",
                            severity = Severity.ERROR,
                            diffStatus = IssueDiffStatus.NEW,
                            location = IssueLocation(modulePath = ":app", lineNumber = 12),
                        ),
                    ),
                ownerCoverageComparison =
                    OwnerCoverageComparison(
                        summary =
                            OwnerCoverageComparisonSummary(
                                baselineOwnedModuleCount = 1,
                                baselineUnownedModuleCount = 0,
                                currentOwnedModuleCount = 1,
                                currentUnownedModuleCount = 1,
                                newlyOwnedModuleCount = 0,
                                resolvedUnownedModuleCount = 0,
                                ownerChangedModuleCount = 0,
                                becameUnownedModuleCount = 0,
                                newlyUnownedModuleCount = 1,
                                stillUnownedModuleCount = 0,
                                removedModuleCount = 0,
                            ),
                        driftEntries =
                            listOf(
                                OwnerDriftEntry(
                                    modulePath = ":app",
                                    status = OwnerDriftStatus.NEWLY_UNOWNED,
                                    currentPackageHint = "com.example.app",
                                ),
                            ),
                    ),
            )

        val rendered = GitHubChecksAnnotationRenderer().render(report)

        assertTrue(rendered.contains("::error file=app/build.gradle.kts,line=12,title=KInspector architecture.boundary::[NEW] Boundary broken: feature reached shell"))
        assertTrue(rendered.contains("::warning file=app/build.gradle.kts,title=KInspector owner coverage::New module :app has no resolved owner. Package hint: com.example.app."))
    }
}
