package org.kairowan.kinspector.reporter.markdown

import org.kairowan.kinspector.core.OwnerDriftStatus
import org.kairowan.kinspector.core.ReportLocale
import org.kairowan.kinspector.core.Severity

/** kariowan: Markdown strings stay locale-aware without leaking translation branches into section assembly. */
internal class MarkdownReportStrings(
    internal val locale: ReportLocale,
) {
    val documentTitle: String
        get() = when (locale) {
            ReportLocale.EN -> "KInspector PR Summary"
            ReportLocale.ZH_CN -> "KInspector PR 摘要"
        }

    val metricHeader: String
        get() = when (locale) {
            ReportLocale.EN -> "Metric"
            ReportLocale.ZH_CN -> "指标"
        }

    val valueHeader: String
        get() = when (locale) {
            ReportLocale.EN -> "Value"
            ReportLocale.ZH_CN -> "值"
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

    val ownerDriftSummarySectionTitle: String
        get() = when (locale) {
            ReportLocale.EN -> "Owner Drift Summary"
            ReportLocale.ZH_CN -> "Owner 漂移摘要"
        }

    val fixedIssuesSectionTitle: String
        get() = when (locale) {
            ReportLocale.EN -> "Fixed Issues"
            ReportLocale.ZH_CN -> "已修复问题"
        }

    val issuesMetricLabel: String
        get() = when (locale) {
            ReportLocale.EN -> "Issues"
            ReportLocale.ZH_CN -> "问题数"
        }

    val visibleIssuesMetricLabel: String
        get() = when (locale) {
            ReportLocale.EN -> "Visible issues"
            ReportLocale.ZH_CN -> "可见问题"
        }

    val ownersSubsectionTitle: String
        get() = when (locale) {
            ReportLocale.EN -> "Owners"
            ReportLocale.ZH_CN -> "Owner 列表"
        }

    val unownedModulesSubsectionTitle: String
        get() = when (locale) {
            ReportLocale.EN -> "Unowned Modules"
            ReportLocale.ZH_CN -> "未归属模块"
        }

    val noItemsFound: String
        get() = when (locale) {
            ReportLocale.EN -> "No items found."
            ReportLocale.ZH_CN -> "没有可显示的条目。"
        }

    val noIssuesFound: String
        get() = when (locale) {
            ReportLocale.EN -> "No issues found."
            ReportLocale.ZH_CN -> "未发现问题。"
        }

    val noOwnerDriftDetected: String
        get() = when (locale) {
            ReportLocale.EN -> "No owner drift detected."
            ReportLocale.ZH_CN -> "未检测到 owner 漂移。"
        }

    val noOwnerDriftBaselineAvailable: String
        get() = when (locale) {
            ReportLocale.EN -> "No owner drift baseline is available."
            ReportLocale.ZH_CN -> "没有可用于 owner 漂移比对的 baseline。"
        }

    val noActionableOwnerDriftDetected: String
        get() = when (locale) {
            ReportLocale.EN -> "No actionable owner drift detected."
            ReportLocale.ZH_CN -> "未检测到需要处理的 owner 漂移。"
        }

    val noOwnedModules: String
        get() = when (locale) {
            ReportLocale.EN -> "No modules currently resolve to an owner."
            ReportLocale.ZH_CN -> "当前没有模块解析到 owner。"
        }

    val noUnownedModules: String
        get() = when (locale) {
            ReportLocale.EN -> "No unowned modules."
            ReportLocale.ZH_CN -> "没有未归属模块。"
        }

    fun issueSectionTitle(hasBaseline: Boolean): String {
        return when (locale) {
            ReportLocale.EN -> if (hasBaseline) "New Issues" else "Issues"
            ReportLocale.ZH_CN -> if (hasBaseline) "新增问题" else "问题列表"
        }
    }

    fun compactIssueSectionTitle(hasBaseline: Boolean): String {
        return when (locale) {
            ReportLocale.EN -> if (hasBaseline) "New Issues" else "Current Issues"
            ReportLocale.ZH_CN -> if (hasBaseline) "新增问题" else "当前问题"
        }
    }

    fun overflowLabel(count: Int, itemLabel: String): String {
        return when (locale) {
            ReportLocale.EN -> {
                val suffix = if (count == 1) "" else "s"
                "Show $count more $itemLabel$suffix"
            }
            ReportLocale.ZH_CN -> "展开剩余 $count 条$itemLabel"
        }
    }

    fun truncatedLabel(count: Int, itemLabel: String): String {
        return when (locale) {
            ReportLocale.EN -> "_Truncated. $count more $itemLabel omitted._"
            ReportLocale.ZH_CN -> "_已截断，另外 $count 条${itemLabel}未显示。_"
        }
    }

    fun locationLine(lineNumber: Int): String {
        return when (locale) {
            ReportLocale.EN -> "line $lineNumber"
            ReportLocale.ZH_CN -> "第 $lineNumber 行"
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

    fun driftDetailPreviousSource(value: String): String {
        return when (locale) {
            ReportLocale.EN -> "previous source: `$value`"
            ReportLocale.ZH_CN -> "之前来源: `$value`"
        }
    }

    fun driftDetailCurrentSource(value: String): String {
        return when (locale) {
            ReportLocale.EN -> "current source: `$value`"
            ReportLocale.ZH_CN -> "当前来源: `$value`"
        }
    }

    fun driftDetailPreviousHint(value: String): String {
        return when (locale) {
            ReportLocale.EN -> "previous hint: `$value`"
            ReportLocale.ZH_CN -> "之前提示: `$value`"
        }
    }

    fun driftDetailCurrentHint(value: String): String {
        return when (locale) {
            ReportLocale.EN -> "current hint: `$value`"
            ReportLocale.ZH_CN -> "当前提示: `$value`"
        }
    }

    fun metricProject(value: String): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Project"
            ReportLocale.ZH_CN -> "项目"
        },
        value,
    )

    fun metricModules(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Modules"
            ReportLocale.ZH_CN -> "模块数"
        },
        value,
    )

    fun metricErrors(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Errors"
            ReportLocale.ZH_CN -> "错误数"
        },
        value,
    )

    fun metricWarnings(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Warnings"
            ReportLocale.ZH_CN -> "警告数"
        },
        value,
    )

    fun metricInfo(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Info"
            ReportLocale.ZH_CN -> "信息数"
        },
        value,
    )

    fun metricNew(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "New"
            ReportLocale.ZH_CN -> "新增"
        },
        value,
    )

    fun metricUnchanged(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Unchanged"
            ReportLocale.ZH_CN -> "未变更"
        },
        value,
    )

    fun metricFixed(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Fixed"
            ReportLocale.ZH_CN -> "已修复"
        },
        value,
    )

    fun metricOwnedModules(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Owned modules"
            ReportLocale.ZH_CN -> "已归属模块"
        },
        value,
    )

    fun metricUnownedModules(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Unowned modules"
            ReportLocale.ZH_CN -> "未归属模块"
        },
        value,
    )

    fun metricOwners(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Owners"
            ReportLocale.ZH_CN -> "Owner 数"
        },
        value,
    )

    fun metricOwnerChanged(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Owner changed"
            ReportLocale.ZH_CN -> "Owner 已变更"
        },
        value,
    )

    fun metricBecameUnowned(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Became unowned"
            ReportLocale.ZH_CN -> "变为未归属"
        },
        value,
    )

    fun metricNewlyUnowned(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Newly unowned"
            ReportLocale.ZH_CN -> "新未归属"
        },
        value,
    )

    fun metricResolvedUnowned(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Resolved unowned"
            ReportLocale.ZH_CN -> "未归属已解决"
        },
        value,
    )

    fun metricBaselineOwned(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Baseline owned"
            ReportLocale.ZH_CN -> "Baseline 已归属"
        },
        value,
    )

    fun metricBaselineUnowned(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Baseline unowned"
            ReportLocale.ZH_CN -> "Baseline 未归属"
        },
        value,
    )

    fun metricCurrentOwned(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Current owned"
            ReportLocale.ZH_CN -> "当前已归属"
        },
        value,
    )

    fun metricCurrentUnowned(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Current unowned"
            ReportLocale.ZH_CN -> "当前未归属"
        },
        value,
    )

    fun metricNewlyOwned(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Newly owned"
            ReportLocale.ZH_CN -> "新归属"
        },
        value,
    )

    fun metricStillUnowned(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Still unowned"
            ReportLocale.ZH_CN -> "仍未归属"
        },
        value,
    )

    fun metricRemovedModules(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Removed modules"
            ReportLocale.ZH_CN -> "已移除模块"
        },
        value,
    )

    fun metricActionableDrift(value: Int): SummaryMetric = metric(
        when (locale) {
            ReportLocale.EN -> "Actionable drift"
            ReportLocale.ZH_CN -> "需处理漂移"
        },
        value,
    )

    val ownerTableHeader: List<String>
        get() = tableHeader(
            when (locale) {
                ReportLocale.EN -> listOf("Owner", "Modules", "Source")
                ReportLocale.ZH_CN -> listOf("Owner", "模块", "来源")
            },
        )

    val unownedModuleHeader: List<String>
        get() = tableHeader(
            when (locale) {
                ReportLocale.EN -> listOf("Module", "Package hint")
                ReportLocale.ZH_CN -> listOf("模块", "包提示")
            },
        )

    val ownerDriftHeader: List<String>
        get() = tableHeader(
            when (locale) {
                ReportLocale.EN -> listOf("Status", "Module", "Previous owner", "Current owner", "Details")
                ReportLocale.ZH_CN -> listOf("状态", "模块", "之前 Owner", "当前 Owner", "详情")
            },
        )

    val issueHeader: List<String>
        get() = tableHeader(
            when (locale) {
                ReportLocale.EN -> listOf("Severity", "Rule", "Title", "Location")
                ReportLocale.ZH_CN -> listOf("严重级别", "规则", "标题", "位置")
            },
        )

    private fun metric(label: String, value: Any): SummaryMetric {
        return SummaryMetric(label = label, value = value)
    }

    private fun tableHeader(columns: List<String>): List<String> {
        return listOf(
            "| ${columns.joinToString(" | ")} |",
            "| ${columns.joinToString(" | ") { "---" }} |",
        )
    }
}
