package org.kairowan.kinspector.core

import kotlinx.serialization.json.Json
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.io.path.exists
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.readText

/** kariowan: Result bundle returned after issue diffing and owner coverage diffing are both applied. */
data class BaselineDiffResult(
    val issues: List<InspectionIssue>,
    val comparison: BaselineComparison? = null,
    val ownerCoverageComparison: OwnerCoverageComparison? = null,
)

/** kariowan: Reads a previously persisted JSON report so it can be reused as a baseline. */
object InspectionReportLoader {
    private val json =
        Json {
            ignoreUnknownKeys = true
        }

    fun load(path: Path?): InspectionReport? {
        if (path == null || !path.exists()) return null
        return json.decodeFromString(InspectionReport.serializer(), path.readText())
    }
}

/** kariowan: Computes stable issue fingerprints for baseline matching and SARIF correlation. */
object IssueFingerprint {
    fun compute(issue: InspectionIssue): String {
        // kariowan: The fingerprint intentionally ignores free-form description text so copy edits
        // do not churn baselines for what is still the same underlying finding.
        val raw =
            listOf(
                issue.ruleId,
                issue.title,
                issue.location?.modulePath.orEmpty(),
                issue.location?.filePath.orEmpty(),
                issue.location?.lineNumber?.toString().orEmpty(),
                issue.relatedModules.sorted().joinToString(","),
            ).joinToString("|")

        return sha256(raw)
    }

    private fun sha256(raw: String): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray())
            .joinToString("") { byte -> "%02x".format(byte) }
    }
}

/** kariowan: Compares current issues to a previous report and annotates them with diff status. */
object BaselineDiffEngine {
    fun apply(
        currentIssues: List<InspectionIssue>,
        currentOwnerCoverage: OwnerCoverageReport? = null,
        baselineReport: InspectionReport? = null,
        baselinePath: Path? = null,
    ): BaselineDiffResult {
        val normalizedCurrent = currentIssues.map { issue -> withFingerprint(issue) }
        val baseline = baselineReport ?: return BaselineDiffResult(issues = normalizedCurrent)
        val normalizedBaseline = baseline.issues.map { issue -> withFingerprint(issue) }
        val issueComparison = compareIssues(normalizedCurrent, normalizedBaseline, baselinePath)

        return BaselineDiffResult(
            issues = issueComparison.currentIssues,
            comparison = issueComparison.comparison,
            ownerCoverageComparison =
                // kariowan: Issue drift and owner drift are compared separately so CI can gate
                // ownership regressions even when the visible issue list itself did not change.
                OwnerCoverageDiffEngine.compare(
                    currentCoverage = currentOwnerCoverage,
                    baselineCoverage = baseline.ownerCoverage,
                    baselinePath = baselinePath,
                ),
        )
    }

    private fun compareIssues(
        currentIssues: List<InspectionIssue>,
        baselineIssues: List<InspectionIssue>,
        baselinePath: Path?,
    ): IssueComparison {
        val baselineByFingerprint = baselineIssues.associateBy { it.fingerprint }
        val currentFingerprints = currentIssues.mapNotNull { it.fingerprint }.toSet()
        val annotatedCurrent = annotateCurrentIssues(currentIssues, baselineByFingerprint)
        val fixedIssues = fixedIssues(baselineIssues, currentFingerprints)

        return IssueComparison(
            currentIssues = annotatedCurrent,
            comparison =
                BaselineComparison(
                    baselinePath = normalizedBaselinePath(baselinePath),
                    summary = issueComparisonSummary(baselineIssues, currentIssues, annotatedCurrent, fixedIssues),
                    fixedIssues = fixedIssues,
                ),
        )
    }

    private fun annotateCurrentIssues(
        currentIssues: List<InspectionIssue>,
        baselineByFingerprint: Map<String?, InspectionIssue>,
    ): List<InspectionIssue> {
        return currentIssues.map { issue ->
            val status =
                if (issue.fingerprint in baselineByFingerprint) {
                    IssueDiffStatus.UNCHANGED
                } else {
                    IssueDiffStatus.NEW
                }
            issue.copy(diffStatus = status)
        }
    }

    private fun fixedIssues(
        baselineIssues: List<InspectionIssue>,
        currentFingerprints: Set<String>,
    ): List<InspectionIssue> {
        return baselineIssues
            .filter { it.fingerprint !in currentFingerprints }
            .map { it.copy(diffStatus = IssueDiffStatus.FIXED) }
    }

    private fun issueComparisonSummary(
        baselineIssues: List<InspectionIssue>,
        currentIssues: List<InspectionIssue>,
        annotatedCurrent: List<InspectionIssue>,
        fixedIssues: List<InspectionIssue>,
    ): BaselineComparisonSummary {
        return BaselineComparisonSummary(
            baselineIssueCount = baselineIssues.size,
            currentIssueCount = currentIssues.size,
            newIssueCount = annotatedCurrent.count { it.diffStatus == IssueDiffStatus.NEW },
            unchangedIssueCount = annotatedCurrent.count { it.diffStatus == IssueDiffStatus.UNCHANGED },
            fixedIssueCount = fixedIssues.size,
        )
    }

    private fun withFingerprint(issue: InspectionIssue): InspectionIssue {
        return if (issue.fingerprint != null) {
            issue
        } else {
            issue.copy(fingerprint = IssueFingerprint.compute(issue))
        }
    }
}

/** kariowan: Internal normalized ownership state used while diffing baseline and current coverage. */
private data class OwnerCoverageState(
    val owner: String? = null,
    val source: String? = null,
    val packageHint: String? = null,
) {
    val isOwned: Boolean
        get() = owner != null
}

/** kariowan: Produces owner drift entries and summary counts from baseline/current coverage reports. */
object OwnerCoverageDiffEngine {
    fun compare(
        currentCoverage: OwnerCoverageReport?,
        baselineCoverage: OwnerCoverageReport?,
        baselinePath: Path? = null,
    ): OwnerCoverageComparison? {
        if (currentCoverage == null || baselineCoverage == null) return null

        val baselineStates = statesFor(baselineCoverage)
        val currentStates = statesFor(currentCoverage)
        val driftEntries = compareModules(baselineStates, currentStates)

        return OwnerCoverageComparison(
            baselinePath = normalizedBaselinePath(baselinePath),
            summary = ownerCoverageSummary(baselineCoverage, currentCoverage, driftEntries),
            driftEntries = driftEntries,
        )
    }

    private fun compareModules(
        baselineStates: Map<String, OwnerCoverageState>,
        currentStates: Map<String, OwnerCoverageState>,
    ): List<OwnerDriftEntry> {
        return (baselineStates.keys + currentStates.keys)
            .sorted()
            .mapNotNull { modulePath ->
                compareModule(
                    modulePath = modulePath,
                    baseline = baselineStates[modulePath],
                    current = currentStates[modulePath],
                )
            }
    }

    private fun statesFor(report: OwnerCoverageReport): Map<String, OwnerCoverageState> {
        return buildMap {
            report.ownedModules.forEach { module ->
                put(
                    module.modulePath,
                    OwnerCoverageState(
                        owner = module.owner,
                        source = module.source,
                    ),
                )
            }
            report.unownedModules.forEach { module ->
                put(
                    module.modulePath,
                    OwnerCoverageState(
                        packageHint = module.packageHint,
                    ),
                )
            }
        }
    }

    private fun ownerCoverageSummary(
        baselineCoverage: OwnerCoverageReport,
        currentCoverage: OwnerCoverageReport,
        driftEntries: List<OwnerDriftEntry>,
    ): OwnerCoverageComparisonSummary {
        return OwnerCoverageComparisonSummary(
            baselineOwnedModuleCount = baselineCoverage.summary.ownedModuleCount,
            baselineUnownedModuleCount = baselineCoverage.summary.unownedModuleCount,
            currentOwnedModuleCount = currentCoverage.summary.ownedModuleCount,
            currentUnownedModuleCount = currentCoverage.summary.unownedModuleCount,
            newlyOwnedModuleCount = driftEntries.count { it.status == OwnerDriftStatus.NEWLY_OWNED },
            resolvedUnownedModuleCount = driftEntries.count { it.status == OwnerDriftStatus.RESOLVED_UNOWNED },
            ownerChangedModuleCount = driftEntries.count { it.status == OwnerDriftStatus.OWNER_CHANGED },
            becameUnownedModuleCount = driftEntries.count { it.status == OwnerDriftStatus.BECAME_UNOWNED },
            newlyUnownedModuleCount = driftEntries.count { it.status == OwnerDriftStatus.NEWLY_UNOWNED },
            stillUnownedModuleCount = driftEntries.count { it.status == OwnerDriftStatus.STILL_UNOWNED },
            removedModuleCount = driftEntries.count { it.status == OwnerDriftStatus.REMOVED },
        )
    }

    private fun compareModule(
        modulePath: String,
        baseline: OwnerCoverageState?,
        current: OwnerCoverageState?,
    ): OwnerDriftEntry? {
        if (baseline == null && current == null) return null

        val baselineOwned = baseline?.isOwned == true
        val currentOwned = current?.isOwned == true
        val previousOwner = baseline?.owner
        val currentOwner = current?.owner
        val status =
            when {
                // kariowan: NEWLY_UNOWNED means a brand-new module arrived without an owner.
                // BECAME_UNOWNED means an already tracked owned module regressed to unowned.
                baseline == null && currentOwned -> OwnerDriftStatus.NEWLY_OWNED
                baseline == null && current != null -> OwnerDriftStatus.NEWLY_UNOWNED
                current == null -> OwnerDriftStatus.REMOVED
                baselineOwned && currentOwned && previousOwner != currentOwner -> OwnerDriftStatus.OWNER_CHANGED
                baselineOwned && !currentOwned -> OwnerDriftStatus.BECAME_UNOWNED
                !baselineOwned && currentOwned -> OwnerDriftStatus.RESOLVED_UNOWNED
                !baselineOwned && !currentOwned -> OwnerDriftStatus.STILL_UNOWNED
                else -> null
            } ?: return null

        return OwnerDriftEntry(
            modulePath = modulePath,
            status = status,
            previousOwner = previousOwner,
            currentOwner = currentOwner,
            previousSource = baseline?.source,
            currentSource = current?.source,
            previousPackageHint = baseline?.packageHint,
            currentPackageHint = current?.packageHint,
        )
    }
}

/** kariowan: Internal container used while translating baseline issues into annotated current/fixed output. */
private data class IssueComparison(
    val currentIssues: List<InspectionIssue>,
    val comparison: BaselineComparison,
)

private fun normalizedBaselinePath(path: Path?): String? {
    return path?.toAbsolutePath()?.normalize()?.invariantSeparatorsPathString
}
