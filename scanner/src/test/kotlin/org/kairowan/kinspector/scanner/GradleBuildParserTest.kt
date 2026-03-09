package org.kairowan.kinspector.scanner

import kotlin.test.Test
import kotlin.test.assertEquals

class GradleBuildParserTest {
    @Test
    fun `parses dependency buckets including kapt and ksp`() {
        val buildText =
            """
            dependencies {
                implementation("androidx.core:core-ktx:1.13.1")
                kapt(projects.feature.feed)
                ksp(libs.room.compiler)
                testImplementation(kotlin("test"))
            }
            """.trimIndent()

        val buckets = GradleBuildParser.parseDependencyBuckets(buildText)

        assertEquals(
            listOf("implementation", "kapt", "ksp", "testImplementation"),
            buckets,
        )
    }
}
