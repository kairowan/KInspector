# KInspector MVP

[English](./mvp.md) | [简体中文](./mvp.zh-CN.md)

## 1. Must-Have Features

- scan Gradle multi-module structure
- build module dependency graph
- detect circular module dependencies
- detect a first set of architecture boundary violations
- detect basic Gradle drift:
  - missing build file
  - missing plugin declaration
  - inconsistent JVM toolchain
- detect a small set of coroutine anti-patterns:
  - `GlobalScope`
  - `launchIn(GlobalScope)`
  - `runBlocking` in production code
- generate terminal, JSON, HTML, Markdown, and SARIF reports
- run through CLI and Gradle task
- support baseline/diff mode for CI review

## 2. What MVP Should Not Do

- automatic fixes
- package-level or symbol-level deep static analysis
- full Android variant modeling
- detekt integration
- interactive dashboards

Those are useful, but they should not block a first usable release.

## 3. Inputs, Outputs, and Data Structures

### Inputs

- project root path
- optional JSON config path
- selected output formats
- output directory

### Internal Data Structures

- `ProjectSnapshot`
- `ModuleSnapshot`
- `InspectionIssue`
- `InspectionReport`

### Outputs

- terminal summary for local development
- JSON report for CI and post-processing
- HTML report for human review and artifact publishing
- Markdown summary for PR checks and GitHub step summary

## 4. README Focus

The README should answer five questions quickly:

1. What problem does KInspector solve?
2. What does it check today?
3. How do I run it in under one minute?
4. What does the output look like?
5. Where is the project going next?
