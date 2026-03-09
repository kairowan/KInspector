package org.kairowan.kinspector.core

import java.nio.file.Path

/** kariowan: Shared markdown payloads prevent CLI and Gradle task from carrying duplicate ad-hoc wrappers. */
data class SupplementalMarkdownOutputs(
    val reportMarkdown: String? = null,
    val prCommentMarkdown: String? = null,
)

/** kariowan: Host integrations differ in logging, not in the rules for optional markdown and GitHub outputs. */
object SupplementalOutputCoordinator {
    fun needsSharedMarkdown(
        selectedFormats: Set<ReportFormat>,
        writeGitHubStepSummary: Boolean,
        hasPrCommentFile: Boolean,
    ): Boolean {
        return ReportFormat.MARKDOWN in selectedFormats || writeGitHubStepSummary || hasPrCommentFile
    }

    fun renderMarkdownOutputs(
        shouldRenderReportMarkdown: Boolean,
        shouldRenderPrCommentMarkdown: Boolean,
        reportMarkdownRenderer: () -> String,
        prCommentMarkdownRenderer: () -> String,
    ): SupplementalMarkdownOutputs {
        return SupplementalMarkdownOutputs(
            reportMarkdown = reportMarkdownRenderer.takeIf { shouldRenderReportMarkdown }?.invoke(),
            prCommentMarkdown = prCommentMarkdownRenderer.takeIf { shouldRenderPrCommentMarkdown }?.invoke(),
        )
    }

    fun emitGitHubAnnotations(
        enabled: Boolean,
        annotationRenderer: () -> String,
        emit: (String) -> Unit,
    ) {
        if (!enabled) return

        val annotations = annotationRenderer()
        if (annotations.isBlank()) return
        emit(annotations)
    }

    fun writeGitHubStepSummary(
        enabled: Boolean,
        reportMarkdown: String?,
        onWritten: (Path) -> Unit,
        onSkipped: () -> Unit,
    ) {
        if (!enabled) return

        val summaryPath = GitHubStepSummaryWriter.append(requireNotNull(reportMarkdown))
        if (summaryPath != null) {
            onWritten(summaryPath)
            return
        }

        onSkipped()
    }
}
