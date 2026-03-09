package org.kairowan.kinspector.gradle

import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.appendText
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.streams.asSequence
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class KInspectorPluginTest {
    @Test
    fun `kInspect generates reports for fixture project`() {
        withFixtureProject("fixtures/testkit-sample") { projectDir ->
            val result = gradleRunner(projectDir, "kInspect", "--stacktrace").build()

            assertEquals(TaskOutcome.SUCCESS, result.task(":kInspect")?.outcome)
            assertTrue(projectDir.resolve("build/reports/kinspector/kinspector-report.json").exists())
            assertTrue(projectDir.resolve("build/reports/kinspector/kinspector-report.html").exists())
            assertTrue(projectDir.resolve("build/reports/kinspector/kinspector-report.md").exists())
            assertTrue(projectDir.resolve("build/reports/kinspector/kinspector-report.sarif").exists())
            assertTrue(
                projectDir.resolve("build/reports/kinspector/kinspector-report.sarif").readText().contains("\"id\": \"kinspector/testkit-sample\""),
            )
        }
    }

    @Test
    fun `kInspect can use baseline and fail on new error`() {
        withFixtureProject("fixtures/testkit-sample") { projectDir ->
            val buildFile = projectDir.resolve("build.gradle.kts")
            projectDir.resolve("kinspector.yaml").writeText(
                """
                rules:
                  kotlin.coroutines.antipattern:
                    severity: ERROR
                """.trimIndent(),
            )
            buildFile.appendText(
                """

                kInspector {
                    configFile.set(layout.projectDirectory.file("kinspector.yaml"))
                    writeBaselineFile.set(layout.projectDirectory.file("baseline.json"))
                }
                """.trimIndent(),
            )

            gradleRunner(projectDir, "kInspect", "--stacktrace").build()
            assertTrue(projectDir.resolve("baseline.json").exists())

            projectDir.resolve("domain/src/main/kotlin/com/example/testkit/domain/NewViolation.kt").apply {
                parent.createDirectories()
                writeText(
                    """
                    package com.example.testkit.domain

                    import kotlinx.coroutines.GlobalScope
                    import kotlinx.coroutines.launch

                    object NewViolation {
                        fun trigger() {
                            GlobalScope.launch {
                                println("new")
                            }
                        }
                    }
                    """.trimIndent(),
                )
            }

            buildFile.writeText(
                buildFile.readText().replace(
                    "kInspector {",
                    """
                    kInspector {
                        baselineFile.set(layout.projectDirectory.file("baseline.json"))
                        failOnNewError.set(true)
                    """.trimIndent(),
                ),
            )

            val result = gradleRunner(projectDir, "kInspect", "--stacktrace").buildAndFail()
            assertTrue(result.output.contains("new error issues compared to the baseline"))
        }
    }

    @Test
    fun `kInspect supports diff-only output with sarif`() {
        withFixtureProject("fixtures/testkit-sample") { projectDir ->
            val buildFile = projectDir.resolve("build.gradle.kts")

            buildFile.appendText(
                """

                kInspector {
                    writeBaselineFile.set(layout.projectDirectory.file("baseline.json"))
                }
                """.trimIndent(),
            )
            gradleRunner(projectDir, "kInspect", "--stacktrace").build()

            projectDir.resolve("domain/src/main/kotlin/com/example/testkit/domain/NewViolation.kt").apply {
                parent.createDirectories()
                writeText(
                    """
                    package com.example.testkit.domain

                    import kotlinx.coroutines.GlobalScope
                    import kotlinx.coroutines.launch

                    object NewViolation {
                        fun trigger() {
                            GlobalScope.launch {
                                println("new")
                            }
                        }
                    }
                    """.trimIndent(),
                )
            }

            buildFile.writeText(
                buildFile.readText().replace(
                    "kInspector {",
                    """
                    kInspector {
                        baselineFile.set(layout.projectDirectory.file("baseline.json"))
                        diffOnly.set(true)
                    """.trimIndent(),
                ),
            )

            val result = gradleRunner(projectDir, "kInspect", "--stacktrace").build()
            val reportJson = projectDir.resolve("build/reports/kinspector/kinspector-report.json").readText()
            val reportSarif = projectDir.resolve("build/reports/kinspector/kinspector-report.sarif").readText()

            assertTrue(result.output.contains("issues=1"), result.output)
            assertTrue(reportJson.contains("\"diffStatus\": \"NEW\""), reportJson)
            assertTrue(!reportJson.contains("\"diffStatus\": \"UNCHANGED\""), reportJson)
            assertTrue(reportSarif.contains("\"baselineState\": \"new\""), reportSarif)
        }
    }

    @Test
    fun `kInspect can fail on unowned modules when ownership mode is configured`() {
        withFixtureProject("fixtures/testkit-sample") { projectDir ->
            projectDir.resolve("kinspector.yaml").writeText(
                """
                architecture:
                  moduleOwners:
                    :app: shell
                  packageOwners:
                    com.example.testkit.domain: domain
                  ownerAllowlist:
                    shell:
                      - domain
                """.trimIndent(),
            )

            val buildFile = projectDir.resolve("build.gradle.kts")
            buildFile.appendText(
                """

                kInspector {
                    configFile.set(layout.projectDirectory.file("kinspector.yaml"))
                    failOnUnownedModule.set(true)
                }
                """.trimIndent(),
            )

            val result = gradleRunner(projectDir, "kInspect", "--stacktrace").buildAndFail()
            assertTrue(result.output.contains("unowned module"), result.output)
        }
    }

    @Test
    fun `kInspect can write GitHub step summary markdown`() {
        withFixtureProject("fixtures/testkit-sample") { projectDir ->
            val summaryFile = Files.createTempFile("kinspector-step-summary", ".md")
            val buildFile = projectDir.resolve("build.gradle.kts")
            buildFile.appendText(
                """

                kInspector {
                    writeGitHubStepSummary.set(true)
                }
                """.trimIndent(),
            )

            gradleRunner(projectDir, "kInspect", "--stacktrace")
                .withEnvironment(mapOf("GITHUB_STEP_SUMMARY" to summaryFile.toString()))
                .build()

            val summary = summaryFile.readText()
            assertTrue(summary.contains("# KInspector PR Summary"), summary)
            assertTrue(summary.contains("## Issues"), summary)
        }
    }

    @Test
    fun `kInspect can write PR comment markdown and emit annotations`() {
        withFixtureProject("fixtures/testkit-sample") { projectDir ->
            val buildFile = projectDir.resolve("build.gradle.kts")
            projectDir.resolve("kinspector-baseline.yaml").writeText(
                """
                architecture:
                  moduleOwners:
                    :app: shell
                  packageOwners:
                    com.example.testkit.domain: domain
                    com.example.testkit.feature: feature
                """.trimIndent(),
            )
            projectDir.resolve("kinspector-current.yaml").writeText(
                """
                architecture:
                  moduleOwners:
                    :app: shell
                """.trimIndent(),
            )

            buildFile.appendText(
                """

                kInspector {
                    configFile.set(layout.projectDirectory.file("kinspector-baseline.yaml"))
                    writeBaselineFile.set(layout.projectDirectory.file("baseline.json"))
                }
                """.trimIndent(),
            )

            gradleRunner(projectDir, "kInspect", "--stacktrace").build()

            buildFile.writeText(buildScriptWithOptions(currentConfig = "kinspector-current.yaml", baselineFile = "baseline.json") + """

kInspector {
    diffOnly.set(true)
    prCommentFile.set(layout.buildDirectory.file("reports/kinspector/pr-comment.md"))
    prCommentMode.set("compact")
    prCommentMaxItems.set(1)
    prCommentOverflowStrategy.set("truncate")
    emitGitHubAnnotations.set(true)
}
            """.trimIndent())

            val result = gradleRunner(projectDir, "kInspect", "--stacktrace").build()
            val comment = projectDir.resolve("build/reports/kinspector/pr-comment.md").readText()

            assertTrue(comment.contains("# KInspector PR Summary"), comment)
            assertTrue(comment.contains("## Owner Drift Summary"), comment)
            assertTrue(!comment.contains("## Owner Coverage"), comment)
            assertTrue(comment.contains("_Truncated."), comment)
            assertTrue(result.output.contains("::warning"), result.output)
            assertTrue(result.output.contains("KInspector owner coverage"), result.output)
        }
    }

    @Test
    fun `kInspect can fail on actionable owner drift`() {
        withFixtureProject("fixtures/testkit-sample") { projectDir ->
            val buildFile = projectDir.resolve("build.gradle.kts")
            projectDir.resolve("kinspector-baseline.yaml").writeText(
                """
                architecture:
                  moduleOwners:
                    :app: shell
                  packageOwners:
                    com.example.testkit.domain: domain
                    com.example.testkit.feature: feature
                """.trimIndent(),
            )
            projectDir.resolve("kinspector-current.yaml").writeText(
                """
                architecture:
                  moduleOwners:
                    :app: shell
                """.trimIndent(),
            )

            buildFile.appendText(
                """

                kInspector {
                    configFile.set(layout.projectDirectory.file("kinspector-baseline.yaml"))
                    writeBaselineFile.set(layout.projectDirectory.file("baseline.json"))
                }
                """.trimIndent(),
            )

            gradleRunner(projectDir, "kInspect", "--stacktrace").build()

            buildFile.writeText(buildScriptWithOptions(currentConfig = "kinspector-current.yaml", baselineFile = "baseline.json") + """

kInspector {
    failOnOwnerDriftStatuses.set(listOf("BECAME_UNOWNED"))
}
            """.trimIndent())

            val result = gradleRunner(projectDir, "kInspect", "--stacktrace").buildAndFail()
            assertTrue(result.output.contains("owner drift change(s) matching BECAME_UNOWNED"), result.output)
            assertTrue(result.output.contains("BECAME_UNOWNED"), result.output)
        }
    }

    @Test
    fun `kInspect ignores non-matching owner drift statuses`() {
        withFixtureProject("fixtures/testkit-sample") { projectDir ->
            val buildFile = projectDir.resolve("build.gradle.kts")
            projectDir.resolve("kinspector-baseline.yaml").writeText(
                """
                architecture:
                  moduleOwners:
                    :app: shell
                  packageOwners:
                    com.example.testkit.domain: domain
                    com.example.testkit.feature: feature
                """.trimIndent(),
            )
            projectDir.resolve("kinspector-current.yaml").writeText(
                """
                architecture:
                  moduleOwners:
                    :app: shell
                """.trimIndent(),
            )

            buildFile.appendText(
                """

                kInspector {
                    configFile.set(layout.projectDirectory.file("kinspector-baseline.yaml"))
                    writeBaselineFile.set(layout.projectDirectory.file("baseline.json"))
                }
                """.trimIndent(),
            )

            gradleRunner(projectDir, "kInspect", "--stacktrace").build()

            buildFile.writeText(buildScriptWithOptions(currentConfig = "kinspector-current.yaml", baselineFile = "baseline.json") + """

kInspector {
    failOnOwnerDriftStatuses.set(listOf("OWNER_CHANGED"))
}
            """.trimIndent())

            val result = gradleRunner(projectDir, "kInspect", "--stacktrace").build()
            assertTrue(result.output.contains("owner-drift :: changed=0"), result.output)
        }
    }

    @Test
    fun `kInspect can use config-defined gate and compact comment settings`() {
        withFixtureProject("fixtures/testkit-sample") { projectDir ->
            val buildFile = projectDir.resolve("build.gradle.kts")
            projectDir.resolve("kinspector-baseline.yaml").writeText(
                """
                architecture:
                  moduleOwners:
                    :app: shell
                  packageOwners:
                    com.example.testkit.domain: domain
                    com.example.testkit.feature: feature
                """.trimIndent(),
            )
            projectDir.resolve("kinspector-current.yaml").writeText(
                """
                architecture:
                  moduleOwners:
                    :app: shell
                gates:
                  failOnOwnerDriftStatuses:
                    - became_unowned
                reporting:
                  prComment:
                    mode: compact
                    maxItems: 1
                    overflowStrategy: truncate
                    issueSortStrategy: severity
                """.trimIndent(),
            )

            buildFile.appendText(
                """

                kInspector {
                    configFile.set(layout.projectDirectory.file("kinspector-baseline.yaml"))
                    writeBaselineFile.set(layout.projectDirectory.file("baseline.json"))
                }
                """.trimIndent(),
            )

            gradleRunner(projectDir, "kInspect", "--stacktrace").build()

            buildFile.writeText(buildScriptWithOptions(currentConfig = "kinspector-current.yaml", baselineFile = "baseline.json") + """

kInspector {
    prCommentFile.set(layout.buildDirectory.file("reports/kinspector/pr-comment.md"))
}
            """.trimIndent())

            val result = gradleRunner(projectDir, "kInspect", "--stacktrace").buildAndFail()
            val comment = projectDir.resolve("build/reports/kinspector/pr-comment.md").readText()

            assertTrue(result.output.contains("BECAME_UNOWNED"), result.output)
            assertTrue(comment.contains("## Owner Drift Summary"), comment)
            assertTrue(comment.contains("_Truncated."), comment)
            assertTrue(!comment.contains("## Owner Coverage"), comment)
        }
    }

    private fun gradleRunner(
        projectDir: Path,
        vararg arguments: String,
    ): GradleRunner {
        return GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withArguments(arguments.toList())
            .withPluginClasspath()
            .forwardOutput()
    }

    @OptIn(ExperimentalPathApi::class)
    private fun withFixtureProject(
        fixturePath: String,
        block: (Path) -> Unit,
    ) {
        val tempDir = Files.createTempDirectory("kinspector-plugin-test")
        try {
            copyResourceDirectory(fixturePath, tempDir)
            block(tempDir)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun copyResourceDirectory(
        resourcePath: String,
        targetDir: Path,
    ) {
        val sourceDir = Path.of(requireNotNull(javaClass.getResource("/$resourcePath")).toURI())
        Files.walk(sourceDir).use { paths ->
            paths.asSequence().forEach { source ->
                val relative = sourceDir.relativize(source)
                val target = targetDir.resolve(relative.invariantSeparatorsPathString)
                if (Files.isDirectory(source)) {
                    Files.createDirectories(target)
                } else {
                    Files.createDirectories(target.parent)
                    Files.copy(source, target)
                }
            }
        }
    }

    private fun buildScriptWithOptions(
        currentConfig: String,
        baselineFile: String,
    ): String {
        return """
plugins {
    id("io.github.kariowan.kinspector")
}

kInspector {
    formats.set(listOf("terminal", "json", "html", "markdown", "sarif"))
    outputDir.set(layout.buildDirectory.dir("reports/kinspector"))
    sarifCategory.set("testkit-sample")
    configFile.set(layout.projectDirectory.file("$currentConfig"))
    baselineFile.set(layout.projectDirectory.file("$baselineFile"))
}
        """.trimIndent()
    }
}
