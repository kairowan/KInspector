package org.kairowan.kinspector.core

import kotlin.test.Test
import kotlin.test.assertTrue

class TerminalReportRendererTest {
    @Test
    fun `renders chinese terminal labels when requested`() {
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
                modules = emptyList(),
                issues =
                    listOf(
                        InspectionIssue(
                            ruleId = "architecture.boundary",
                            title = "Module owner is unresolved",
                            description = "owner missing",
                            severity = Severity.ERROR,
                            diffStatus = IssueDiffStatus.NEW,
                            location = IssueLocation(modulePath = ":feature:feed", lineNumber = 42),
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

        val output = TerminalReportRenderer(locale = ReportLocale.ZH_CN).render(report)

        assertTrue(output.contains("根目录"))
        assertTrue(output.contains("摘要"))
        assertTrue(output.contains("问题列表"))
        assertTrue(output.contains("[新增][错误]"))
        assertTrue(output.contains("模块 Owner 未解析"))
        assertTrue(output.contains("位置: :feature:feed | 第 42 行"))
    }
}
