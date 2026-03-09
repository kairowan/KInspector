package org.kairowan.kinspector.rules

import org.kairowan.kinspector.core.ArchitectureConfiguration
import org.kairowan.kinspector.core.ModuleSnapshot
import org.kairowan.kinspector.core.OwnerCoverageReport
import org.kairowan.kinspector.core.OwnerCoverageSummary
import org.kairowan.kinspector.core.OwnedModuleSnapshot
import org.kairowan.kinspector.core.ProjectSnapshot
import org.kairowan.kinspector.core.UnownedModuleSnapshot

/** kariowan: Owner resolution result plus the config source that produced it. */
data class ResolvedOwner(
    val owner: String,
    val source: String,
)

/** kariowan: Resolves module owners and builds owner coverage reports from project facts plus policy config. */
object OwnershipCoverageAnalyzer {
    fun usesOwnershipModel(architecture: ArchitectureConfiguration): Boolean {
        return hasExplicitOwnershipPolicy(architecture) || ArchitecturePolicyDsl.requiresOwnerResolution(architecture)
    }

    fun hasExplicitOwnershipPolicy(architecture: ArchitectureConfiguration): Boolean {
        return architecture.moduleOwners.isNotEmpty() ||
            architecture.packageOwners.isNotEmpty() ||
            architecture.ownerAllowlist.isNotEmpty() ||
            architecture.moduleAllowlist.isNotEmpty()
    }

    fun resolveOwners(
        project: ProjectSnapshot,
        architecture: ArchitectureConfiguration,
    ): Map<String, ResolvedOwner?> {
        return project.modules.associate { module ->
            module.path to resolveOwner(module, architecture)
        }
    }

    fun createReport(
        project: ProjectSnapshot,
        architecture: ArchitectureConfiguration,
    ): OwnerCoverageReport? {
        if (!usesOwnershipModel(architecture)) return null

        // kariowan: The synthetic root module is excluded from coverage because it is only a Gradle
        // aggregation node and would distort ownership metrics without representing real product code.
        val subjectProject = project.copy(modules = coverageSubjectModules(project))
        val ownersByModule = resolveOwners(subjectProject, architecture)
        val ownedModules = ownedModules(ownersByModule)
        val unownedModules = unownedModules(subjectProject, ownersByModule)

        return OwnerCoverageReport(
            summary = coverageSummary(subjectProject, ownedModules, unownedModules),
            ownedModules = ownedModules,
            unownedModules = unownedModules,
        )
    }

    fun packageHint(module: ModuleSnapshot): String? {
        return module.packageNames.firstOrNull() ?: module.android?.namespace
    }

    private fun resolveOwner(
        module: ModuleSnapshot,
        architecture: ArchitectureConfiguration,
    ): ResolvedOwner? {
        resolveModuleOwner(module, architecture)?.let { return it }
        return resolvePackageOwner(module, architecture)
    }

    private fun coverageSubjectModules(project: ProjectSnapshot): List<ModuleSnapshot> {
        return project.modules.filter { it.path != ":" }
    }

    private fun coverageSummary(
        project: ProjectSnapshot,
        ownedModules: List<OwnedModuleSnapshot>,
        unownedModules: List<UnownedModuleSnapshot>,
    ): OwnerCoverageSummary {
        return OwnerCoverageSummary(
            totalModules = project.modules.size,
            ownedModuleCount = ownedModules.size,
            unownedModuleCount = unownedModules.size,
            ownerCount = ownedModules.map { it.owner }.distinct().size,
        )
    }

    private fun ownedModules(
        ownersByModule: Map<String, ResolvedOwner?>,
    ): List<OwnedModuleSnapshot> {
        return ownersByModule.entries
            .mapNotNull { (modulePath, resolvedOwner) ->
                resolvedOwner?.let {
                    OwnedModuleSnapshot(
                        modulePath = modulePath,
                        owner = it.owner,
                        source = it.source,
                    )
                }
            }
            .sortedWith(compareBy<OwnedModuleSnapshot> { it.owner }.thenBy { it.modulePath })
    }

    private fun unownedModules(
        project: ProjectSnapshot,
        ownersByModule: Map<String, ResolvedOwner?>,
    ): List<UnownedModuleSnapshot> {
        val modulesByPath = project.modules.associateBy { it.path }
        return ownersByModule.entries
            .filter { it.value == null }
            .map { (modulePath, _) ->
                val module = modulesByPath.getValue(modulePath)
                UnownedModuleSnapshot(
                    modulePath = modulePath,
                    packageHint = packageHint(module),
                )
            }
            .sortedBy { it.modulePath }
    }

    private fun resolveModuleOwner(
        module: ModuleSnapshot,
        architecture: ArchitectureConfiguration,
    ): ResolvedOwner? {
        val owner = architecture.moduleOwners[module.path] ?: return null
        return ResolvedOwner(owner = owner, source = "moduleOwners")
    }

    private fun resolvePackageOwner(
        module: ModuleSnapshot,
        architecture: ArchitectureConfiguration,
    ): ResolvedOwner? {
        // kariowan: Package ownership uses the longest matching prefix so a specific package owner
        // beats a broad umbrella mapping like com.example.* when both could technically match.
        return ownerCandidates(module, architecture)
            .maxByOrNull { resolved -> resolved.source.substringAfter(':', "").length }
    }

    private fun ownerCandidates(
        module: ModuleSnapshot,
        architecture: ArchitectureConfiguration,
    ): Sequence<ResolvedOwner> {
        return modulePackageNames(module).asSequence().flatMap { packageName ->
            architecture.packageOwners.asSequence()
                .filter { (prefix, _) -> packageMatchesPrefix(packageName, prefix) }
                .map { (prefix, owner) -> ResolvedOwner(owner = owner, source = "packageOwners:$prefix") }
        }
    }

    private fun modulePackageNames(module: ModuleSnapshot): List<String> {
        return buildList {
            addAll(module.packageNames)
            module.android?.namespace?.let(::add)
        }
    }

    private fun packageMatchesPrefix(
        packageName: String,
        prefix: String,
    ): Boolean {
        return packageName == prefix || packageName.startsWith("$prefix.")
    }
}
