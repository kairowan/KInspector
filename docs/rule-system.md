# Rule System

[English](./rule-system.md) | [简体中文](./rule-system.zh-CN.md)

## 1. Unified Rule Abstraction

All project checks implement the same interface:

```kotlin
interface InspectionRule {
    val descriptor: RuleDescriptor

    fun inspect(project: ProjectSnapshot, context: RuleContext): List<InspectionIssue>
}
```

`RuleDescriptor` carries stable metadata:

```kotlin
data class RuleDescriptor(
    val id: String,
    val title: String,
    val description: String,
    val defaultSeverity: Severity,
)
```

This gives each rule:

- a stable `ruleId`
- a human-readable title
- a default severity
- a place to document what the rule is checking

## 2. Rule Execution Flow

1. `ProjectScanner` produces a `ProjectSnapshot`
2. `RuleEngine` creates a `RuleContext`
3. `RuleEngine` filters disabled rules
4. each enabled `InspectionRule` returns issues
5. `InspectionReportFactory` aggregates and sorts the final report

This keeps fact extraction and policy evaluation separate.

## 3. Issue Data Structure

```kotlin
data class InspectionIssue(
    val ruleId: String,
    val title: String,
    val description: String,
    val severity: Severity,
    val fingerprint: String? = null,
    val diffStatus: IssueDiffStatus? = null,
    val location: IssueLocation? = null,
    val suggestion: String? = null,
    val relatedModules: List<String> = emptyList(),
)
```

`IssueLocation` is intentionally small and portable:

```kotlin
data class IssueLocation(
    val modulePath: String? = null,
    val filePath: String? = null,
    val lineNumber: Int? = null,
)
```

The same issue object can be rendered to terminal, JSON, HTML, and SARIF.

## 4. Severity Design

```kotlin
enum class Severity {
    INFO,
    WARNING,
    ERROR,
}
```

Guideline:

- `INFO`
  Useful signal, usually not a build blocker.
- `WARNING`
  High-value engineering issue worth triage.
- `ERROR`
  Structural or policy breakage that should usually fail CI.

## 5. Configuration Strategy

Current config is JSON-backed through `KInspectorConfig`:

```kotlin
data class KInspectorConfig(
    val rules: Map<String, RuleConfiguration> = emptyMap(),
    val architecture: ArchitectureConfiguration = ArchitectureConfiguration(),
)
```

Each rule can be configured by id:

```kotlin
data class RuleConfiguration(
    val enabled: Boolean? = null,
    val severity: Severity? = null,
    val params: Map<String, String> = emptyMap(),
)
```

This supports:

- disabling a rule
- overriding severity
- passing future rule parameters

Architecture policy is modeled separately:

```kotlin
data class ArchitectureConfiguration(
    val allowedDependencies: Map<String, List<String>> = emptyMap(),
    val moduleLayerOverrides: Map<String, String> = emptyMap(),
    val moduleOwners: Map<String, String> = emptyMap(),
    val packageOwners: Map<String, String> = emptyMap(),
    val ownerAllowlist: Map<String, List<String>> = emptyMap(),
    val moduleAllowlist: Map<String, List<String>> = emptyMap(),
)
```

Future extensions can add:

- per-module rule overrides
- remote/shared organization presets
- richer ownership visualizations

## 6. Example Rule

```kotlin
class CircularDependencyRule : InspectionRule {
    override val descriptor =
        RuleDescriptor(
            id = "dependency.circular",
            title = "Circular module dependency",
            description = "Detect cycles in Gradle project dependencies between modules.",
            defaultSeverity = Severity.ERROR,
        )

    override fun inspect(project: ProjectSnapshot, context: RuleContext): List<InspectionIssue> {
        // build graph, detect cycles, convert them to issues
    }
}
```

The important part is not the graph algorithm. The important part is that the rule:

- consumes normalized project facts
- returns normalized issues
- does not know who will render the report

That is what keeps the rule system extensible.
