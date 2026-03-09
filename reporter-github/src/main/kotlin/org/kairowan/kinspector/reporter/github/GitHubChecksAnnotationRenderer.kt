package org.kairowan.kinspector.reporter.github

import org.kairowan.kinspector.core.IssueDiffStatus
import org.kairowan.kinspector.core.IssueLocalization
import org.kairowan.kinspector.core.InspectionIssue
import org.kairowan.kinspector.core.InspectionReport
import org.kairowan.kinspector.core.ModuleSnapshot
import org.kairowan.kinspector.core.OwnerDriftEntry
import org.kairowan.kinspector.core.OwnerDriftStatus
import org.kairowan.kinspector.core.ReportLocale
import org.kairowan.kinspector.core.Severity
import java.nio.file.Path
import kotlin.io.path.invariantSeparatorsPathString

/** kariowan: GitHub workflow command levels supported by annotation output. */
enum class GitHubAnnotationLevel {
    NOTICE,
    WARNING,
    ERROR,
}

/** kariowan: Intermediate annotation payload before it is formatted as a GitHub workflow command. */
data class GitHubAnnotation(
    val level: GitHubAnnotationLevel,
    val title: String,
    val message: String,
    val file: String? = null,
    val line: Int? = null,
)

/** kariowan: Converts visible issues and owner drift into GitHub workflow annotations. */
class GitHubChecksAnnotationRenderer(
    private val locale: ReportLocale = ReportLocale.EN,
) {
    fun render(report: InspectionReport): String {
        return collect(report).joinToString(separator = "\n", transform = ::formatAnnotation)
    }

    fun collect(report: InspectionReport): List<GitHubAnnotation> {
        val modulesByPath = report.modules.associateBy { it.path }
        return issueAnnotations(report, modulesByPath) +
            ownerDriftAnnotations(report, modulesByPath) +
            fallbackUnownedAnnotations(report, modulesByPath)
    }

    private fun issueAnnotations(
        report: InspectionReport,
        modulesByPath: Map<String, ModuleSnapshot>,
    ): List<GitHubAnnotation> {
        return report.issues.mapNotNull { issue -> issueAnnotation(issue, report, modulesByPath) }
    }

    private fun ownerDriftAnnotations(
        report: InspectionReport,
        modulesByPath: Map<String, ModuleSnapshot>,
    ): List<GitHubAnnotation> {
        return report.ownerCoverageComparison
            ?.driftEntries
            ?.mapNotNull { drift -> ownerDriftAnnotation(drift, report, modulesByPath) }
            .orEmpty()
    }

    private fun fallbackUnownedAnnotations(
        report: InspectionReport,
        modulesByPath: Map<String, ModuleSnapshot>,
    ): List<GitHubAnnotation> {
        if (report.ownerCoverageComparison != null) return emptyList()

        return report.ownerCoverage
            ?.unownedModules
            ?.map { module ->
                GitHubAnnotation(
                    level = GitHubAnnotationLevel.WARNING,
                    title = "KInspector owner coverage",
                    message = unownedModuleMessage(module.modulePath, module.packageHint),
                    file = moduleLocation(module.modulePath, report, modulesByPath),
                )
            }
            .orEmpty()
    }

    private fun issueAnnotation(
        issue: InspectionIssue,
        report: InspectionReport,
        modulesByPath: Map<String, ModuleSnapshot>,
    ): GitHubAnnotation? {
        val file = resolveLocationPath(issue, report, modulesByPath)
        if (file == null && issue.location?.modulePath == null) return null

        return GitHubAnnotation(
            level = annotationLevel(issue.severity),
            title = "KInspector ${issue.ruleId}",
            message = issueMessage(issue),
            file = file,
            line = issue.location?.lineNumber,
        )
    }

    private fun ownerDriftAnnotation(
        drift: OwnerDriftEntry,
        report: InspectionReport,
        modulesByPath: Map<String, ModuleSnapshot>,
    ): GitHubAnnotation? {
        val level = ownerDriftLevel(drift.status) ?: return null

        return GitHubAnnotation(
            level = level,
            title = "KInspector owner coverage",
            message = ownerDriftMessage(drift),
            file = moduleLocation(drift.modulePath, report, modulesByPath),
        )
    }

    private fun annotationLevel(severity: Severity): GitHubAnnotationLevel {
        return when (severity) {
            Severity.ERROR -> GitHubAnnotationLevel.ERROR
            Severity.WARNING -> GitHubAnnotationLevel.WARNING
            Severity.INFO -> GitHubAnnotationLevel.NOTICE
        }
    }

    private fun issueMessage(issue: InspectionIssue): String {
        val text = IssueLocalization.resolveIssue(issue, locale)
        return buildString {
            if (issue.diffStatus == IssueDiffStatus.NEW) {
                append(if (locale == ReportLocale.ZH_CN) "[新增] " else "[NEW] ")
            }
            append(text.title)
            if (text.description.isNotBlank()) {
                append(if (locale == ReportLocale.ZH_CN) "：" else ": ")
                append(text.description)
            }
            text.suggestion?.takeIf { it.isNotBlank() }?.let {
                append(if (locale == ReportLocale.ZH_CN) " 建议：" else " Suggestion: ")
                append(it)
            }
        }
    }

    private fun ownerDriftLevel(status: OwnerDriftStatus): GitHubAnnotationLevel? {
        return when (status) {
            OwnerDriftStatus.BECAME_UNOWNED,
            OwnerDriftStatus.NEWLY_UNOWNED,
            -> GitHubAnnotationLevel.WARNING

            OwnerDriftStatus.OWNER_CHANGED,
            OwnerDriftStatus.STILL_UNOWNED,
            -> GitHubAnnotationLevel.NOTICE

            OwnerDriftStatus.NEWLY_OWNED,
            OwnerDriftStatus.RESOLVED_UNOWNED,
            OwnerDriftStatus.REMOVED,
            -> null
        }
    }

    private fun ownerDriftMessage(drift: OwnerDriftEntry): String {
        return when (drift.status) {
            OwnerDriftStatus.OWNER_CHANGED ->
                if (locale == ReportLocale.ZH_CN) {
                    "模块 ${drift.modulePath} 的 owner 从 ${drift.previousOwner ?: "-"} 变更为 ${drift.currentOwner ?: "-"}。"
                } else {
                    "Module ${drift.modulePath} changed owner from ${drift.previousOwner ?: "-"} to ${drift.currentOwner ?: "-"}."
                }

            OwnerDriftStatus.BECAME_UNOWNED ->
                buildString {
                    append(
                        if (locale == ReportLocale.ZH_CN) {
                            "模块 ${drift.modulePath} 失去了 owner ${drift.previousOwner ?: "-"}，当前变为未归属。"
                        } else {
                            "Module ${drift.modulePath} lost owner ${drift.previousOwner ?: "-"} and is now unowned."
                        },
                    )
                    drift.currentPackageHint?.let {
                        append(if (locale == ReportLocale.ZH_CN) " 包提示: " else " Package hint: ")
                        append(it)
                        append(if (locale == ReportLocale.ZH_CN) "。" else ".")
                    }
                }

            OwnerDriftStatus.NEWLY_UNOWNED ->
                buildString {
                    append(
                        if (locale == ReportLocale.ZH_CN) {
                            "新模块 ${drift.modulePath} 没有解析到 owner。"
                        } else {
                            "New module ${drift.modulePath} has no resolved owner."
                        },
                    )
                    drift.currentPackageHint?.let {
                        append(if (locale == ReportLocale.ZH_CN) " 包提示: " else " Package hint: ")
                        append(it)
                        append(if (locale == ReportLocale.ZH_CN) "。" else ".")
                    }
                }

            OwnerDriftStatus.STILL_UNOWNED ->
                buildString {
                    append(
                        if (locale == ReportLocale.ZH_CN) {
                            "模块 ${drift.modulePath} 仍然未归属。"
                        } else {
                            "Module ${drift.modulePath} is still unowned."
                        },
                    )
                    drift.currentPackageHint?.let {
                        append(if (locale == ReportLocale.ZH_CN) " 包提示: " else " Package hint: ")
                        append(it)
                        append(if (locale == ReportLocale.ZH_CN) "。" else ".")
                    }
                }

            OwnerDriftStatus.NEWLY_OWNED,
            OwnerDriftStatus.RESOLVED_UNOWNED,
            OwnerDriftStatus.REMOVED,
            -> error("Non-actionable drift status should not be emitted as a GitHub annotation.")
        }
    }

    private fun unownedModuleMessage(
        modulePath: String,
        packageHint: String?,
    ): String {
        return buildString {
            append(
                if (locale == ReportLocale.ZH_CN) {
                    "模块 $modulePath 没有解析到 owner"
                } else {
                    "Module $modulePath has no resolved owner"
                },
            )
            packageHint?.let {
                append(if (locale == ReportLocale.ZH_CN) "（包提示: " else " (package hint: ")
                append(it)
                append(if (locale == ReportLocale.ZH_CN) "）" else ")")
            }
        }
    }

    private fun moduleLocation(
        modulePath: String,
        report: InspectionReport,
        modulesByPath: Map<String, ModuleSnapshot>,
    ): String? {
        val module = modulesByPath[modulePath]
        module?.buildFile?.let { relativize(report.projectRoot, it)?.let { relative -> return relative } }
        module?.kotlinSourceFiles?.firstOrNull()?.path?.let { relativize(report.projectRoot, it)?.let { relative -> return relative } }
        return rootBuildLocation(report, modulesByPath)
    }

    private fun rootBuildLocation(
        report: InspectionReport,
        modulesByPath: Map<String, ModuleSnapshot>,
    ): String? {
        return modulesByPath[":"]?.buildFile?.let { relativize(report.projectRoot, it) }
    }

    private fun resolveLocationPath(
        issue: InspectionIssue,
        report: InspectionReport,
        modulesByPath: Map<String, ModuleSnapshot>,
    ): String? {
        issue.location?.filePath?.let { relativeOrUri ->
            relativize(report.projectRoot, relativeOrUri)?.let { return it }
        }

        issue.location?.modulePath?.let { modulePath ->
            moduleLocation(modulePath, report, modulesByPath)?.let { return it }
        }

        return null
    }

    private fun formatAnnotation(annotation: GitHubAnnotation): String {
        return buildString {
            append("::")
            append(annotation.level.name.lowercase())
            val properties = annotationProperties(annotation)
            if (properties.isNotEmpty()) {
                append(" ")
                append(properties.joinToString(","))
            }
            append("::")
            append(escapeMessage(annotation.message))
        }
    }

    private fun annotationProperties(annotation: GitHubAnnotation): List<String> {
        return buildList {
            annotation.file?.let { add("file=${escapeProperty(it)}") }
            annotation.line?.let { add("line=$it") }
            add("title=${escapeProperty(annotation.title)}")
        }
    }

    private fun relativize(
        projectRoot: String,
        filePath: String,
    ): String? {
        val root = Path.of(projectRoot).toAbsolutePath().normalize()
        val file = Path.of(filePath).toAbsolutePath().normalize()
        return if (file.startsWith(root)) {
            root.relativize(file).invariantSeparatorsPathString
        } else {
            null
        }
    }

    private fun escapeProperty(value: String): String {
        return value
            .replace("%", "%25")
            .replace("\r", "%0D")
            .replace("\n", "%0A")
            .replace(":", "%3A")
            .replace(",", "%2C")
    }

    private fun escapeMessage(value: String): String {
        return value
            .replace("%", "%25")
            .replace("\r", "%0D")
            .replace("\n", "%0A")
    }
}
