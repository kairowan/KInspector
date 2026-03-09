package org.kairowan.kinspector.core

import java.nio.file.Files
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GitHubStepSummaryWriterTest {
    @Test
    fun `appends markdown when GITHUB_STEP_SUMMARY is configured`() {
        val tempFile = Files.createTempFile("kinspector-step-summary", ".md")

        val writtenPath =
            GitHubStepSummaryWriter.append(
                markdown = "# Summary\n\nbody",
                environment = mapOf("GITHUB_STEP_SUMMARY" to tempFile.toString()),
            )

        assertEquals(tempFile.toAbsolutePath().normalize(), writtenPath)
        val content = tempFile.readText()
        assertTrue(content.contains("# Summary"))
        assertTrue(content.contains("body"))
    }

    @Test
    fun `returns null when GITHUB_STEP_SUMMARY is absent`() {
        assertNull(GitHubStepSummaryWriter.append("body", emptyMap()))
    }
}
