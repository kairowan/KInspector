package org.kairowan.kinspector.reporter.html

import org.kairowan.kinspector.core.InspectionReport
import org.kairowan.kinspector.core.ReportFormat
import org.kairowan.kinspector.core.ReportLocale
import org.kairowan.kinspector.core.ReportRenderer

/** kariowan: Standalone HTML renderer intended for artifact publishing and human review in CI. */
class HtmlReportRenderer(
    private val locale: ReportLocale = ReportLocale.EN,
) : ReportRenderer {
    override val format: ReportFormat = ReportFormat.HTML

    override fun render(report: InspectionReport): String {
        return buildString {
            appendLine("<!DOCTYPE html>")
            appendLine("<html lang=\"${locale.htmlLang}\">")
            appendLine("<head>")
            appendLine("  <meta charset=\"utf-8\">")
            appendLine("  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
            appendLine("  <title>${HtmlRenderPrimitives.escape(report.toolName)} ${HtmlRenderPrimitives.escape(HtmlReportStrings(locale).inspectionReportSuffix)}</title>")
            appendLine("  <style>")
            appendLine(HtmlRenderPrimitives.css)
            appendLine("  </style>")
            appendLine("</head>")
            appendLine("<body>")
            appendLine("  <main class=\"page\">")
            appendLine(renderLocaleSwitcher())
            ReportLocale.entries.forEach { reportLocale ->
                appendLine(renderLocalizedReport(report, reportLocale))
            }
            appendLine("  </main>")
            appendLine("  <script>")
            appendLine(renderLocaleSwitcherScript())
            appendLine("  </script>")
            appendLine("</body>")
            appendLine("</html>")
        }
    }

    private fun renderLocaleSwitcher(): String {
        return """
            <div class="toolbar">
              <nav class="locale-switcher" aria-label="Report language">
                ${renderLocaleButton(ReportLocale.EN, "English")}
                ${renderLocaleButton(ReportLocale.ZH_CN, "中文")}
              </nav>
            </div>
        """.trimIndent()
    }

    private fun renderLocaleButton(
        reportLocale: ReportLocale,
        label: String,
    ): String {
        val activeClass = if (reportLocale == locale) " is-active" else ""
        return """<button type="button" class="locale-button$activeClass" data-locale-button="${reportLocale.optionValue}">${HtmlRenderPrimitives.escape(label)}</button>"""
    }

    private fun renderLocalizedReport(
        report: InspectionReport,
        reportLocale: ReportLocale,
    ): String {
        val strings = HtmlReportStrings(reportLocale)
        val panels = HtmlReportSections.buildPanels(report, strings)
        val activeClass = if (reportLocale == locale) " is-active" else ""
        return buildString {
            appendLine("""<section class="report-locale$activeClass" data-report-locale="${reportLocale.optionValue}">""")
            appendLine(renderHero(report, strings))
            appendLine(renderSummaryGrid(report, strings))
            panels.forEach { panel ->
                appendLine(HtmlRenderPrimitives.renderPanel(panel))
            }
            appendLine("</section>")
        }
    }

    private fun renderHero(
        report: InspectionReport,
        strings: HtmlReportStrings,
    ): String {
        return """
            <header class="hero">
              <p class="eyebrow">${HtmlRenderPrimitives.escape(report.toolName)}</p>
              <h1>${HtmlRenderPrimitives.escape(report.projectName)} ${HtmlRenderPrimitives.escape(strings.inspectionReportSuffix)}</h1>
              <p class="muted">${HtmlRenderPrimitives.escape(strings.generatedAtPrefix)} ${HtmlRenderPrimitives.escape(report.generatedAt)} ${HtmlRenderPrimitives.escape(strings.generatedAtConnector)} ${HtmlRenderPrimitives.escape(report.projectRoot)}</p>
            </header>
        """.trimIndent()
    }

    private fun renderSummaryGrid(
        report: InspectionReport,
        strings: HtmlReportStrings,
    ): String {
        val cards = HtmlReportSections.summaryMetrics(report, strings).joinToString("\n") { metric ->
            HtmlRenderPrimitives.summaryCard(metric.label, metric.value.toString(), metric.tone)
        }
        return """
            <section class="summary-grid">
            $cards
            </section>
        """.trimIndent()
    }

    private fun renderLocaleSwitcherScript(): String {
        return """
            (() => {
              const root = document.documentElement;
              const buttons = Array.from(document.querySelectorAll("[data-locale-button]"));
              const sections = Array.from(document.querySelectorAll("[data-report-locale]"));
              const storageKey = "kinspector-report-locale";
              const defaultLocale = "${locale.optionValue}";
              const supported = new Set(["en", "zh-cn"]);

              const normalize = (value) => (value || "").toLowerCase();

              const applyLocale = (value) => {
                const locale = supported.has(normalize(value)) ? normalize(value) : defaultLocale;
                root.lang = locale === "zh-cn" ? "zh-CN" : "en";
                sections.forEach((section) => {
                  section.classList.toggle("is-active", section.dataset.reportLocale === locale);
                });
                buttons.forEach((button) => {
                  button.classList.toggle("is-active", button.dataset.localeButton === locale);
                });
                try {
                  window.localStorage.setItem(storageKey, locale);
                } catch (_error) {
                  // kariowan: LocalStorage is optional; reports still need to switch correctly in locked-down CI viewers.
                }
              };

              buttons.forEach((button) => {
                button.addEventListener("click", () => applyLocale(button.dataset.localeButton));
              });

              let initialLocale = defaultLocale;
              try {
                initialLocale = window.localStorage.getItem(storageKey) || defaultLocale;
              } catch (_error) {
                initialLocale = defaultLocale;
              }
              applyLocale(initialLocale);
            })();
        """.trimIndent()
    }
}
