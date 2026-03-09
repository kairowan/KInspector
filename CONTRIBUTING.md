# Contributing

[English](./CONTRIBUTING.md) | [简体中文](./CONTRIBUTING.zh-CN.md)

## Principles

- Keep the core data model stable and boring.
- Add new checks through `InspectionRule` implementations.
- Keep scanners focused on extracting facts, not deciding policy.
- Keep renderers focused on presentation, not rule execution.
- Prefer small, testable additions over broad refactors.

## Commenting Policy

- Add comments only where the intent is non-obvious or where future maintainers would otherwise have to reverse-engineer the decision.
- Prefix code comments with `kariowan:` so authored intent is easy to spot during review.
- Do not add comments that merely restate the code line-by-line.

## Code Shape

- Prefer guard clauses and extracted helper functions over deep nesting.
- Keep orchestration methods short; scanning, rendering, file output, and gate enforcement should not be mixed in one large function.
- Split branches once a method starts coordinating more than one responsibility.

## Development Setup

```bash
./gradlew build
./gradlew :cli:run --args="--project ."
```

## Adding a New Rule

1. Implement `InspectionRule` in the `rules` module.
2. Register it in `DefaultRuleSet`.
3. Add at least one focused test or fixture when the rule has non-trivial logic.
4. Document configuration knobs in [docs/rule-system.md](./docs/rule-system.md).

## Pull Request Checklist

- Code builds with `./gradlew build`
- New behavior is documented in README or `docs/`
- Rule additions include clear suggestions and location data
- No renderer-specific logic leaked into scanners or rules
