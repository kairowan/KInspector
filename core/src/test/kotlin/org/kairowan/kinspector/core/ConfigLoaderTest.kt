package org.kairowan.kinspector.core

import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ConfigLoaderTest {
    @Test
    fun `loads yaml config and normalizes severity`() {
        val path = resourcePath("config/valid-config.yaml")

        val config = KInspectorConfigLoader.load(path)

        assertEquals(Severity.ERROR, config.rules.getValue("architecture.boundary").severity)
        assertEquals("false", config.rules.getValue("kotlin.coroutines.antipattern").params.getValue("allowTestScopes"))
        assertEquals("domain", config.architecture.allowedDependencies.getValue("feature").first())
        assertEquals("shell", config.architecture.moduleOwners.getValue(":app"))
        assertEquals("feature-team", config.architecture.packageOwners.getValue("com.example.feature"))
        assertEquals(":feature:feed", config.architecture.moduleAllowlist.getValue(":app").single())
        assertEquals("feature-team", config.architecture.ownerAllowlist.getValue("shell").single())
        assertEquals("shell-boundary", config.architecture.dependencyRules.single().name)
        assertEquals(":app", config.architecture.dependencyRules.single().from.modules.single())
        assertEquals("feature-team", config.architecture.dependencyRules.single().allow?.owners?.first())
        assertEquals(true, config.gates.failOnError)
        assertEquals(listOf(OwnerDriftStatus.BECAME_UNOWNED), config.gates.failOnOwnerDriftStatuses)
        assertEquals(ReportLocale.ZH_CN, config.reporting.locale)
        assertEquals(MarkdownSummaryMode.COMPACT, config.reporting.prComment.mode)
        assertEquals(10, config.reporting.prComment.maxItems)
        assertEquals(MarkdownOverflowStrategy.TRUNCATE, config.reporting.prComment.overflowStrategy)
        assertEquals(CompactIssueSortStrategy.SEVERITY, config.reporting.prComment.issueSortStrategy)
    }

    @Test
    fun `rejects invalid config with schema errors`() {
        val path = resourcePath("config/invalid-config.yaml")

        val error = assertFailsWith<ConfigValidationException> {
            KInspectorConfigLoader.load(path)
        }

        assertTrue(error.message.orEmpty().contains("Unknown property"))
        assertTrue(error.message.orEmpty().contains("severity"))
        assertTrue(error.message.orEmpty().contains("failOnOwnerDriftStatuses"))
        assertTrue(error.message.orEmpty().contains("locale"))
        assertTrue(error.message.orEmpty().contains("maxItems"))
        assertTrue(error.message.orEmpty().contains("dependencyRules"))
    }

    private fun resourcePath(name: String) =
        Path.of(requireNotNull(javaClass.getResource("/$name")).toURI())
}
