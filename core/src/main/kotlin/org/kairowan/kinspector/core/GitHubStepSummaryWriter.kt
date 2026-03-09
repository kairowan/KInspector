package org.kairowan.kinspector.core

import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.createDirectories

/** kariowan: Appends Markdown to the GitHub Actions step summary file when the environment exposes it. */
object GitHubStepSummaryWriter {
    fun append(
        markdown: String,
        environment: Map<String, String> = System.getenv(),
    ): Path? {
        val summaryPath = environment["GITHUB_STEP_SUMMARY"]?.trim().orEmpty()
        if (summaryPath.isBlank()) return null

        val path = Path.of(summaryPath).toAbsolutePath().normalize()
        path.parent?.createDirectories()
        path.appendText(
            buildString {
                append(markdown.trimEnd())
                appendLine()
                appendLine()
            },
        )
        return path
    }
}
