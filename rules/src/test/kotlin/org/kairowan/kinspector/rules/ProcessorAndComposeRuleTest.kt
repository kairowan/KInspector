package org.kairowan.kinspector.rules

import org.kairowan.kinspector.core.AndroidModuleSnapshot
import org.kairowan.kinspector.core.KInspectorConfig
import org.kairowan.kinspector.core.ModuleSnapshot
import org.kairowan.kinspector.core.ProjectSnapshot
import org.kairowan.kinspector.core.RuleContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProcessorAndComposeRuleTest {
    private val context = RuleContext(KInspectorConfig())

    @Test
    fun `kapt and ksp rules flag missing plugins and mixed processing`() {
        val project =
            ProjectSnapshot(
                name = "fixture",
                rootDirectory = "/tmp/fixture",
                modules =
                    listOf(
                        module(
                            path = ":feature:kaptOnly",
                            dependencyBuckets = listOf("implementation", "kapt"),
                        ),
                        module(
                            path = ":feature:kspOnly",
                            dependencyBuckets = listOf("implementation", "ksp"),
                        ),
                        module(
                            path = ":feature:mixed",
                            dependencyBuckets = listOf("implementation", "kapt", "ksp"),
                        ),
                        module(
                            path = ":feature:healthy",
                            pluginIds = listOf("org.jetbrains.kotlin.kapt", "com.google.devtools.ksp"),
                            dependencyBuckets = listOf("implementation", "kapt", "ksp"),
                        ),
                    ),
            )

        val kaptIssues = KaptDependencyWithoutPluginRule().inspect(project, context)
        val kspIssues = KspDependencyWithoutPluginRule().inspect(project, context)
        val mixedIssues = MixedAnnotationProcessingRule().inspect(project, context)

        assertEquals(setOf(":feature:kaptOnly", ":feature:mixed"), kaptIssues.mapNotNull { it.location?.modulePath }.toSet())
        assertEquals(setOf(":feature:kspOnly", ":feature:mixed"), kspIssues.mapNotNull { it.location?.modulePath }.toSet())
        assertEquals(setOf(":feature:mixed", ":feature:healthy"), mixedIssues.mapNotNull { it.location?.modulePath }.toSet())
    }

    @Test
    fun `compose rule flags Android modules that use compose artifacts without enabling compose`() {
        val project =
            ProjectSnapshot(
                name = "fixture",
                rootDirectory = "/tmp/fixture",
                modules =
                    listOf(
                        androidModule(
                            path = ":feature:composeBroken",
                            composeEnabled = false,
                            externalDependencies = listOf("androidx.compose.ui:ui:1.7.0"),
                        ),
                        androidModule(
                            path = ":feature:composeAliasBroken",
                            composeEnabled = false,
                            dependencyAliases = listOf("libs.androidx.compose.ui"),
                        ),
                        androidModule(
                            path = ":feature:composeHealthy",
                            composeEnabled = true,
                            externalDependencies = listOf("androidx.compose.material3:material3:1.3.0"),
                        ),
                    ),
            )

        val issues = ComposeDependenciesWithoutComposeRule().inspect(project, context)

        assertEquals(
            setOf(":feature:composeBroken", ":feature:composeAliasBroken"),
            issues.mapNotNull { it.location?.modulePath }.toSet(),
        )
        assertTrue(issues.none { it.location?.modulePath == ":feature:composeHealthy" })
    }

    private fun module(
        path: String,
        pluginIds: List<String> = emptyList(),
        dependencyBuckets: List<String> = emptyList(),
    ): ModuleSnapshot {
        return ModuleSnapshot(
            path = path,
            name = path.substringAfterLast(':'),
            directory = "/tmp/fixture/${path.trim(':').replace(':', '/')}",
            buildFile = "/tmp/fixture/${path.trim(':').replace(':', '/')}/build.gradle.kts",
            layer = "feature",
            pluginIds = pluginIds,
            dependencyBuckets = dependencyBuckets,
        )
    }

    private fun androidModule(
        path: String,
        composeEnabled: Boolean,
        externalDependencies: List<String> = emptyList(),
        dependencyAliases: List<String> = emptyList(),
    ): ModuleSnapshot {
        return ModuleSnapshot(
            path = path,
            name = path.substringAfterLast(':'),
            directory = "/tmp/fixture/${path.trim(':').replace(':', '/')}",
            buildFile = "/tmp/fixture/${path.trim(':').replace(':', '/')}/build.gradle.kts",
            layer = "feature",
            externalDependencies = externalDependencies,
            dependencyAliases = dependencyAliases,
            android =
                AndroidModuleSnapshot(
                    namespace = "com.example${path.replace(':', '.')}",
                    composeEnabled = composeEnabled,
                ),
        )
    }
}
