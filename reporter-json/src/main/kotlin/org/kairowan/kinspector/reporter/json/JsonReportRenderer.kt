package org.kairowan.kinspector.reporter.json

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.kairowan.kinspector.core.InspectionReport
import org.kairowan.kinspector.core.ReportFormat
import org.kairowan.kinspector.core.ReportRenderer

/** kariowan: JSON renderer used for machine-readable artifacts, baselines, and post-processing. */
class JsonReportRenderer(
    prettyPrint: Boolean = true,
) : ReportRenderer {
    override val format: ReportFormat = ReportFormat.JSON

    private val json =
        Json {
            this.prettyPrint = prettyPrint
            encodeDefaults = true
        }

    override fun render(report: InspectionReport): String {
        return json.encodeToString(report)
    }
}
