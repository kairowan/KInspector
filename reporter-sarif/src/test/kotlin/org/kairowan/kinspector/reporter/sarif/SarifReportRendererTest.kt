package org.kairowan.kinspector.reporter.sarif

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.kairowan.kinspector.core.BaselineComparison
import org.kairowan.kinspector.core.BaselineComparisonSummary
import org.kairowan.kinspector.core.InspectionIssue
import org.kairowan.kinspector.core.InspectionReport
import org.kairowan.kinspector.core.InspectionSummary
import org.kairowan.kinspector.core.IssueDiffStatus
import org.kairowan.kinspector.core.IssueLocation
import org.kairowan.kinspector.core.ModuleSnapshot
import org.kairowan.kinspector.core.ReportLocale
import org.kairowan.kinspector.core.RuleDescriptor
import org.kairowan.kinspector.core.Severity
import org.kairowan.kinspector.core.localizedMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SarifReportRendererTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `renders current findings with relative paths and baseline state`() {
        val report =
            InspectionReport(
                toolName = "KInspector",
                projectName = "fixture",
                projectRoot = "/workspace/project",
                generatedAt = "2026-03-06T00:00:00+08:00",
                summary =
                    InspectionSummary(
                        moduleCount = 1,
                        projectDependencyCount = 0,
                        externalDependencyCount = 0,
                        issueCount = 1,
                        errorCount = 1,
                        warningCount = 0,
                        infoCount = 0,
                    ),
                rules =
                    listOf(
                        RuleDescriptor(
                            id = "architecture.boundary",
                            title = "Architecture boundary violation",
                            description = "Detect dependencies that cross disallowed module layers or configured boundaries.",
                            defaultSeverity = Severity.ERROR,
                            titleMessageKey = "rule.architecture.boundary.title",
                            descriptionMessageKey = "rule.architecture.boundary.description",
                        ),
                    ),
                modules =
                    listOf(
                        ModuleSnapshot(
                            path = ":feature:feed",
                            name = "feed",
                            directory = "/workspace/project/feature/feed",
                            buildFile = "/workspace/project/feature/feed/build.gradle.kts",
                            layer = "feature",
                        ),
                    ),
                issues =
                    listOf(
                        InspectionIssue(
                            ruleId = "architecture.boundary",
                            title = "Disallowed owner dependency",
                            description = "owner violation",
                            severity = Severity.ERROR,
                            fingerprint = "abc123",
                            diffStatus = IssueDiffStatus.NEW,
                            location =
                                IssueLocation(
                                    modulePath = ":feature:feed",
                                    filePath = "/workspace/project/feature/feed/build.gradle.kts",
                                    lineNumber = 12,
                                ),
                        ),
                    ),
            )

        val rendered = json.parseToJsonElement(SarifReportRenderer().render(report)).jsonObject
        val run = rendered.getValue("runs").jsonArray.single().jsonObject
        val result = run.getValue("results").jsonArray.single().jsonObject
        val location =
            result.getValue("locations").jsonArray.single().jsonObject
                .getValue("physicalLocation").jsonObject
                .getValue("artifactLocation").jsonObject

        assertEquals("2.1.0", rendered.getValue("version").jsonPrimitive.content)
        assertEquals("new", result.getValue("baselineState").jsonPrimitive.content)
        assertEquals("feature/feed/build.gradle.kts", location.getValue("uri").jsonPrimitive.content)
        assertEquals("abc123", result.getValue("partialFingerprints").jsonObject.getValue("primaryLocationLineHash").jsonPrimitive.content)
        assertEquals("kinspector/default", run.getValue("automationDetails").jsonObject.getValue("id").jsonPrimitive.content)
    }

    @Test
    fun `does not emit fixed-only issues as current SARIF results`() {
        val report =
            InspectionReport(
                toolName = "KInspector",
                projectName = "fixture",
                projectRoot = "/workspace/project",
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
                baselineComparison =
                    BaselineComparison(
                        summary =
                            BaselineComparisonSummary(
                                baselineIssueCount = 1,
                                currentIssueCount = 0,
                                newIssueCount = 0,
                                unchangedIssueCount = 0,
                                fixedIssueCount = 1,
                            ),
                        fixedIssues =
                            listOf(
                                InspectionIssue(
                                    ruleId = "architecture.boundary",
                                    title = "Fixed",
                                    description = "fixed",
                                    severity = Severity.WARNING,
                                    diffStatus = IssueDiffStatus.FIXED,
                                ),
                            ),
                    ),
            )

        val rendered = json.parseToJsonElement(SarifReportRenderer().render(report)).jsonObject
        val run = rendered.getValue("runs").jsonArray.single().jsonObject

        assertTrue(run.getValue("results").jsonArray.isEmpty())
    }

    @Test
    fun `uses custom SARIF category as automation id`() {
        val report =
            InspectionReport(
                toolName = "KInspector",
                projectName = "fixture",
                projectRoot = "/workspace/project",
                generatedAt = "2026-03-06T00:00:00+08:00",
                summary =
                    InspectionSummary(
                        moduleCount = 0,
                        projectDependencyCount = 0,
                        externalDependencyCount = 0,
                        issueCount = 0,
                        errorCount = 0,
                        warningCount = 0,
                        infoCount = 0,
                    ),
                modules = emptyList(),
                issues = emptyList(),
            )

        val rendered = json.parseToJsonElement(SarifReportRenderer(category = "android-main").render(report)).jsonObject
        val run = rendered.getValue("runs").jsonArray.single().jsonObject

        assertEquals("kinspector/android-main", run.getValue("automationDetails").jsonObject.getValue("id").jsonPrimitive.content)
    }

    @Test
    fun `renders localized issue message text when locale is chinese`() {
        val report =
            InspectionReport(
                toolName = "KInspector",
                projectName = "fixture",
                projectRoot = "/workspace/project",
                generatedAt = "2026-03-06T00:00:00+08:00",
                summary =
                    InspectionSummary(
                        moduleCount = 1,
                        projectDependencyCount = 0,
                        externalDependencyCount = 0,
                        issueCount = 1,
                        errorCount = 1,
                        warningCount = 0,
                        infoCount = 0,
                    ),
                rules =
                    listOf(
                        RuleDescriptor(
                            id = "architecture.boundary",
                            title = "Architecture boundary violation",
                            description = "Detect dependencies that cross disallowed module layers or configured boundaries.",
                            defaultSeverity = Severity.ERROR,
                            titleMessageKey = "rule.architecture.boundary.title",
                            descriptionMessageKey = "rule.architecture.boundary.description",
                        ),
                    ),
                modules =
                    listOf(
                        ModuleSnapshot(
                            path = ":feature:feed",
                            name = "feed",
                            directory = "/workspace/project/feature/feed",
                            buildFile = "/workspace/project/feature/feed/build.gradle.kts",
                            layer = "feature",
                        ),
                    ),
                issues =
                    listOf(
                        InspectionIssue(
                            ruleId = "architecture.boundary",
                            title = "Module owner is unresolved",
                            description = "owner missing",
                            severity = Severity.ERROR,
                            location =
                                IssueLocation(
                                    modulePath = ":feature:feed",
                                    filePath = "/workspace/project/feature/feed/build.gradle.kts",
                                    lineNumber = 12,
                                ),
                            titleMessage = localizedMessage("issue.architecture.missing-owner.title"),
                            descriptionMessage =
                                localizedMessage(
                                    "issue.architecture.missing-owner.description",
                                    "modulePath" to ":feature:feed",
                                    "packageHint" to "com.example.feature",
                                ),
                        ),
                    ),
            )

        val rendered = json.parseToJsonElement(SarifReportRenderer(locale = ReportLocale.ZH_CN).render(report)).jsonObject
        val run = rendered.getValue("runs").jsonArray.single().jsonObject
        val descriptor = run.getValue("tool").jsonObject.getValue("driver").jsonObject.getValue("rules").jsonArray.single().jsonObject
        val result = run.getValue("results").jsonArray.single().jsonObject
        val message = result.getValue("message").jsonObject.getValue("text").jsonPrimitive.content

        assertEquals("架构边界违规", descriptor.getValue("shortDescription").jsonObject.getValue("text").jsonPrimitive.content)
        assertTrue(message.contains("模块 Owner 未解析"))
        assertTrue(message.contains("architecture.packageOwners"))
    }
}
