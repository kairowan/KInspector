package org.kairowan.kinspector.rules

import org.kairowan.kinspector.core.AndroidModuleSnapshot
import org.kairowan.kinspector.core.KInspectorConfig
import org.kairowan.kinspector.core.ModuleSnapshot
import org.kairowan.kinspector.core.ProjectSnapshot
import org.kairowan.kinspector.core.RuleContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AndroidSdkConsistencyRuleTest {
    private val context = RuleContext(KInspectorConfig())

    @Test
    fun `compileSdk minSdk and targetSdk consistency rules flag only divergent Android modules`() {
        val project =
            ProjectSnapshot(
                name = "fixture",
                rootDirectory = "/tmp/fixture",
                modules =
                    listOf(
                        androidModule(path = ":app", compileSdk = 35, minSdk = 24, targetSdk = 35),
                        androidModule(path = ":feature:alpha", compileSdk = 34, minSdk = 21, targetSdk = 34),
                        androidModule(path = ":feature:beta", compileSdk = 35, minSdk = 24, targetSdk = null),
                        ModuleSnapshot(path = ":core:common", name = "common", directory = "/tmp/fixture/core/common", buildFile = "/tmp/fixture/core/common/build.gradle.kts", layer = "core"),
                    ),
            )

        val compileIssues = AndroidCompileSdkConsistencyRule().inspect(project, context)
        val minIssues = AndroidMinSdkConsistencyRule().inspect(project, context)
        val targetIssues = AndroidTargetSdkConsistencyRule().inspect(project, context)

        assertEquals(listOf(":feature:alpha"), compileIssues.mapNotNull { it.location?.modulePath })
        assertEquals(listOf(":feature:alpha"), minIssues.mapNotNull { it.location?.modulePath })
        assertEquals(listOf(":feature:alpha"), targetIssues.mapNotNull { it.location?.modulePath })
        assertTrue(targetIssues.single().description.contains("targetSdk 34"))
    }

    @Test
    fun `android sdk consistency rules stay quiet when there is no competing declared value`() {
        val project =
            ProjectSnapshot(
                name = "fixture",
                rootDirectory = "/tmp/fixture",
                modules =
                    listOf(
                        androidModule(path = ":app", compileSdk = 35, minSdk = 24, targetSdk = 35),
                        androidModule(path = ":feature:alpha", compileSdk = 35, minSdk = 24, targetSdk = null),
                    ),
            )

        assertTrue(AndroidCompileSdkConsistencyRule().inspect(project, context).isEmpty())
        assertTrue(AndroidMinSdkConsistencyRule().inspect(project, context).isEmpty())
        assertTrue(AndroidTargetSdkConsistencyRule().inspect(project, context).isEmpty())
    }

    private fun androidModule(
        path: String,
        compileSdk: Int?,
        minSdk: Int?,
        targetSdk: Int?,
    ): ModuleSnapshot {
        return ModuleSnapshot(
            path = path,
            name = path.substringAfterLast(':'),
            directory = "/tmp/fixture/${path.trim(':').replace(':', '/')}",
            buildFile = "/tmp/fixture/${path.trim(':').replace(':', '/')}/build.gradle.kts",
            layer = "feature",
            android =
                AndroidModuleSnapshot(
                    namespace = "com.example${path.replace(':', '.')}",
                    compileSdk = compileSdk,
                    minSdk = minSdk,
                    targetSdk = targetSdk,
                ),
        )
    }
}
