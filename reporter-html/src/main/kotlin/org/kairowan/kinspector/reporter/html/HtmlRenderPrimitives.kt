package org.kairowan.kinspector.reporter.html

/** kariowan: Small HTML primitives stay centralized so every section shares the same escaping and table semantics. */
internal data class HtmlSummaryMetric(
    val label: String,
    val value: Any,
    val tone: String = "neutral",
)

internal data class HtmlPanel(
    val title: String,
    val body: String,
)

internal object HtmlRenderPrimitives {
    val css =
        """
        :root {
          color-scheme: light;
          --bg: #f5f7fb;
          --panel: #ffffff;
          --text: #1f2937;
          --muted: #6b7280;
          --line: #d8dee9;
          --error: #b42318;
          --warning: #b54708;
          --info: #175cd3;
        }
        * { box-sizing: border-box; }
        body {
          margin: 0;
          font-family: "IBM Plex Sans", "Segoe UI", sans-serif;
          color: var(--text);
          background:
            radial-gradient(circle at top left, rgba(23, 92, 211, 0.08), transparent 34%),
            radial-gradient(circle at top right, rgba(180, 71, 8, 0.08), transparent 28%),
            var(--bg);
        }
        .page { max-width: 1240px; margin: 0 auto; padding: 32px 24px 48px; }
        .hero { margin-bottom: 24px; }
        .eyebrow { margin: 0 0 8px; text-transform: uppercase; letter-spacing: 0.08em; color: var(--info); font-size: 12px; }
        h1, h2 { margin: 0 0 12px; }
        .muted { color: var(--muted); }
        .toolbar {
          display: flex;
          justify-content: flex-end;
          margin-bottom: 20px;
        }
        .locale-switcher {
          display: inline-flex;
          gap: 6px;
          padding: 6px;
          border: 1px solid rgba(31, 41, 55, 0.08);
          border-radius: 999px;
          background: var(--panel);
          box-shadow: 0 10px 40px rgba(15, 23, 42, 0.06);
        }
        .locale-button {
          border: 0;
          border-radius: 999px;
          padding: 8px 14px;
          background: transparent;
          color: var(--muted);
          font: inherit;
          font-weight: 600;
          cursor: pointer;
        }
        .locale-button.is-active {
          background: rgba(23, 92, 211, 0.12);
          color: var(--info);
        }
        .report-locale {
          display: none;
        }
        .report-locale.is-active {
          display: block;
        }
        .summary-grid {
          display: grid;
          grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
          gap: 12px;
          margin-bottom: 24px;
        }
        .summary-card, .panel {
          background: var(--panel);
          border: 1px solid rgba(31, 41, 55, 0.08);
          border-radius: 16px;
          box-shadow: 0 10px 40px rgba(15, 23, 42, 0.06);
        }
        .summary-card { padding: 18px; }
        .summary-card.error { border-color: rgba(180, 35, 24, 0.24); }
        .summary-card.warning { border-color: rgba(181, 71, 8, 0.24); }
        .summary-card.info { border-color: rgba(23, 92, 211, 0.24); }
        .summary-card.success { border-color: rgba(2, 122, 72, 0.24); }
        .summary-label { margin: 0 0 8px; font-size: 13px; color: var(--muted); }
        .summary-value { margin: 0; font-size: 28px; font-weight: 700; }
        .panel { padding: 20px; margin-bottom: 20px; overflow: hidden; }
        .table { width: 100%; border-collapse: collapse; font-size: 14px; }
        .table th, .table td { padding: 12px 10px; text-align: left; border-bottom: 1px solid var(--line); vertical-align: top; }
        .table th { font-size: 12px; text-transform: uppercase; letter-spacing: 0.04em; color: var(--muted); }
        .badge {
          display: inline-flex;
          align-items: center;
          padding: 4px 8px;
          border-radius: 999px;
          font-size: 12px;
          font-weight: 700;
          background: rgba(15, 23, 42, 0.06);
        }
        .badge.error { color: var(--error); background: rgba(180, 35, 24, 0.12); }
        .badge.warning { color: var(--warning); background: rgba(181, 71, 8, 0.12); }
        .badge.info { color: var(--info); background: rgba(23, 92, 211, 0.12); }
        .badge.new { color: var(--error); background: rgba(180, 35, 24, 0.12); }
        .badge.unchanged { color: var(--info); background: rgba(23, 92, 211, 0.12); }
        .badge.fixed { color: #027a48; background: rgba(2, 122, 72, 0.12); }
        .badge.neutral { color: var(--muted); background: rgba(15, 23, 42, 0.06); }
        .empty { margin: 0; padding: 16px 0; color: var(--muted); }
        @media (max-width: 720px) {
          .page { padding: 20px 14px 32px; }
          .panel { padding: 16px; overflow-x: auto; }
        }
        """.trimIndent()

    fun renderPanel(panel: HtmlPanel): String {
        return """
            <section class="panel">
              <h2>${escape(panel.title)}</h2>
              ${panel.body}
            </section>
        """.trimIndent()
    }

    fun renderTable(
        headers: List<String>,
        rows: List<List<String>>,
    ): String {
        return buildString {
            appendLine("""<table class="table">""")
            appendLine("<thead><tr>${headers.joinToString("") { "<th>${escape(it)}</th>" }}</tr></thead>")
            appendLine("<tbody>")
            rows.forEach { row ->
                appendLine("<tr>${row.joinToString("") { "<td>$it</td>" }}</tr>")
            }
            appendLine("</tbody>")
            appendLine("</table>")
        }
    }

    fun renderMetricTable(
        headers: List<String>,
        metrics: List<Pair<String, Int>>,
    ): String {
        return renderTable(
            headers = headers,
            rows = metrics.map { (label, value) -> listOf(escape(label), value.toString()) },
        )
    }

    fun badge(label: String, tone: String): String {
        return """<span class="badge $tone">${escape(label)}</span>"""
    }

    fun summaryCard(
        label: String,
        value: String,
        tone: String = "neutral",
    ): String {
        return """
            <article class="summary-card $tone">
              <p class="summary-label">${escape(label)}</p>
              <p class="summary-value">${escape(value)}</p>
            </article>
        """.trimIndent()
    }

    fun emptyMessage(message: String): String {
        return """<p class="empty">${escape(message)}</p>"""
    }

    fun escape(value: String): String {
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
    }
}
