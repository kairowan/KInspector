package org.kairowan.kinspector.cli

import org.kairowan.kinspector.core.CompactIssueSortStrategy
import org.kairowan.kinspector.core.IssueOutputMode
import org.kairowan.kinspector.core.MarkdownOverflowStrategy
import org.kairowan.kinspector.core.MarkdownSummaryMode
import org.kairowan.kinspector.core.OwnerDriftStatus
import org.kairowan.kinspector.core.ReportFormat
import org.kairowan.kinspector.core.ReportLocale
import java.nio.file.Path

/** kariowan: Argument parser and help text provider for the standalone KInspector CLI. */
object CliParser {
    fun parse(args: Array<String>): CliOptions {
        var index = 0
        var options = CliOptions()

        while (index < args.size) {
            val arg = args[index]
            val parsed = applyArgument(arg, args, index, options)
            options = parsed.options
            index = parsed.nextIndex
        }

        return options
    }

    fun helpText(): String {
        return """
            KInspector scans Kotlin and Android multi-module projects for dependency, Gradle, architecture, and coroutine issues.

            Usage:
              kinspector --project <path> [--config <file>] [--baseline <file>] [--write-baseline <file>] [--formats terminal,json,html,markdown,sarif] [--output-dir <dir>] [--report-locale <en|zh-cn>] [--sarif-category <name>] [--pr-comment-file <file>] [--pr-comment-mode <full|compact>] [--pr-comment-max-items <n>] [--pr-comment-overflow <collapse|truncate>] [--pr-comment-sort <default|severity>] [--write-github-step-summary] [--emit-github-annotations] [--diff-only] [--fail-on-error] [--fail-on-new-error] [--fail-on-unowned-module] [--fail-on-owner-drift] [--fail-on-owner-drift-statuses <csv>]

            Options:
              --project <path>      Project root to inspect. Defaults to current directory.
              --config <file>       Optional JSON or YAML config file for rule overrides and architecture settings.
              --baseline <file>     Compare current issues against a previous JSON report baseline.
              --write-baseline <file>  Write the current report JSON to the provided baseline file path.
              --formats <list>      Comma-separated formats: terminal,json,html,markdown,sarif. Defaults to terminal,json,html.
              --output-dir <dir>    Output directory for JSON, HTML, Markdown, and SARIF reports. Defaults to build/reports/kinspector.
              --report-locale <locale>  Locale for terminal, Markdown, HTML, and SARIF message text. Supported: en, zh-cn. Defaults to config.reporting.locale or en.
              --sarif-category <name>  Optional category/id for SARIF runs, useful for GitHub code scanning partitioning.
              --pr-comment-file <file>  Write the Markdown PR summary to a dedicated file for later upsert into a GitHub pull request comment.
              --pr-comment-mode <mode>  Markdown style for --pr-comment-file. Supported: full, compact. Defaults to full.
              --pr-comment-max-items <n>  Per-section item limit for compact PR comments. Defaults to 20.
              --pr-comment-overflow <strategy>  Compact PR comment overflow handling. Supported: collapse, truncate. Defaults to collapse.
              --pr-comment-sort <strategy>  Compact PR comment issue ordering. Supported: default, severity. Defaults to default.
              --write-github-step-summary  Append Markdown PR summary output to the GitHub Actions step summary file when GITHUB_STEP_SUMMARY is available.
              --emit-github-annotations  Print GitHub workflow commands for issue and owner coverage annotations to stdout.
              --diff-only           Requires --baseline. Filters reports down to NEW current issues and FIXED baseline issues.
              --fail-on-error       Exit with code 2 when at least one ERROR issue is found.
              --fail-on-new-error   Exit with code 3 when at least one NEW ERROR issue is found against the baseline.
              --fail-on-unowned-module  Exit with code 4 when ownership mode is active and at least one module has no resolved owner.
              --fail-on-owner-drift  Exit with code 5 when ownership baseline drift includes OWNER_CHANGED, BECAME_UNOWNED, or NEWLY_UNOWNED.
              --fail-on-owner-drift-statuses <csv>  Override the owner drift statuses that trigger exit code 5, e.g. BECAME_UNOWNED or OWNER_CHANGED,BECAME_UNOWNED.
              --help, -h            Show this help message.

            Examples:
              kinspector --project .
              kinspector --project /workspace/app --formats terminal,html,markdown,sarif
              kinspector --project . --report-locale zh-cn --formats html,markdown
              kinspector --project . --formats sarif --sarif-category android-main
              kinspector --project . --formats markdown --pr-comment-file build/reports/kinspector/comment.md --pr-comment-mode compact --pr-comment-max-items 10 --pr-comment-overflow collapse --pr-comment-sort severity --write-github-step-summary --emit-github-annotations
              kinspector --project . --config kinspector.json --fail-on-error
              kinspector --project . --baseline baseline.json --diff-only --formats terminal,html
              kinspector --project . --baseline baseline.json --fail-on-new-error
              kinspector --project . --baseline baseline.json --fail-on-owner-drift-statuses BECAME_UNOWNED
        """.trimIndent()
    }

    private fun applyArgument(
        arg: String,
        args: Array<String>,
        index: Int,
        options: CliOptions,
    ): ParsedCliArgument {
        return when (arg) {
            "--project" -> withValue(arg, args, index) { value -> options.copy(projectDir = Path.of(value)) }
            "--config" -> withValue(arg, args, index) { value -> options.copy(configFile = Path.of(value)) }
            "--baseline" -> withValue(arg, args, index) { value -> options.copy(baselineFile = Path.of(value)) }
            "--write-baseline" -> withValue(arg, args, index) { value -> options.copy(writeBaselineFile = Path.of(value)) }
            "--formats" -> withValue(arg, args, index) { value -> options.copy(formats = parseFormats(value)) }
            "--output-dir" -> withValue(arg, args, index) { value -> options.copy(outputDir = Path.of(value)) }
            "--report-locale" -> withValue(arg, args, index) { value -> options.copy(reportLocale = parseReportLocale(value)) }
            "--sarif-category" -> withValue(arg, args, index) { value -> options.copy(sarifCategory = value) }
            "--pr-comment-file" -> withValue(arg, args, index) { value -> options.copy(prCommentFile = Path.of(value)) }
            "--pr-comment-mode" -> withValue(arg, args, index) { value -> options.copy(prCommentMode = parseMarkdownSummaryMode(value)) }
            "--pr-comment-max-items" -> withValue(arg, args, index) { value ->
                options.copy(prCommentMaxItems = parsePositiveInt(arg, value))
            }
            "--pr-comment-overflow" -> withValue(arg, args, index) { value ->
                options.copy(prCommentOverflowStrategy = parseMarkdownOverflowStrategy(value))
            }
            "--pr-comment-sort" -> withValue(arg, args, index) { value ->
                options.copy(prCommentIssueSortStrategy = parseCompactIssueSortStrategy(value))
            }
            "--write-github-step-summary" -> ParsedCliArgument(options.copy(writeGitHubStepSummary = true), index + 1)
            "--emit-github-annotations" -> ParsedCliArgument(options.copy(emitGitHubAnnotations = true), index + 1)
            "--diff-only" -> ParsedCliArgument(options.copy(issueOutputMode = IssueOutputMode.NEW_FIXED), index + 1)
            "--fail-on-error" -> ParsedCliArgument(options.copy(failOnError = true), index + 1)
            "--fail-on-new-error" -> ParsedCliArgument(options.copy(failOnNewError = true), index + 1)
            "--fail-on-unowned-module" -> ParsedCliArgument(options.copy(failOnUnownedModule = true), index + 1)
            "--fail-on-owner-drift" -> ParsedCliArgument(options.copy(failOnOwnerDrift = true), index + 1)
            "--fail-on-owner-drift-statuses" -> withValue(arg, args, index) { value ->
                options.copy(failOnOwnerDriftStatuses = parseOwnerDriftStatuses(value))
            }
            "--help", "-h" -> ParsedCliArgument(options.copy(showHelp = true), index + 1)
            else -> throw IllegalArgumentException("Unknown argument: $arg")
        }
    }

    private fun withValue(
        arg: String,
        args: Array<String>,
        index: Int,
        updater: (String) -> CliOptions,
    ): ParsedCliArgument {
        val value = requireValue(arg, args, index + 1)
        return ParsedCliArgument(
            options = updater(value),
            nextIndex = index + 2,
        )
    }

    private fun parseFormats(value: String): Set<ReportFormat> {
        return splitCsv(value)
            .map(::parseFormat)
            .toSet()
    }

    private fun parseFormat(value: String): ReportFormat {
        return when (value.lowercase()) {
            "terminal" -> ReportFormat.TERMINAL
            "json" -> ReportFormat.JSON
            "html" -> ReportFormat.HTML
            "markdown" -> ReportFormat.MARKDOWN
            "sarif" -> ReportFormat.SARIF
            else -> throw IllegalArgumentException("Unsupported format: $value")
        }
    }

    private fun requireValue(
        arg: String,
        args: Array<String>,
        index: Int,
    ): String {
        return args.getOrNull(index) ?: throw IllegalArgumentException("Missing value for $arg")
    }

    private fun parseMarkdownSummaryMode(value: String): MarkdownSummaryMode {
        return when (normalizeToken(value)) {
            "full" -> MarkdownSummaryMode.FULL
            "compact" -> MarkdownSummaryMode.COMPACT
            else -> throw IllegalArgumentException("Unsupported PR comment mode: $value")
        }
    }

    private fun parseMarkdownOverflowStrategy(value: String): MarkdownOverflowStrategy {
        return when (normalizeToken(value)) {
            "collapse" -> MarkdownOverflowStrategy.COLLAPSE
            "truncate" -> MarkdownOverflowStrategy.TRUNCATE
            else -> throw IllegalArgumentException("Unsupported PR comment overflow strategy: $value")
        }
    }

    private fun parseCompactIssueSortStrategy(value: String): CompactIssueSortStrategy {
        return when (normalizeToken(value)) {
            "default" -> CompactIssueSortStrategy.DEFAULT
            "severity" -> CompactIssueSortStrategy.SEVERITY
            else -> throw IllegalArgumentException("Unsupported PR comment sort strategy: $value")
        }
    }

    private fun parseOwnerDriftStatuses(value: String): Set<OwnerDriftStatus> {
        val tokens = splitCsv(value)
        if (tokens.isEmpty()) {
            throw IllegalArgumentException("Owner drift status list must not be empty.")
        }

        return tokens.mapTo(linkedSetOf()) { token ->
            try {
                OwnerDriftStatus.valueOf(token.uppercase())
            } catch (_: IllegalArgumentException) {
                throw IllegalArgumentException("Unsupported owner drift status: $token")
            }
        }
    }

    private fun parseReportLocale(value: String): ReportLocale {
        return try {
            ReportLocale.parse(value)
        } catch (_: IllegalArgumentException) {
            throw IllegalArgumentException("Unsupported report locale: $value")
        }
    }

    private fun splitCsv(value: String): List<String> {
        return value.split(',')
            .map(::normalizeToken)
            .filter { it.isNotEmpty() }
    }

    private fun normalizeToken(value: String): String {
        return value.trim().lowercase()
    }

    private fun parsePositiveInt(
        arg: String,
        value: String,
    ): Int {
        return value.toIntOrNull()?.takeIf { it > 0 }
            ?: throw IllegalArgumentException("$arg must be a positive integer.")
    }

    private data class ParsedCliArgument(
        val options: CliOptions,
        val nextIndex: Int,
    )
}
