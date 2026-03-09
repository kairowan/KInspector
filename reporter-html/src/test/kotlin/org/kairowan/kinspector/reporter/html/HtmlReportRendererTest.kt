package org.kairowan.kinspector.reporter.html

import org.kairowan.kinspector.core.InspectionIssue
import org.kairowan.kinspector.core.InspectionReport
import org.kairowan.kinspector.core.InspectionSummary
import org.kairowan.kinspector.core.IssueDiffStatus
import org.kairowan.kinspector.core.IssueLocation
import org.kairowan.kinspector.core.ReportLocale
import org.kairowan.kinspector.core.Severity
import org.kairowan.kinspector.core.localizedMessage
import kotlin.test.Test
import kotlin.test.assertTrue

class HtmlReportRendererTest {
    @Test
    fun `renders chinese locale labels when requested`() {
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

        val html = HtmlReportRenderer(locale = ReportLocale.ZH_CN).render(report)

        assertTrue(html.contains("<html lang=\"zh-CN\">"))
        assertTrue(html.contains("data-locale-button=\"en\""))
        assertTrue(html.contains("data-locale-button=\"zh-cn\""))
        assertTrue(html.contains("data-report-locale=\"en\""))
        assertTrue(html.contains("data-report-locale=\"zh-cn\""))
        assertTrue(html.contains("fixture 检查报告"))
        assertTrue(html.contains("fixture inspection report"))
        assertTrue(html.contains("<h2>问题列表</h2>"))
        assertTrue(html.contains("模块 Owner 未解析"))
        assertTrue(html.contains("<th>严重级别</th>"))
        assertTrue(html.contains("错误"))
        assertTrue(html.contains("第 42 行"))
    }
}
