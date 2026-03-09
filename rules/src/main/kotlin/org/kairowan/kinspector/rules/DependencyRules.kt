package org.kairowan.kinspector.rules

import org.kairowan.kinspector.core.ArchitectureConfiguration
import org.kairowan.kinspector.core.InspectionIssue
import org.kairowan.kinspector.core.InspectionRule
import org.kairowan.kinspector.core.IssueLocation
import org.kairowan.kinspector.core.ModuleSnapshot
import org.kairowan.kinspector.core.ProjectSnapshot
import org.kairowan.kinspector.core.RuleContext
import org.kairowan.kinspector.core.RuleDescriptor
import org.kairowan.kinspector.core.Severity
import org.kairowan.kinspector.core.issue
import org.kairowan.kinspector.core.localizedMessage

internal data class ModuleDependency(
    val source: ModuleSnapshot,
    val target: ModuleSnapshot,
)

/** kariowan: Detects project dependency cycles between Gradle modules. */
class CircularDependencyRule : InspectionRule {
    override val descriptor =
        RuleDescriptor(
            id = "dependency.circular",
            title = "Circular module dependency",
            description = "Detect cycles in Gradle project dependencies between modules.",
            defaultSeverity = Severity.ERROR,
            titleMessageKey = "rule.dependency.circular.title",
            descriptionMessageKey = "rule.dependency.circular.description",
        )

    override fun inspect(project: ProjectSnapshot, context: RuleContext) =
        detectCycles(project).map { cycle ->
            issue(
                title = "Circular dependency detected",
                description = "Detected module cycle: ${cycle.joinToString(" -> ")}.",
                location = IssueLocation(modulePath = cycle.firstOrNull()),
                suggestion = "Break the cycle by extracting shared contracts into a lower-level module.",
                relatedModules = cycle.distinct(),
                titleMessage = localizedMessage("issue.dependency.circular.title"),
                descriptionMessage = localizedMessage("issue.dependency.circular.description", "cycle" to cycle.joinToString(" -> ")),
                suggestionMessage = localizedMessage("issue.dependency.circular.suggestion"),
            )
        }

    private fun detectCycles(project: ProjectSnapshot): List<List<String>> {
        val graph = projectDependencyGraph(project)
        val cycles = linkedMapOf<String, List<String>>()
        graph.keys.forEach { start ->
            visitNode(
                node = start,
                graph = graph,
                path = mutableListOf(),
                visiting = linkedSetOf(),
                cycles = cycles,
            )
        }
        return cycles.values.toList()
    }

    private fun projectDependencyGraph(project: ProjectSnapshot): Map<String, List<String>> {
        return project.modules.associate { module ->
            module.path to module.projectDependencies.filter { dependency -> dependency != module.path }
        }
    }

    private fun visitNode(
        node: String,
        graph: Map<String, List<String>>,
        path: MutableList<String>,
        visiting: MutableSet<String>,
        cycles: MutableMap<String, List<String>>,
    ) {
        if (!graph.containsKey(node)) return

        visiting += node
        path += node
        graph.getValue(node)
            .filter(graph::containsKey)
            .forEach { next ->
                if (recordCycleIfPresent(next, path, visiting, cycles)) {
                    return@forEach
                }
                visitNode(next, graph, path, visiting, cycles)
            }
        path.removeAt(path.lastIndex)
        visiting -= node
    }

    private fun recordCycleIfPresent(
        next: String,
        path: List<String>,
        visiting: Set<String>,
        cycles: MutableMap<String, List<String>>,
    ): Boolean {
        if (next !in visiting) return false

        val startIndex = path.indexOf(next)
        if (startIndex < 0) return true

        val cycle = path.subList(startIndex, path.size).toList()
        val normalized = normalizeCycle(cycle)
        cycles.putIfAbsent(normalized.joinToString("->"), normalized + normalized.first())
        return true
    }

    private fun normalizeCycle(cycle: List<String>): List<String> {
        if (cycle.isEmpty()) return emptyList()

        val candidates = buildList {
            repeat(cycle.size) { offset ->
                add(rotate(cycle, offset))
                add(rotate(cycle.reversed(), offset))
            }
        }
        return candidates.minByOrNull { it.joinToString("->") }.orEmpty()
    }

    private fun rotate(values: List<String>, offset: Int): List<String> {
        return values.drop(offset) + values.take(offset)
    }
}

/** kariowan: Enforces either layer-based or owner-based dependency boundaries. */
class ArchitectureBoundaryRule : InspectionRule {
    override val descriptor =
        RuleDescriptor(
            id = "architecture.boundary",
            title = "Architecture boundary violation",
            description = "Detect dependencies that cross disallowed module layers or configured boundaries.",
            defaultSeverity = Severity.WARNING,
            titleMessageKey = "rule.architecture.boundary.title",
            descriptionMessageKey = "rule.architecture.boundary.description",
        )

    override fun inspect(project: ProjectSnapshot, context: RuleContext): List<InspectionIssue> {
        val architecture = context.architecture()
        return when {
            architecture.dependencyRules.isNotEmpty() -> inspectWithDependencyRules(project, architecture)
            OwnershipCoverageAnalyzer.hasExplicitOwnershipPolicy(architecture) -> inspectWithOwnership(project, architecture)
            else -> inspectWithLayers(project, architecture)
        }
    }

    private fun inspectWithDependencyRules(
        project: ProjectSnapshot,
        architecture: ArchitectureConfiguration,
    ): List<InspectionIssue> {
        val ownersByModule =
            if (OwnershipCoverageAnalyzer.usesOwnershipModel(architecture)) {
                OwnershipCoverageAnalyzer.resolveOwners(project, architecture)
            } else {
                emptyMap()
            }

        return buildList {
            if (ArchitecturePolicyDsl.requiresOwnerResolution(architecture)) {
                addAll(detectMissingOwners(project, ownersByModule))
            }

            projectDependencies(project).forEach { dependency ->
                val dslIssue = dependencyRuleIssueOrNull(dependency, architecture, ownersByModule)
                if (dslIssue != null) {
                    add(dslIssue)
                    return@forEach
                }

                if (ArchitecturePolicyDsl.hasApplicableRule(dependency.source, architecture, ownersByModule)) {
                    return@forEach
                }

                fallbackIssueOrNull(dependency, architecture, ownersByModule)?.let(::add)
            }
        }
    }

    private fun fallbackIssueOrNull(
        dependency: ModuleDependency,
        architecture: ArchitectureConfiguration,
        ownersByModule: Map<String, ResolvedOwner?>,
    ): InspectionIssue? {
        return if (OwnershipCoverageAnalyzer.hasExplicitOwnershipPolicy(architecture)) {
            ownershipIssueOrNull(dependency, ownersByModule, architecture)
        } else {
            layerIssueOrNull(dependency, architecture)
        }
    }

    private fun inspectWithOwnership(
        project: ProjectSnapshot,
        architecture: ArchitectureConfiguration,
    ): List<InspectionIssue> {
        // kariowan: Ownership mode is intentionally authoritative. Once owners are configured,
        // this rule stops mixing in layer heuristics so a single policy model decides boundaries.
        val ownersByModule = OwnershipCoverageAnalyzer.resolveOwners(project, architecture)

        return buildList {
            // kariowan: Missing owners are reported first because an unresolved owner would otherwise
            // silently skip allowlist checks and hide governance gaps behind "unknown" behavior.
            addAll(detectMissingOwners(project, ownersByModule))
            addAll(
                projectDependencies(project)
                    .mapNotNull { dependency ->
                        ownershipIssueOrNull(dependency, ownersByModule, architecture)
                    },
            )
        }
    }

    private fun inspectWithLayers(
        project: ProjectSnapshot,
        architecture: ArchitectureConfiguration,
    ): List<InspectionIssue> {
        return projectDependencies(project)
            .mapNotNull { dependency -> layerIssueOrNull(dependency, architecture) }
            .toList()
    }

    private fun projectDependencies(project: ProjectSnapshot): Sequence<ModuleDependency> {
        val modulesByPath = project.modules.associateBy { it.path }
        return project.modules.asSequence().flatMap { module ->
            module.projectDependencies.asSequence().mapNotNull { dependencyPath ->
                modulesByPath[dependencyPath]?.let { dependency ->
                    ModuleDependency(
                        source = module,
                        target = dependency,
                    )
                }
            }
        }
    }

    private fun ownershipIssueOrNull(
        dependency: ModuleDependency,
        ownersByModule: Map<String, ResolvedOwner?>,
        architecture: ArchitectureConfiguration,
    ): InspectionIssue? {
        if (isModuleAllowlisted(dependency, architecture)) return null

        val sourceOwner = ownersByModule[dependency.source.path]?.owner ?: return null
        val targetOwner = ownersByModule[dependency.target.path]?.owner ?: return null
        val allowedOwners = architecture.ownerAllowlist[sourceOwner].orEmpty()
        if (targetOwner == sourceOwner || targetOwner in allowedOwners) return null

        return issue(
            title = "Disallowed owner dependency",
            description =
                "Module ${dependency.source.path} (owner=$sourceOwner) depends on ${dependency.target.path} (owner=$targetOwner), " +
                    "which is outside the configured owner allowlist.",
            location = IssueLocation(modulePath = dependency.source.path, filePath = dependency.source.buildFile),
            suggestion =
                "Either move the dependency behind the owning boundary or add an explicit allowance " +
                    "in architecture.ownerAllowlist or architecture.moduleAllowlist.",
            relatedModules = listOf(dependency.source.path, dependency.target.path),
            titleMessage = localizedMessage("issue.architecture.disallowed-owner.title"),
            descriptionMessage =
                localizedMessage(
                    "issue.architecture.disallowed-owner.description",
                    "sourceModule" to dependency.source.path,
                    "sourceOwner" to sourceOwner,
                    "targetModule" to dependency.target.path,
                    "targetOwner" to targetOwner,
                ),
            suggestionMessage = localizedMessage("issue.architecture.disallowed-owner.suggestion"),
        )
    }

    private fun dependencyRuleIssueOrNull(
        dependency: ModuleDependency,
        architecture: ArchitectureConfiguration,
        ownersByModule: Map<String, ResolvedOwner?>,
    ): InspectionIssue? {
        val decision = ArchitecturePolicyDsl.evaluate(dependency, architecture, ownersByModule) ?: return null
        val ruleLabel = ArchitecturePolicyDsl.ruleLabel(decision.rule)
        val targetSelector = ArchitecturePolicyDsl.selectorLabel(decision.rule.allow ?: decision.rule.deny)

        return when (decision.type) {
            ArchitectureDslDecisionType.DENIED ->
                issue(
                    title = "Dependency denied by architecture rule",
                    description =
                        "Module ${dependency.source.path} depends on ${dependency.target.path}, " +
                            "which matches deny constraint $ruleLabel.",
                    location = IssueLocation(modulePath = dependency.source.path, filePath = dependency.source.buildFile),
                    suggestion =
                        "Move the dependency behind an allowed boundary or update architecture.dependencyRules if the relationship is intentional.",
                    relatedModules = listOf(dependency.source.path, dependency.target.path),
                    titleMessage = localizedMessage("issue.architecture.dsl-deny.title"),
                    descriptionMessage =
                        localizedMessage(
                            "issue.architecture.dsl-deny.description",
                            "sourceModule" to dependency.source.path,
                            "targetModule" to dependency.target.path,
                            "ruleLabel" to ruleLabel,
                        ),
                    suggestionMessage = localizedMessage("issue.architecture.dsl-deny.suggestion"),
                )

            ArchitectureDslDecisionType.NOT_ALLOWED ->
                issue(
                    title = "Dependency outside allowed architecture targets",
                    description =
                        "Module ${dependency.source.path} depends on ${dependency.target.path}, " +
                            "but it is outside the allowed target selector of $ruleLabel ($targetSelector).",
                    location = IssueLocation(modulePath = dependency.source.path, filePath = dependency.source.buildFile),
                    suggestion =
                        "Expand the allow selector only if the dependency is architecturally valid, otherwise move the dependency behind an allowed boundary.",
                    relatedModules = listOf(dependency.source.path, dependency.target.path),
                    titleMessage = localizedMessage("issue.architecture.dsl-allow.title"),
                    descriptionMessage =
                        localizedMessage(
                            "issue.architecture.dsl-allow.description",
                            "sourceModule" to dependency.source.path,
                            "targetModule" to dependency.target.path,
                            "ruleLabel" to ruleLabel,
                            "targetSelector" to targetSelector,
                        ),
                    suggestionMessage = localizedMessage("issue.architecture.dsl-allow.suggestion"),
                )
        }
    }

    private fun layerIssueOrNull(
        dependency: ModuleDependency,
        architecture: ArchitectureConfiguration,
    ): InspectionIssue? {
        val allowedTokens = allowedLayerTargets(dependency.source, architecture)
        val allowed =
            dependency.target.path in allowedTokens ||
                dependency.target.layer in allowedTokens
        if (allowed) return null

        return issue(
            title = "Disallowed dependency direction",
            description =
                "Module ${dependency.source.path} (layer=${dependency.source.layer}) depends on ${dependency.target.path} (layer=${dependency.target.layer}), " +
                    "which violates the current architecture policy.",
            location = IssueLocation(modulePath = dependency.source.path, filePath = dependency.source.buildFile),
            suggestion =
                "Move the dependency behind an interface, or configure an explicit allowance in kinspector.json " +
                    "if the dependency is intentional.",
            relatedModules = listOf(dependency.source.path, dependency.target.path),
            titleMessage = localizedMessage("issue.architecture.disallowed-layer.title"),
            descriptionMessage =
                localizedMessage(
                    "issue.architecture.disallowed-layer.description",
                    "sourceModule" to dependency.source.path,
                    "sourceLayer" to dependency.source.layer,
                    "targetModule" to dependency.target.path,
                    "targetLayer" to dependency.target.layer,
                ),
            suggestionMessage = localizedMessage("issue.architecture.disallowed-layer.suggestion"),
        )
    }

    private fun allowedLayerTargets(
        module: ModuleSnapshot,
        architecture: ArchitectureConfiguration,
    ): List<String> {
        return architecture.allowedDependencies[module.path]
            ?: architecture.allowedDependencies[module.layer]
            ?: defaultAllowedDependencies[module.layer]
            ?: emptyList()
    }

    private fun isModuleAllowlisted(
        dependency: ModuleDependency,
        architecture: ArchitectureConfiguration,
    ): Boolean {
        return dependency.target.path in architecture.moduleAllowlist[dependency.source.path].orEmpty()
    }

    private fun detectMissingOwners(
        project: ProjectSnapshot,
        ownersByModule: Map<String, ResolvedOwner?>,
    ): List<InspectionIssue> {
        val participatingModules = participatingModulePaths(project)

        return project.modules.asSequence()
            .filter { it.path in participatingModules }
            .filter { ownersByModule[it.path]?.owner == null }
            .map(::missingOwnerIssue)
            .toList()
    }

    private fun participatingModulePaths(project: ProjectSnapshot): Set<String> {
        return buildSet {
            project.modules.forEach { module ->
                if (module.projectDependencies.isNotEmpty()) {
                    add(module.path)
                }
                addAll(module.projectDependencies)
            }
        }
    }

    private fun missingOwnerIssue(module: ModuleSnapshot): InspectionIssue {
        val packageHint = OwnershipCoverageAnalyzer.packageHint(module) ?: "no package declarations found"
        return issue(
            title = "Module owner is unresolved",
            description =
                "Module ${module.path} does not resolve to an owner. " +
                    "Add architecture.moduleOwners for the module or map one of its packages " +
                    "such as `$packageHint` in architecture.packageOwners.",
            location = IssueLocation(modulePath = module.path, filePath = module.buildFile),
            suggestion =
                "Assign every module participating in dependency boundaries to a stable owner before enforcing owner allowlists.",
            relatedModules = listOf(module.path),
            titleMessage = localizedMessage("issue.architecture.missing-owner.title"),
            descriptionMessage =
                localizedMessage(
                    "issue.architecture.missing-owner.description",
                    "modulePath" to module.path,
                    "packageHint" to packageHint,
                ),
            suggestionMessage = localizedMessage("issue.architecture.missing-owner.suggestion"),
        )
    }

    private companion object {
        val defaultAllowedDependencies =
            mapOf(
                "root" to listOf("app", "feature", "presentation", "domain", "data", "core", "other"),
                "app" to listOf("feature", "presentation", "domain", "data", "core", "other"),
                "feature" to listOf("presentation", "domain", "data", "core"),
                "presentation" to listOf("domain", "core"),
                "domain" to listOf("core"),
                "data" to listOf("domain", "core"),
                "core" to listOf("core"),
                "other" to listOf("core", "other"),
            )
    }
}
