package org.kairowan.kinspector.core

/** kariowan: Terminal labels are isolated so localizing the console output does not expand renderer control flow. */
internal class TerminalReportStrings(
    private val locale: ReportLocale,
) {
    val rootLabel: String
        get() = when (locale) {
            ReportLocale.EN -> "Root"
            ReportLocale.ZH_CN -> "根目录"
        }

    val generatedLabel: String
        get() = when (locale) {
            ReportLocale.EN -> "Generated"
            ReportLocale.ZH_CN -> "生成时间"
        }

    val summaryLabel: String
        get() = when (locale) {
            ReportLocale.EN -> "Summary"
            ReportLocale.ZH_CN -> "摘要"
        }

    val baselineLabel: String
        get() = when (locale) {
            ReportLocale.EN -> "Baseline"
            ReportLocale.ZH_CN -> "Baseline"
        }

    val modulesSectionTitle: String
        get() = when (locale) {
            ReportLocale.EN -> "Modules"
            ReportLocale.ZH_CN -> "模块列表"
        }

    val versionCatalogsSectionTitle: String
        get() = when (locale) {
            ReportLocale.EN -> "Version Catalogs"
            ReportLocale.ZH_CN -> "版本目录"
        }

    val includedBuildsSectionTitle: String
        get() = when (locale) {
            ReportLocale.EN -> "Included Builds"
            ReportLocale.ZH_CN -> "Included Build 列表"
        }

    val ownerCoverageSectionTitle: String
        get() = when (locale) {
            ReportLocale.EN -> "Owner Coverage"
            ReportLocale.ZH_CN -> "Owner 覆盖率"
        }

    val ownerDriftSectionTitle: String
        get() = when (locale) {
            ReportLocale.EN -> "Owner Drift"
            ReportLocale.ZH_CN -> "Owner 漂移"
        }

    val issuesSectionTitle: String
        get() = when (locale) {
            ReportLocale.EN -> "Issues"
            ReportLocale.ZH_CN -> "问题列表"
        }

    val fixedIssuesSectionTitle: String
        get() = when (locale) {
            ReportLocale.EN -> "Fixed Issues"
            ReportLocale.ZH_CN -> "已修复问题"
        }

    val ownersLabel: String
        get() = when (locale) {
            ReportLocale.EN -> "owners"
            ReportLocale.ZH_CN -> "owners"
        }

    val unresolvedLabel: String
        get() = when (locale) {
            ReportLocale.EN -> "unresolved"
            ReportLocale.ZH_CN -> "未归属"
        }

    val driftLabel: String
        get() = when (locale) {
            ReportLocale.EN -> "drift"
            ReportLocale.ZH_CN -> "漂移详情"
        }

    val summaryDetailsLabel: String
        get() = when (locale) {
            ReportLocale.EN -> "summary"
            ReportLocale.ZH_CN -> "摘要"
        }

    val changesLabel: String
        get() = when (locale) {
            ReportLocale.EN -> "changes"
            ReportLocale.ZH_CN -> "变化"
        }

    val noIssuesFound: String
        get() = when (locale) {
            ReportLocale.EN -> "No issues found."
            ReportLocale.ZH_CN -> "未发现问题。"
        }

    val none: String
        get() = when (locale) {
            ReportLocale.EN -> "(none)"
            ReportLocale.ZH_CN -> "(无)"
        }

    fun summaryLine(
        moduleCount: Int,
        projectDependencyCount: Int,
        issueCount: Int,
        errorCount: Int,
        warningCount: Int,
        infoCount: Int,
    ): String {
        return when (locale) {
            ReportLocale.EN ->
                "modules=$moduleCount, projectDeps=$projectDependencyCount, issues=$issueCount, errors=$errorCount, warnings=$warningCount, info=$infoCount"

            ReportLocale.ZH_CN ->
                "模块数=$moduleCount, 项目依赖=$projectDependencyCount, 问题数=$issueCount, 错误数=$errorCount, 警告数=$warningCount, 信息数=$infoCount"
        }
    }

    fun baselineLine(
        baselineIssueCount: Int,
        newIssueCount: Int,
        unchangedIssueCount: Int,
        fixedIssueCount: Int,
    ): String {
        return when (locale) {
            ReportLocale.EN ->
                "baseline=$baselineIssueCount, new=$newIssueCount, unchanged=$unchangedIssueCount, fixed=$fixedIssueCount"

            ReportLocale.ZH_CN ->
                "baseline=$baselineIssueCount, 新增=$newIssueCount, 未变更=$unchangedIssueCount, 已修复=$fixedIssueCount"
        }
    }

    fun ownerCoverageSummary(
        totalModules: Int,
        ownedModules: Int,
        unownedModules: Int,
        ownerCount: Int,
    ): String {
        return when (locale) {
            ReportLocale.EN -> "total=$totalModules, owned=$ownedModules, unowned=$unownedModules, owners=$ownerCount"
            ReportLocale.ZH_CN -> "总模块=$totalModules, 已归属=$ownedModules, 未归属=$unownedModules, owner 数=$ownerCount"
        }
    }

    fun ownerDriftSummary(
        baselineOwned: Int,
        baselineUnowned: Int,
        currentOwned: Int,
        currentUnowned: Int,
    ): String {
        return when (locale) {
            ReportLocale.EN ->
                "baselineOwned=$baselineOwned, baselineUnowned=$baselineUnowned, currentOwned=$currentOwned, currentUnowned=$currentUnowned"

            ReportLocale.ZH_CN ->
                "baseline 已归属=$baselineOwned, baseline 未归属=$baselineUnowned, 当前已归属=$currentOwned, 当前未归属=$currentUnowned"
        }
    }

    fun ownerDriftChanges(
        newlyOwned: Int,
        resolvedUnowned: Int,
        ownerChanged: Int,
        becameUnowned: Int,
        newlyUnowned: Int,
        stillUnowned: Int,
        removed: Int,
    ): String {
        return when (locale) {
            ReportLocale.EN ->
                "newlyOwned=$newlyOwned, resolvedUnowned=$resolvedUnowned, ownerChanged=$ownerChanged, becameUnowned=$becameUnowned, newlyUnowned=$newlyUnowned, stillUnowned=$stillUnowned, removed=$removed"

            ReportLocale.ZH_CN ->
                "新归属=$newlyOwned, 未归属已解决=$resolvedUnowned, owner 已变更=$ownerChanged, 变为未归属=$becameUnowned, 新未归属=$newlyUnowned, 仍未归属=$stillUnowned, 已移除=$removed"
        }
    }

    fun severity(severity: Severity): String {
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

    fun issueDiffStatus(status: IssueDiffStatus): String {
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

    fun lineNumber(lineNumber: Int): String {
        return when (locale) {
            ReportLocale.EN -> "line $lineNumber"
            ReportLocale.ZH_CN -> "第 $lineNumber 行"
        }
    }

    fun issueLocationLabel(location: String): String {
        return when (locale) {
            ReportLocale.EN -> "location: $location"
            ReportLocale.ZH_CN -> "位置: $location"
        }
    }

    fun issueSuggestionLabel(suggestion: String): String {
        return when (locale) {
            ReportLocale.EN -> "suggestion: $suggestion"
            ReportLocale.ZH_CN -> "建议: $suggestion"
        }
    }

    fun ownerCoverageHint(packageHint: String): String {
        return when (locale) {
            ReportLocale.EN -> "packageHint=$packageHint"
            ReportLocale.ZH_CN -> "包提示=$packageHint"
        }
    }

    fun ownerDriftPreviousOwner(owner: String): String {
        return when (locale) {
            ReportLocale.EN -> "prev=$owner"
            ReportLocale.ZH_CN -> "之前 owner=$owner"
        }
    }

    fun ownerDriftCurrentOwner(owner: String): String {
        return when (locale) {
            ReportLocale.EN -> "current=$owner"
            ReportLocale.ZH_CN -> "当前 owner=$owner"
        }
    }

    fun ownerDriftHint(packageHint: String): String {
        return when (locale) {
            ReportLocale.EN -> "hint=$packageHint"
            ReportLocale.ZH_CN -> "提示=$packageHint"
        }
    }
}
