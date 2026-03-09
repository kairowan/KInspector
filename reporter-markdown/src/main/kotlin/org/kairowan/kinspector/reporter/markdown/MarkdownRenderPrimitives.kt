package org.kairowan.kinspector.reporter.markdown

import org.kairowan.kinspector.core.InspectionIssue
import org.kairowan.kinspector.core.MarkdownOverflowStrategy

internal data class SummaryMetric(
    val label: String,
    val value: Any,
)

/** kariowan: Markdown building blocks stay centralized so section renderers share one escaping and overflow policy. */
internal object MarkdownRenderPrimitives {
    fun document(
        strings: MarkdownReportStrings,
        vararg sections: String?,
    ): String {
        return listOf("# ${strings.documentTitle}")
            .plus(sections.filterNotNull())
            .joinToString("\n\n")
            .trimEnd()
    }

    fun renderSection(title: String, body: String): String {
        return "## $title\n\n$body"
    }

    fun renderSummaryTable(
        metrics: List<SummaryMetric>,
        strings: MarkdownReportStrings,
    ): String {
        val rows = metrics.map { "| ${it.label} | ${it.value} |" }
        return markdownTable(
            header = listOf("| ${strings.metricHeader} | ${strings.valueHeader} |", "| --- | ---: |"),
            rows = rows,
        )
    }

    fun <T> renderLimitedTable(
        rows: List<T>,
        itemLimit: Int?,
        overflowStrategy: MarkdownOverflowStrategy?,
        overflowLabel: String,
        strings: MarkdownReportStrings,
        header: List<String>,
        rowRenderer: (T) -> String,
    ): String {
        if (rows.isEmpty()) return strings.noItemsFound

        val normalizedLimit = itemLimit?.coerceAtLeast(1)
        if (normalizedLimit == null || overflowStrategy == null || rows.size <= normalizedLimit) {
            return markdownTable(header, rows.map(rowRenderer))
        }

        val visibleRows = rows.take(normalizedLimit)
        val hiddenRows = rows.drop(normalizedLimit)

        return buildString {
            appendLine(markdownTable(header, visibleRows.map(rowRenderer)))
            appendLine()
            appendLine(renderOverflowBlock(hiddenRows, overflowStrategy, overflowLabel, strings, header, rowRenderer))
        }.trimEnd()
    }

    fun valueCell(value: String?): String = value?.let { "`$it`" } ?: "-"

    fun escape(value: String): String {
        return value.replace("|", "\\|").replace("\n", "<br>")
    }

    private fun <T> renderOverflowBlock(
        hiddenRows: List<T>,
        overflowStrategy: MarkdownOverflowStrategy,
        overflowLabel: String,
        strings: MarkdownReportStrings,
        header: List<String>,
        rowRenderer: (T) -> String,
    ): String {
        return when (overflowStrategy) {
            MarkdownOverflowStrategy.COLLAPSE -> {
                // kariowan: Collapse preserves the full payload for manual inspection while keeping
                // the default PR comment compact enough for GitHub review surfaces.
                buildString {
                    appendLine("<details>")
                    appendLine("<summary>${strings.overflowLabel(hiddenRows.size, overflowLabel)}</summary>")
                    appendLine()
                    appendLine(markdownTable(header, hiddenRows.map(rowRenderer)))
                    appendLine("</details>")
                }.trimEnd()
            }

            MarkdownOverflowStrategy.TRUNCATE ->
                // kariowan: Truncate is the hard limit mode for teams that want deterministic comment size.
                strings.truncatedLabel(hiddenRows.size, overflowLabel)
        }
    }

    private fun markdownTable(
        header: List<String>,
        rows: List<String>,
    ): String {
        return buildString {
            header.forEach(::appendLine)
            rows.forEach(::appendLine)
        }.trimEnd()
    }

    fun location(
        issue: InspectionIssue,
        strings: MarkdownReportStrings,
    ): String {
        return listOfNotNull(
            issue.location?.modulePath,
            issue.location?.filePath,
            issue.location?.lineNumber?.let(strings::locationLine),
        ).joinToString(" | ").ifBlank { "-" }
    }
}
