package org.kairowan.kinspector.rules

import org.kairowan.kinspector.core.ArchitectureConfiguration
import org.kairowan.kinspector.core.ArchitectureDependencyRule
import org.kairowan.kinspector.core.ArchitectureSelector
import org.kairowan.kinspector.core.ModuleSnapshot

internal enum class ArchitectureDslDecisionType {
    DENIED,
    NOT_ALLOWED,
}

internal data class ArchitectureDslDecision(
    val type: ArchitectureDslDecisionType,
    val rule: ArchitectureDependencyRule,
)

/** kariowan: Explicit architecture DSL stays separate from the rule shell so matching semantics remain testable. */
internal object ArchitecturePolicyDsl {
    fun requiresOwnerResolution(architecture: ArchitectureConfiguration): Boolean {
        return architecture.dependencyRules.any { rule ->
            selectorUsesOwners(rule.from) || selectorUsesOwners(rule.allow) || selectorUsesOwners(rule.deny)
        }
    }

    fun evaluate(
        dependency: ModuleDependency,
        architecture: ArchitectureConfiguration,
        ownersByModule: Map<String, ResolvedOwner?>,
    ): ArchitectureDslDecision? {
        val sourceOwner = ownersByModule[dependency.source.path]
        val targetOwner = ownersByModule[dependency.target.path]
        val applicableRules = applicableRules(dependency.source, architecture, sourceOwner)
        if (applicableRules.isEmpty()) return null

        applicableRules.firstOrNull { rule ->
            selectorMatches(rule.deny, dependency.target, targetOwner)
        }?.let { denyRule ->
            return ArchitectureDslDecision(ArchitectureDslDecisionType.DENIED, denyRule)
        }

        val allowRules = applicableRules.filter { it.allow != null }
        if (allowRules.isEmpty()) return null
        if (allowRules.any { rule -> selectorMatches(rule.allow, dependency.target, targetOwner) }) {
            return null
        }

        return ArchitectureDslDecision(
            type = ArchitectureDslDecisionType.NOT_ALLOWED,
            rule = allowRules.first(),
        )
    }

    fun hasApplicableRule(
        source: ModuleSnapshot,
        architecture: ArchitectureConfiguration,
        ownersByModule: Map<String, ResolvedOwner?>,
    ): Boolean {
        return applicableRules(source, architecture, ownersByModule[source.path]).isNotEmpty()
    }

    fun selectorLabel(selector: ArchitectureSelector?): String {
        if (selector == null) return "*"

        return buildList {
            if (selector.modules.isNotEmpty()) add("modules=${selector.modules.joinToString()}")
            if (selector.layers.isNotEmpty()) add("layers=${selector.layers.joinToString()}")
            if (selector.owners.isNotEmpty()) add("owners=${selector.owners.joinToString()}")
        }.joinToString(" | ")
    }

    fun ruleLabel(
        rule: ArchitectureDependencyRule,
        index: Int? = null,
    ): String {
        return rule.name ?: index?.let { "rule #${it + 1}" } ?: "unnamed rule"
    }

    private fun selectorMatches(
        selector: ArchitectureSelector?,
        module: ModuleSnapshot,
        resolvedOwner: ResolvedOwner?,
    ): Boolean {
        if (selector == null) return false
        if (selector.modules.isNotEmpty() && selector.modules.none { matchesPattern(it, module.path) }) return false
        if (selector.layers.isNotEmpty() && selector.layers.none { matchesPattern(it, module.layer) }) return false
        if (selector.owners.isNotEmpty()) {
            val owner = resolvedOwner?.owner ?: return false
            if (selector.owners.none { matchesPattern(it, owner) }) return false
        }
        return true
    }

    private fun applicableRules(
        source: ModuleSnapshot,
        architecture: ArchitectureConfiguration,
        sourceOwner: ResolvedOwner?,
    ): List<ArchitectureDependencyRule> {
        if (architecture.dependencyRules.isEmpty()) return emptyList()
        return architecture.dependencyRules.filter { rule ->
            selectorMatches(rule.from, source, sourceOwner)
        }
    }

    private fun selectorUsesOwners(selector: ArchitectureSelector?): Boolean {
        return selector?.owners?.isNotEmpty() == true
    }

    private fun matchesPattern(
        pattern: String,
        value: String,
    ): Boolean {
        return globToRegex(pattern).matches(value)
    }

    private fun globToRegex(pattern: String): Regex {
        val regex =
            buildString {
                append("^")
                pattern.forEach { char ->
                    when (char) {
                        '*' -> append(".*")
                        '.', '(', ')', '[', ']', '{', '}', '+', '?', '^', '$', '|', '\\' -> {
                            append("\\")
                            append(char)
                        }
                        else -> append(char)
                    }
                }
                append("$")
            }
        return Regex(regex)
    }
}
