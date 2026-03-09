package org.kairowan.kinspector.rules

import org.kairowan.kinspector.core.KInspectorConfig
import org.kairowan.kinspector.core.ModuleSnapshot
import org.kairowan.kinspector.core.ProjectSnapshot
import org.kairowan.kinspector.core.RuleContext
import org.kairowan.kinspector.core.SourceFileRef
import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.div
import kotlin.io.path.fileSize
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CoroutineAntiPatternRuleTest {
    @Test
    fun `detects coroutine anti-patterns from Kotlin PSI and skips comments and strings`() {
        val content =
            """
            package com.example.sample

            import kotlinx.coroutines.GlobalScope
            import kotlinx.coroutines.launch
            import kotlinx.coroutines.runBlocking

            object Sample {
                fun bad(flow: Any) {
                    GlobalScope.launch { println("bad") }
                    flow.launchIn(GlobalScope)
                    runBlocking { println("blocking") }
                    val literal = "GlobalScope.launch { ignored }"
                    // runBlocking { ignored }
                }
            }
            """.trimIndent()

        val issues = inspect(relativePath = "app/src/main/kotlin/com/example/sample/Sample.kt", content = content)
        val titles = issues.map { it.title }.toSet()

        assertEquals(3, issues.size)
        assertEquals(
            setOf(
                "GlobalScope usage",
                "Flow launched in GlobalScope",
                "runBlocking in production source",
            ),
            titles,
        )
    }

    @Test
    fun `ignores test sources by default`() {
        val issues =
            inspect(
                relativePath = "app/src/test/kotlin/com/example/sample/SampleTest.kt",
                content = "fun sample() { runBlocking { println(\"ok\") } }",
            )

        assertTrue(issues.isEmpty())
    }

    private fun inspect(
        relativePath: String,
        content: String,
    ) = CoroutineAntiPatternRule().inspect(
        project = projectSnapshot(relativePath, content),
        context = RuleContext(KInspectorConfig()),
    )

    private fun projectSnapshot(
        relativePath: String,
        content: String,
    ): ProjectSnapshot {
        val root = createTempDirectory("kinspector-coroutines")
        val sourcePath = root / relativePath
        sourcePath.parent.createDirectories()
        sourcePath.writeText(content)

        val sourceFile =
            SourceFileRef(
                path = sourcePath.toString(),
                relativePath = "/" + root.relativize(sourcePath).invariantSeparatorsPathString,
                sizeBytes = sourcePath.fileSize(),
            )

        return ProjectSnapshot(
            name = "fixture",
            rootDirectory = root.toString(),
            modules =
                listOf(
                    ModuleSnapshot(
                        path = ":app",
                        name = "app",
                        directory = root.toString(),
                        layer = "app",
                        kotlinSourceFiles = listOf(sourceFile),
                    ),
                ),
        )
    }
}
