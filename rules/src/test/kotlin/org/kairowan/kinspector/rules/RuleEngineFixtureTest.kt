package org.kairowan.kinspector.rules

import org.kairowan.kinspector.core.ArchitectureConfiguration
import org.kairowan.kinspector.core.ArchitectureDependencyRule
import org.kairowan.kinspector.core.ArchitectureSelector
import org.kairowan.kinspector.core.KInspectorConfig
import org.kairowan.kinspector.core.ScanRequest
import org.kairowan.kinspector.scanner.GradleProjectScanner
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RuleEngineFixtureTest {
    @Test
    fun `detects expected issues in regression fixture`() {
        val fixture = resourcePath("fixtures/problem-project")
        val project = GradleProjectScanner().scan(ScanRequest(fixture), KInspectorConfig())
        val execution = RuleEngine(DefaultRuleSet.create()).execute(project)
        val issues = execution.issues
        val ruleIds = issues.map { it.ruleId }.toSet()

        assertTrue("dependency.circular" in ruleIds, "ruleIds=$ruleIds")
        assertTrue("architecture.boundary" in ruleIds, "ruleIds=$ruleIds")
        assertTrue("gradle.missing-build-file" in ruleIds, "ruleIds=$ruleIds")
        assertTrue("gradle.jvm-toolchain-consistency" in ruleIds, "ruleIds=$ruleIds")
        assertTrue("kotlin.coroutines.antipattern" in ruleIds, "ruleIds=$ruleIds")
        assertTrue("dependency.circular" in execution.rules.map { it.id }.toSet())
    }

    @Test
    fun `uses ownership and allowlist model when configured`() {
        val fixture = resourcePath("fixtures/problem-project")
        val config =
            KInspectorConfig(
                architecture =
                    ArchitectureConfiguration(
                        moduleOwners = mapOf(":app" to "shell"),
                        packageOwners =
                            mapOf(
                                "com.example.problem.feature" to "feed",
                                "com.example.problem.domain" to "feed",
                                "com.example.problem.data" to "feed",
                                "com.example.problem.core" to "platform",
                            ),
                        ownerAllowlist =
                            mapOf(
                                "feed" to listOf("platform"),
                            ),
                    ),
            )

        val project = GradleProjectScanner().scan(ScanRequest(fixture), config)
        val issues = RuleEngine(DefaultRuleSet.create()).execute(project, config).issues
        val ownershipIssue = issues.single { it.title == "Disallowed owner dependency" }

        assertEquals("architecture.boundary", ownershipIssue.ruleId)
        assertTrue(ownershipIssue.description.contains("owner=shell"))
        assertTrue(ownershipIssue.description.contains("owner=feed"))
    }

    @Test
    fun `reports unresolved owners when ownership model is active`() {
        val fixture = resourcePath("fixtures/problem-project")
        val config =
            KInspectorConfig(
                architecture =
                    ArchitectureConfiguration(
                        moduleOwners = mapOf(":app" to "shell"),
                        ownerAllowlist = mapOf("shell" to listOf("feed")),
                    ),
            )

        val project = GradleProjectScanner().scan(ScanRequest(fixture), config)
        val issues = RuleEngine(DefaultRuleSet.create()).execute(project, config).issues

        assertTrue(issues.any { it.title == "Module owner is unresolved" && it.location?.modulePath == ":feature:feed" })
    }

    @Test
    fun `applies explicit allow selector before legacy layer fallback`() {
        val fixture = resourcePath("fixtures/problem-project")
        val config =
            KInspectorConfig(
                architecture =
                    ArchitectureConfiguration(
                        dependencyRules =
                            listOf(
                                ArchitectureDependencyRule(
                                    name = "feature-can-only-hit-domain-and-core",
                                    from = ArchitectureSelector(modules = listOf(":feature:*")),
                                    allow = ArchitectureSelector(layers = listOf("domain", "core")),
                                ),
                            ),
                    ),
            )

        val project = GradleProjectScanner().scan(ScanRequest(fixture), config)
        val issues = RuleEngine(DefaultRuleSet.create()).execute(project, config).issues
        val dslIssue = issues.single { it.title == "Dependency outside allowed architecture targets" }

        assertEquals("architecture.boundary", dslIssue.ruleId)
        assertTrue(dslIssue.description.contains(":feature:feed"))
        assertTrue(dslIssue.description.contains(":data:feed"))
    }

    @Test
    fun `applies explicit deny selector before legacy layer fallback`() {
        val fixture = resourcePath("fixtures/problem-project")
        val config =
            KInspectorConfig(
                architecture =
                    ArchitectureConfiguration(
                        dependencyRules =
                            listOf(
                                ArchitectureDependencyRule(
                                    name = "domain-must-not-hit-data",
                                    from = ArchitectureSelector(modules = listOf(":domain:*")),
                                    deny = ArchitectureSelector(modules = listOf(":data:*")),
                                ),
                            ),
                    ),
            )

        val project = GradleProjectScanner().scan(ScanRequest(fixture), config)
        val issues = RuleEngine(DefaultRuleSet.create()).execute(project, config).issues
        val dslIssue = issues.single { it.title == "Dependency denied by architecture rule" }

        assertEquals("architecture.boundary", dslIssue.ruleId)
        assertTrue(dslIssue.description.contains(":domain:feed"))
        assertTrue(dslIssue.description.contains(":data:feed"))
    }

    @Test
    fun `project inspector emits owner coverage report`() {
        val fixture = resourcePath("fixtures/problem-project")
        val config =
            KInspectorConfig(
                architecture =
                    ArchitectureConfiguration(
                        moduleOwners = mapOf(":app" to "shell"),
                        packageOwners =
                            mapOf(
                                "com.example.problem.feature" to "feed",
                                "com.example.problem.domain" to "feed",
                                "com.example.problem.data" to "feed",
                                "com.example.problem.core" to "platform",
                            ),
                        ownerAllowlist =
                            mapOf(
                                "shell" to listOf("feed"),
                                "feed" to listOf("platform"),
                            ),
                    ),
            )

        val report =
            ProjectInspector(
                scanner = GradleProjectScanner(),
                ruleEngine = RuleEngine(DefaultRuleSet.create()),
            ).inspect(ScanRequest(fixture), config)

        assertEquals(6, report.ownerCoverage?.summary?.totalModules)
        assertEquals(5, report.ownerCoverage?.summary?.ownedModuleCount)
        assertEquals(1, report.ownerCoverage?.summary?.unownedModuleCount)
        assertTrue(report.ownerCoverage?.unownedModules?.any { it.modulePath == ":missing" } == true)
    }

    private fun resourcePath(name: String): Path =
        Path.of(requireNotNull(javaClass.getResource("/$name")).toURI())
}
