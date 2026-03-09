package org.kairowan.kinspector.scanner

import org.kairowan.kinspector.core.KInspectorConfig
import org.kairowan.kinspector.core.ScanRequest
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GradleProjectScannerFixtureTest {
    @Test
    fun `scans android fixture with version catalogs and convention plugins`() {
        val fixture = resourcePath("fixtures/android-catalog")

        val snapshot = GradleProjectScanner().scan(ScanRequest(fixture), KInspectorConfig())

        assertEquals("android-catalog-fixture", snapshot.name)
        assertEquals(1, snapshot.versionCatalogs.size)
        assertEquals(1, snapshot.includedBuilds.size)

        val app = snapshot.modules.single { it.path == ":app" }
        val feature = snapshot.modules.single { it.path == ":feature:feed" }
        val includedBuild = snapshot.includedBuilds.single()

        assertTrue("com.android.application" in app.pluginIds)
        assertTrue("org.jetbrains.kotlin.android" in app.pluginIds)
        assertTrue("com.example.fixture.app" in app.packageNames)
        assertTrue("libs.androidx.core.ktx" in app.dependencyAliases)
        assertTrue("libs.bundles.androidx.ui" in app.dependencyAliases)
        assertTrue("androidx.core:core-ktx:1.13.1" in app.externalDependencies)
        assertTrue("androidx.activity:activity-compose:1.9.0" in app.externalDependencies)

        val android = assertNotNull(app.android)
        assertEquals("com.example.fixture.app", android.namespace)
        assertEquals(35, android.compileSdk)
        assertEquals(24, android.minSdk)
        assertEquals(35, android.targetSdk)
        assertTrue(android.composeEnabled)

        assertTrue("com.company.android.feature" in feature.conventionPlugins)
        assertEquals("build-logic", includedBuild.name)
        assertTrue(includedBuild.precompiledScriptPlugins.any { it.pluginId == "com.company.android.feature" })
    }

    private fun resourcePath(name: String): Path =
        Path.of(requireNotNull(javaClass.getResource("/$name")).toURI())
}
