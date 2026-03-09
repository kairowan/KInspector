package org.kairowan.kinspector.reporter.sarif

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.kairowan.kinspector.core.IssueDiffStatus
import org.kairowan.kinspector.core.InspectionIssue
import org.kairowan.kinspector.core.InspectionReport
import org.kairowan.kinspector.core.IssueLocalization
import org.kairowan.kinspector.core.ModuleSnapshot
import org.kairowan.kinspector.core.ReportFormat
import org.kairowan.kinspector.core.ReportLocale
import org.kairowan.kinspector.core.ReportRenderer
import org.kairowan.kinspector.core.RuleDescriptor
import org.kairowan.kinspector.core.Severity
import java.nio.file.Path
import kotlin.io.path.invariantSeparatorsPathString

/** kariowan: SARIF renderer for GitHub code scanning and other SARIF-aware CI consumers. */
class SarifReportRenderer(
    private val category: String? = null,
    private val locale: ReportLocale = ReportLocale.EN,
) : ReportRenderer {
    override val format: ReportFormat = ReportFormat.SARIF

    private val json =
        Json {
            prettyPrint = true
            encodeDefaults = true
            explicitNulls = false
        }

    override fun render(report: InspectionReport): String {
        val modulesByPath = report.modules.associateBy { it.path }
        val sarif =
            SarifLog(
                runs =
                    listOf(
                        SarifRun(
                            tool =
                                SarifTool(
                                    driver =
                                        SarifDriver(
                                            name = report.toolName,
                                            informationUri = "https://github.com/",
                                            rules = ruleDescriptors(report),
                                        ),
                                ),
                            automationDetails = SarifAutomationDetails(id = automationId()),
                            invocations =
                                listOf(
                                    SarifInvocation(
                                        executionSuccessful = true,
                                        workingDirectory = SarifArtifactLocation(uri = rootUri(report)),
                                    ),
                                ),
                            results =
                                report.issues.mapNotNull { issue ->
                                    resultFor(issue, report, modulesByPath)
                                },
                        ),
                    ),
            )

        return json.encodeToString(sarif)
    }

    private fun resultFor(
        issue: InspectionIssue,
        report: InspectionReport,
        modulesByPath: Map<String, ModuleSnapshot>,
    ): SarifResult? {
        val relativePath = resolveLocationPath(issue, report, modulesByPath) ?: return null
        val region =
            issue.location?.lineNumber?.let { lineNumber ->
                SarifRegion(startLine = lineNumber)
            }

        return SarifResult(
            ruleId = issue.ruleId,
            level = severityLevel(issue.severity),
            baselineState = baselineState(issue.diffStatus),
            message =
                SarifMessage(
                    text =
                        buildString {
                            val text = IssueLocalization.resolveIssue(issue, locale)
                            append(text.title)
                            if (text.description.isNotBlank()) {
                                append(": ")
                                append(text.description)
                            }
                        },
                ),
            locations =
                listOf(
                    SarifLocation(
                        physicalLocation =
                            SarifPhysicalLocation(
                                artifactLocation = SarifArtifactLocation(uri = relativePath),
                                region = region,
                            ),
                        logicalLocations =
                            issue.location?.modulePath?.let { modulePath ->
                                listOf(SarifLogicalLocation(name = modulePath, kind = "module"))
                            }.orEmpty(),
                    ),
                ),
            partialFingerprints =
                mapOf(
                    // kariowan: GitHub code scanning relies on stable partial fingerprints to correlate
                    // alerts across uploads, so we always emit one even when the rule did not provide extras.
                    "primaryLocationLineHash" to (issue.fingerprint ?: issue.ruleId),
                    "kinspectorFingerprint" to (issue.fingerprint ?: issue.ruleId),
                ),
            properties =
                issue.diffStatus?.let { diffStatus ->
                    mapOf("kinspectorDiffStatus" to diffStatus.name)
                },
        )
    }

    private fun resolveLocationPath(
        issue: InspectionIssue,
        report: InspectionReport,
        modulesByPath: Map<String, ModuleSnapshot>,
    ): String? {
        issue.location?.filePath?.let { filePath ->
            relativize(report.projectRoot, filePath)?.let { return it }
        }

        val module = issue.location?.modulePath?.let { modulesByPath[it] }
        module?.buildFile?.let { buildFile ->
            relativize(report.projectRoot, buildFile)?.let { return it }
        }
        module?.kotlinSourceFiles?.firstOrNull()?.path?.let { sourceFile ->
            relativize(report.projectRoot, sourceFile)?.let { return it }
        }

        return report.modules
            .firstOrNull { it.path == ":" }
            ?.buildFile
            ?.let { rootBuildFile -> relativize(report.projectRoot, rootBuildFile) }
    }

    private fun ruleDescriptors(report: InspectionReport): List<SarifReportingDescriptor> {
        val issuesByRuleId = report.issues.groupBy { it.ruleId }
        val reportRules = report.rules.associateBy { it.id }

        return issuesByRuleId.keys
            .sorted()
            .map { ruleId ->
                descriptorFor(ruleId, reportRules[ruleId], issuesByRuleId.getValue(ruleId))
            }
    }

    private fun descriptorFor(
        ruleId: String,
        descriptor: RuleDescriptor?,
        issues: List<InspectionIssue>,
    ): SarifReportingDescriptor {
        val sample = issues.first()
        val localizedRule = descriptor?.let { IssueLocalization.resolveRule(it, locale) }
        val localizedIssue = IssueLocalization.resolveIssue(sample, locale)

        return SarifReportingDescriptor(
            id = ruleId,
            name = ruleId,
            shortDescription = SarifMessage(localizedRule?.title ?: localizedIssue.title),
            fullDescription = SarifMessage(localizedRule?.description ?: localizedIssue.description),
            defaultConfiguration = SarifReportingConfiguration(level = severityLevel(sample.severity)),
            help =
                localizedIssue.suggestion
                    ?.takeIf { it.isNotBlank() }
                    ?.let { SarifMessage(it) },
        )
    }

    private fun severityLevel(severity: Severity): String {
        return when (severity) {
            Severity.ERROR -> "error"
            Severity.WARNING -> "warning"
            Severity.INFO -> "note"
        }
    }

    private fun baselineState(diffStatus: IssueDiffStatus?): String? {
        return when (diffStatus) {
            IssueDiffStatus.NEW -> "new"
            IssueDiffStatus.UNCHANGED -> "unchanged"
            IssueDiffStatus.FIXED, null -> null
        }
    }

    private fun relativize(
        projectRoot: String,
        filePath: String,
    ): String? {
        val root = Path.of(projectRoot).toAbsolutePath().normalize()
        val file = Path.of(filePath).toAbsolutePath().normalize()
        // kariowan: SARIF prefers repo-relative artifact paths for better alert matching, but we fall back
        // to a file URI when an issue points outside the scanned project root.
        return if (file.startsWith(root)) {
            root.relativize(file).invariantSeparatorsPathString
        } else {
            file.toUri().toString()
        }
    }

    private fun rootUri(report: InspectionReport): String {
        return Path.of(report.projectRoot).toAbsolutePath().normalize().toUri().toString()
    }

    private fun automationId(): String {
        return category
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { "kinspector/$it" }
            ?: "kinspector/default"
    }
}

/** kariowan: Root SARIF log object serialized for upload. */
@Serializable
private data class SarifLog(
    val version: String = "2.1.0",
    @SerialName("\$schema")
    val schema: String = "https://json.schemastore.org/sarif-2.1.0.json",
    val runs: List<SarifRun>,
)

/** kariowan: One SARIF run representing a single KInspector execution. */
@Serializable
private data class SarifRun(
    val tool: SarifTool,
    val automationDetails: SarifAutomationDetails? = null,
    val invocations: List<SarifInvocation> = emptyList(),
    val results: List<SarifResult> = emptyList(),
)

/** kariowan: SARIF tool wrapper for the KInspector driver metadata. */
@Serializable
private data class SarifTool(
    val driver: SarifDriver,
)

/** kariowan: SARIF driver descriptor describing KInspector and its emitted rules. */
@Serializable
private data class SarifDriver(
    val name: String,
    val informationUri: String? = null,
    val rules: List<SarifReportingDescriptor> = emptyList(),
)

/** kariowan: SARIF rule descriptor generated from grouped KInspector issues. */
@Serializable
private data class SarifReportingDescriptor(
    val id: String,
    val name: String? = null,
    val shortDescription: SarifMessage? = null,
    val fullDescription: SarifMessage? = null,
    val defaultConfiguration: SarifReportingConfiguration? = null,
    val help: SarifMessage? = null,
)

/** kariowan: Default SARIF severity configuration for one reporting descriptor. */
@Serializable
private data class SarifReportingConfiguration(
    val level: String,
)

/** kariowan: SARIF automation details used to separate multiple upload categories. */
@Serializable
private data class SarifAutomationDetails(
    val id: String,
)

/** kariowan: SARIF invocation metadata for one successful KInspector run. */
@Serializable
private data class SarifInvocation(
    val executionSuccessful: Boolean,
    val workingDirectory: SarifArtifactLocation? = null,
)

/** kariowan: SARIF result entry corresponding to one visible KInspector issue. */
@Serializable
private data class SarifResult(
    val ruleId: String,
    val level: String,
    val message: SarifMessage,
    val locations: List<SarifLocation> = emptyList(),
    val partialFingerprints: Map<String, String> = emptyMap(),
    val baselineState: String? = null,
    val properties: Map<String, String>? = null,
)

/** kariowan: SARIF text wrapper used across descriptors and results. */
@Serializable
private data class SarifMessage(
    val text: String,
)

/** kariowan: SARIF location object tying a result to one physical file location. */
@Serializable
private data class SarifLocation(
    val physicalLocation: SarifPhysicalLocation,
    val logicalLocations: List<SarifLogicalLocation> = emptyList(),
)

/** kariowan: SARIF physical location including artifact path and optional region. */
@Serializable
private data class SarifPhysicalLocation(
    val artifactLocation: SarifArtifactLocation,
    val region: SarifRegion? = null,
)

/** kariowan: SARIF artifact path wrapper. */
@Serializable
private data class SarifArtifactLocation(
    val uri: String,
)

/** kariowan: SARIF line region for issue anchoring. */
@Serializable
private data class SarifRegion(
    val startLine: Int,
)

/** kariowan: SARIF logical location used to preserve module identity alongside file paths. */
@Serializable
private data class SarifLogicalLocation(
    val name: String,
    val kind: String? = null,
)
