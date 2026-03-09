# KInspector Architecture

[English](./architecture.md) | [简体中文](./architecture.zh-CN.md)

## Module Split

- `core`
  Core data model and stable contracts.
- `scanner`
  Converts Gradle project files into a `ProjectSnapshot`.
- `rules`
  Runs policy checks against `ProjectSnapshot`.
- `reporter-json`
  Serializes `InspectionReport` as JSON.
- `reporter-html`
  Renders `InspectionReport` as a standalone HTML report.
- `reporter-markdown`
  Renders `InspectionReport` as a GitHub-friendly Markdown summary.
- `reporter-sarif`
  Renders `InspectionReport` as SARIF for GitHub code scanning.
- `reporter-github`
  Renders GitHub workflow annotations from visible issues and owner drift.
- `cli`
  Command-line entrypoint and terminal report.
- `gradle-plugin`
  Gradle task wrapper around the same scanner and rule engine.

## Dependency Direction

```text
cli ----------> scanner ----\
               rules -------> core
reporter-json -> core
reporter-html -> core
reporter-markdown -> core
reporter-sarif -> core
reporter-github -> core
gradle-plugin -> scanner, rules, reporters, core
```

Rules do not depend on CLI or Gradle. Reporters do not depend on scanners. This keeps the main extension points isolated.

## Core Data Model

- `ProjectSnapshot`
  Full static snapshot of the inspected project.
- `ModuleSnapshot`
  Module-level facts such as layer, package prefixes, plugins, dependencies, toolchain, and source files.
- `InspectionIssue`
  Normalized issue payload with `ruleId`, `severity`, `location`, and `suggestion`.
- `InspectionReport`
  Stable report object shared by all outputs, including issue baseline diff metadata, owner coverage, and owner drift comparison.

## Rule Engine

- `ProjectScanner` extracts facts.
- `RuleEngine` evaluates enabled rules.
- `ProjectInspector` orchestrates scanning plus rule execution.
- `RuleContext` carries configuration, severity overrides, and architecture policy.

This makes it possible to add:

- new scanners
- new rule packs
- new report renderers
- later integrations like detekt bridges or hosted rule packs

without rebuilding the existing layers.

## Guardrails Against Architecture Drift

- Keep `core` dependency-free except for serialization and standard library needs.
- Do not let rules parse Gradle files directly; they should consume `ProjectSnapshot`.
- Do not let renderers compute policy; they should render issues already decided by rules.
- Prefer additive rule registration over conditional branches in a monolithic engine.
- Keep config parsing at the edge and pass typed config inward.
