package org.kairowan.kinspector.core

import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

/** kariowan: Deferred artifact requests keep renderer selection in hosts while centralizing file output mechanics. */
data class StructuredArtifactRequest(
    val format: ReportFormat,
    val fileName: String,
    val content: () -> String,
)

/** kariowan: Generic text artifacts cover baseline files and PR comments that do not follow outputDir conventions. */
data class TextArtifact(
    val path: Path,
    val content: String,
)

/** kariowan: File output is centralized so CLI and Gradle plugin cannot drift on directory creation or naming semantics. */
object ArtifactOutputWriter {
    fun writeStructured(
        outputDir: Path,
        selectedFormats: Set<ReportFormat>,
        requests: List<StructuredArtifactRequest>,
    ): List<Path> {
        val selectedRequests = requests.filter { it.format in selectedFormats }
        if (selectedRequests.isEmpty()) return emptyList()

        outputDir.createDirectories()
        return selectedRequests.map { request ->
            write(TextArtifact(outputDir.resolve(request.fileName), request.content()))
        }
    }

    fun write(artifact: TextArtifact): Path {
        artifact.path.parent?.createDirectories()
        artifact.path.writeText(artifact.content)
        return artifact.path
    }
}
