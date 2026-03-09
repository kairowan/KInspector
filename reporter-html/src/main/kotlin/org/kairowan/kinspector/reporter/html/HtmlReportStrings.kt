package org.kairowan.kinspector.reporter.html

import org.kairowan.kinspector.core.IssueDiffStatus
import org.kairowan.kinspector.core.OwnerDriftStatus
import org.kairowan.kinspector.core.ReportLocale
import org.kairowan.kinspector.core.Severity

/** kariowan: HTML strings stay in one locale dictionary so panel structure stays detached from translation concerns. */
internal class HtmlReportStrings(
    val locale: ReportLocale,
) {
    val inspectionReportSuffix: String
        get() = when (locale) {
            ReportLocale.EN -> "inspection report"
            ReportLocale.ZH_CN -> "检查报告"
        }

    val generatedAtPrefix: String
        get() = when (locale) {
            ReportLocale.EN -> "Generated at"
            ReportLocale.ZH_CN -> "生成时间"
        }

    val generatedAtConnector: String
        get() = when (locale) {
            ReportLocale.EN -> "for"
            ReportLocale.ZH_CN -> "项目路径"
        }

    val issuesPanelTitle: String
        get() = when (locale) {
            ReportLocale.EN -> "Issues"
            ReportLocale.ZH_CN -> "问题列表"
        }

    val fixedIssuesPanelTitle: String
        get() = when (locale) {
            ReportLocale.EN -> "Fixed issues since baseline"
            ReportLocale.ZH_CN -> "相对 baseline 已修复问题"
        }

    val versionCatalogsPanelTitle: String
        get() = when (locale) {
            ReportLocale.EN -> "Version catalogs"
            ReportLocale.ZH_CN -> "版本目录"
        }

    val includedBuildsPanelTitle: String
        get() = when (locale) {
            ReportLocale.EN -> "Included builds"
            ReportLocale.ZH_CN -> "Included build 列表"
        }

    val ownerCoveragePanelTitle: String
        get() = when (locale) {
            ReportLocale.EN -> "Owner coverage"
            ReportLocale.ZH_CN -> "Owner 覆盖率"
        }

    val ownerDriftPanelTitle: String
        get() = when (locale) {
            ReportLocale.EN -> "Owner drift"
            ReportLocale.ZH_CN -> "Owner 漂移"
        }

    val modulesPanelTitle: String
        get() = when (locale) {
            ReportLocale.EN -> "Modules"
            ReportLocale.ZH_CN -> "模块列表"
        }

    val unownedModulesSubheading: String
        get() = when (locale) {
            ReportLocale.EN -> "Unowned modules"
            ReportLocale.ZH_CN -> "未归属模块"
        }

    val noIssuesFound: String
        get() = when (locale) {
            ReportLocale.EN -> "No issues found."
            ReportLocale.ZH_CN -> "未发现问题。"
        }

    val allModulesOwned: String
        get() = when (locale) {
            ReportLocale.EN -> "All modules resolve to an owner."
            ReportLocale.ZH_CN -> "所有模块都已解析到 owner。"
        }

    val noOwnerDriftDetected: String
        get() = when (locale) {
            ReportLocale.EN -> "No owner drift detected."
            ReportLocale.ZH_CN -> "未检测到 owner 漂移。"
        }

    fun summaryMetric(label: SummaryLabel): String {
        return when (locale) {
            ReportLocale.EN -> englishSummaryMetric(label)
            ReportLocale.ZH_CN -> chineseSummaryMetric(label)
        }
    }

    fun header(header: HeaderLabel): String {
        return when (locale) {
            ReportLocale.EN -> englishHeader(header)
            ReportLocale.ZH_CN -> chineseHeader(header)
        }
    }

    fun badge(severity: Severity): String {
        return when (locale) {
            ReportLocale.EN -> severity.name
            ReportLocale.ZH_CN ->
                when (severity) {
                    Severity.ERROR -> "错误"
                    Severity.WARNING -> "警告"
                    Severity.INFO -> "信息"
                }
        }
    }

    fun badge(status: IssueDiffStatus?): String {
        if (status == null) return "-"
        return when (locale) {
            ReportLocale.EN -> status.name
            ReportLocale.ZH_CN ->
                when (status) {
                    IssueDiffStatus.NEW -> "新增"
                    IssueDiffStatus.UNCHANGED -> "未变更"
                    IssueDiffStatus.FIXED -> "已修复"
                }
        }
    }

    fun ownerDriftStatus(status: OwnerDriftStatus): String {
        return when (locale) {
            ReportLocale.EN -> status.name
            ReportLocale.ZH_CN ->
                when (status) {
                    OwnerDriftStatus.NEWLY_OWNED -> "新归属"
                    OwnerDriftStatus.RESOLVED_UNOWNED -> "未归属已解决"
                    OwnerDriftStatus.OWNER_CHANGED -> "Owner 已变更"
                    OwnerDriftStatus.BECAME_UNOWNED -> "变为未归属"
                    OwnerDriftStatus.NEWLY_UNOWNED -> "新未归属"
                    OwnerDriftStatus.STILL_UNOWNED -> "仍未归属"
                    OwnerDriftStatus.REMOVED -> "模块已移除"
                }
        }
    }

    fun locationLine(value: Int): String {
        return when (locale) {
            ReportLocale.EN -> "line $value"
            ReportLocale.ZH_CN -> "第 $value 行"
        }
    }

    fun driftDetailPreviousSource(value: String): String {
        return when (locale) {
            ReportLocale.EN -> "previous source=$value"
            ReportLocale.ZH_CN -> "之前来源=$value"
        }
    }

    fun driftDetailCurrentSource(value: String): String {
        return when (locale) {
            ReportLocale.EN -> "current source=$value"
            ReportLocale.ZH_CN -> "当前来源=$value"
        }
    }

    fun driftDetailPreviousHint(value: String): String {
        return when (locale) {
            ReportLocale.EN -> "previous hint=$value"
            ReportLocale.ZH_CN -> "之前提示=$value"
        }
    }

    fun driftDetailCurrentHint(value: String): String {
        return when (locale) {
            ReportLocale.EN -> "current hint=$value"
            ReportLocale.ZH_CN -> "当前提示=$value"
        }
    }

    private fun englishSummaryMetric(label: SummaryLabel): String {
        return when (label) {
            SummaryLabel.MODULES -> "Modules"
            SummaryLabel.DEPENDENCIES -> "Dependencies"
            SummaryLabel.ERRORS -> "Errors"
            SummaryLabel.WARNINGS -> "Warnings"
            SummaryLabel.INFO -> "Info"
            SummaryLabel.NEW -> "New"
            SummaryLabel.UNCHANGED -> "Unchanged"
            SummaryLabel.FIXED -> "Fixed"
            SummaryLabel.OWNED -> "Owned"
            SummaryLabel.UNOWNED -> "Unowned"
            SummaryLabel.OWNERS -> "Owners"
            SummaryLabel.OWNER_CHANGED -> "Owner changed"
            SummaryLabel.BECAME_UNOWNED -> "Became unowned"
            SummaryLabel.NEWLY_UNOWNED -> "Newly unowned"
            SummaryLabel.RESOLVED_UNOWNED -> "Resolved unowned"
            SummaryLabel.BASELINE_OWNED -> "Baseline owned"
            SummaryLabel.BASELINE_UNOWNED -> "Baseline unowned"
            SummaryLabel.CURRENT_OWNED -> "Current owned"
            SummaryLabel.CURRENT_UNOWNED -> "Current unowned"
            SummaryLabel.NEWLY_OWNED -> "Newly owned"
            SummaryLabel.STILL_UNOWNED -> "Still unowned"
            SummaryLabel.REMOVED_MODULES -> "Removed modules"
        }
    }

    private fun chineseSummaryMetric(label: SummaryLabel): String {
        return when (label) {
            SummaryLabel.MODULES -> "模块数"
            SummaryLabel.DEPENDENCIES -> "依赖数"
            SummaryLabel.ERRORS -> "错误数"
            SummaryLabel.WARNINGS -> "警告数"
            SummaryLabel.INFO -> "信息数"
            SummaryLabel.NEW -> "新增"
            SummaryLabel.UNCHANGED -> "未变更"
            SummaryLabel.FIXED -> "已修复"
            SummaryLabel.OWNED -> "已归属"
            SummaryLabel.UNOWNED -> "未归属"
            SummaryLabel.OWNERS -> "Owner 数"
            SummaryLabel.OWNER_CHANGED -> "Owner 已变更"
            SummaryLabel.BECAME_UNOWNED -> "变为未归属"
            SummaryLabel.NEWLY_UNOWNED -> "新未归属"
            SummaryLabel.RESOLVED_UNOWNED -> "未归属已解决"
            SummaryLabel.BASELINE_OWNED -> "Baseline 已归属"
            SummaryLabel.BASELINE_UNOWNED -> "Baseline 未归属"
            SummaryLabel.CURRENT_OWNED -> "当前已归属"
            SummaryLabel.CURRENT_UNOWNED -> "当前未归属"
            SummaryLabel.NEWLY_OWNED -> "新归属"
            SummaryLabel.STILL_UNOWNED -> "仍未归属"
            SummaryLabel.REMOVED_MODULES -> "已移除模块"
        }
    }

    private fun englishHeader(header: HeaderLabel): String {
        return when (header) {
            HeaderLabel.DIFF -> "Diff"
            HeaderLabel.SEVERITY -> "Severity"
            HeaderLabel.RULE -> "Rule"
            HeaderLabel.TITLE -> "Title"
            HeaderLabel.LOCATION -> "Location"
            HeaderLabel.SUGGESTION -> "Suggestion"
            HeaderLabel.MODULE -> "Module"
            HeaderLabel.LAYER -> "Layer"
            HeaderLabel.PLUGINS -> "Plugins"
            HeaderLabel.PROJECT_DEPS -> "Project deps"
            HeaderLabel.EXTERNAL_DEPS -> "External deps"
            HeaderLabel.TOOLCHAIN -> "Toolchain"
            HeaderLabel.ANDROID -> "Android"
            HeaderLabel.NAME -> "Name"
            HeaderLabel.SOURCE -> "Source"
            HeaderLabel.LIBRARIES -> "Libraries"
            HeaderLabel.BUNDLES -> "Bundles"
            HeaderLabel.DIRECTORY -> "Directory"
            HeaderLabel.PRECOMPILED_PLUGINS -> "Precompiled plugins"
            HeaderLabel.OWNER -> "Owner"
            HeaderLabel.MODULES -> "Modules"
            HeaderLabel.RESOLUTION_SOURCE -> "Resolution source"
            HeaderLabel.PACKAGE_HINT -> "Package hint"
            HeaderLabel.STATUS -> "Status"
            HeaderLabel.PREVIOUS_OWNER -> "Previous owner"
            HeaderLabel.CURRENT_OWNER -> "Current owner"
            HeaderLabel.DETAILS -> "Details"
            HeaderLabel.METRIC -> "Metric"
            HeaderLabel.VALUE -> "Value"
        }
    }

    private fun chineseHeader(header: HeaderLabel): String {
        return when (header) {
            HeaderLabel.DIFF -> "Diff"
            HeaderLabel.SEVERITY -> "严重级别"
            HeaderLabel.RULE -> "规则"
            HeaderLabel.TITLE -> "标题"
            HeaderLabel.LOCATION -> "位置"
            HeaderLabel.SUGGESTION -> "建议"
            HeaderLabel.MODULE -> "模块"
            HeaderLabel.LAYER -> "层级"
            HeaderLabel.PLUGINS -> "插件"
            HeaderLabel.PROJECT_DEPS -> "项目依赖"
            HeaderLabel.EXTERNAL_DEPS -> "外部依赖"
            HeaderLabel.TOOLCHAIN -> "Toolchain"
            HeaderLabel.ANDROID -> "Android"
            HeaderLabel.NAME -> "名称"
            HeaderLabel.SOURCE -> "来源"
            HeaderLabel.LIBRARIES -> "库"
            HeaderLabel.BUNDLES -> "Bundle"
            HeaderLabel.DIRECTORY -> "目录"
            HeaderLabel.PRECOMPILED_PLUGINS -> "预编译插件"
            HeaderLabel.OWNER -> "Owner"
            HeaderLabel.MODULES -> "模块"
            HeaderLabel.RESOLUTION_SOURCE -> "解析来源"
            HeaderLabel.PACKAGE_HINT -> "包提示"
            HeaderLabel.STATUS -> "状态"
            HeaderLabel.PREVIOUS_OWNER -> "之前 Owner"
            HeaderLabel.CURRENT_OWNER -> "当前 Owner"
            HeaderLabel.DETAILS -> "详情"
            HeaderLabel.METRIC -> "指标"
            HeaderLabel.VALUE -> "值"
        }
    }
}

internal enum class SummaryLabel {
    MODULES,
    DEPENDENCIES,
    ERRORS,
    WARNINGS,
    INFO,
    NEW,
    UNCHANGED,
    FIXED,
    OWNED,
    UNOWNED,
    OWNERS,
    OWNER_CHANGED,
    BECAME_UNOWNED,
    NEWLY_UNOWNED,
    RESOLVED_UNOWNED,
    BASELINE_OWNED,
    BASELINE_UNOWNED,
    CURRENT_OWNED,
    CURRENT_UNOWNED,
    NEWLY_OWNED,
    STILL_UNOWNED,
    REMOVED_MODULES,
}

internal enum class HeaderLabel {
    DIFF,
    SEVERITY,
    RULE,
    TITLE,
    LOCATION,
    SUGGESTION,
    MODULE,
    LAYER,
    PLUGINS,
    PROJECT_DEPS,
    EXTERNAL_DEPS,
    TOOLCHAIN,
    ANDROID,
    NAME,
    SOURCE,
    LIBRARIES,
    BUNDLES,
    DIRECTORY,
    PRECOMPILED_PLUGINS,
    OWNER,
    MODULES,
    RESOLUTION_SOURCE,
    PACKAGE_HINT,
    STATUS,
    PREVIOUS_OWNER,
    CURRENT_OWNER,
    DETAILS,
    METRIC,
    VALUE,
}
