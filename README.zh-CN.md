# KInspector

[English](./README.md) | [简体中文](./README.zh-CN.md)

KInspector 是一个以 Kotlin 为核心实现的 Kotlin / Android 多模块工程体检工具，用于把依赖漂移、Gradle 配置不一致、架构边界泄漏和协程反模式转成可执行的终端、JSON、HTML、Markdown 和 SARIF 报告。

## 为什么要做 KInspector

大型 Kotlin 和 Android 工程通常会在同几类问题上失控：

- 模块依赖逐渐漂移，但没有明确 owner
- 几次赶工集成之后开始出现循环依赖
- Gradle 配置在不同模块之间越来越不一致
- 架构边界只停留在文档里，没有实际约束
- 协程使用问题在运行期才以异常症状暴露出来

KInspector 聚焦的是这些工程治理问题，而不是做一个通用 lint 外壳。

## 特性

- 从 `settings.gradle(.kts)` 和各模块 build 文件扫描 Gradle 多模块结构
- 解析 Android 模块元数据，例如 `namespace`、`compileSdk`、`minSdk`、`targetSdk` 和 Compose 开关
- 解析 `libs.versions.toml` 里的 version catalog plugin alias、library alias 和 bundle
- 识别 `includeBuild(...)` 和 build-logic 工程中的 precompiled script plugin
- 将 convention plugin 与标准 Kotlin / Android / Java plugin 区分展示
- 构建项目级模块依赖图，供模块规则分析使用
- 检测循环模块依赖
- 支持基于默认 layer heuristic 或 owner + allowlist 的架构边界违规检测
- 生成 owner coverage 报告，把未归属模块集中展示出来
- 将 owner drift 与 issue drift 分开建模，baseline 对比时可以看到 owner 回归和修复
- 检查 Gradle 漂移问题，例如缺失 build 文件、缺失 plugin 声明、JVM toolchain 不一致
- 检测一批常见协程反模式，例如生产代码中的 `GlobalScope` 和 `runBlocking`
- 支持 CI 使用的 baseline / diff 模式，包括 `NEW`、`UNCHANGED`、`FIXED` 状态
- 支持 owner drift gate，既可以使用默认可拦截集合，也可以只拦截如 `BECAME_UNOWNED` 这种特定状态
- 输出 GitHub Actions step summary、PR comment Markdown、workflow annotations 和 SARIF
- 生成 terminal、JSON、独立 HTML、Markdown 和 SARIF 报告
- 同时支持 CLI 和 Gradle task 两种集成方式
- 核心接口保持小而清晰，便于扩展新规则和新报告格式

## 项目结构

```text
KInspector
├── core              # 共享模型与接口
├── scanner           # 项目结构扫描
├── rules             # 规则引擎与默认规则
├── reporter-json     # JSON 报告渲染器
├── reporter-html     # HTML 报告渲染器
├── reporter-markdown # GitHub PR Summary Markdown 渲染器
├── reporter-sarif    # 面向 Code Scanning 的 SARIF 渲染器
├── reporter-github   # GitHub workflow annotation 输出
├── cli               # 命令行入口
└── gradle-plugin     # Gradle task 集成
```

更多设计文档：

- [Architecture](./docs/architecture.zh-CN.md)
- [Rule System](./docs/rule-system.zh-CN.md)
- [MVP Plan](./docs/mvp.zh-CN.md)

## 快速开始

### 1. 通过 CLI 运行

```bash
./gradlew :cli:run --args="--project ."
```

这会在终端打印报告，并同时输出：

- `build/reports/kinspector/kinspector-report.json`
- `build/reports/kinspector/kinspector-report.html`
- 请求 Markdown 时输出 `build/reports/kinspector/kinspector-report.md`
- 请求 SARIF 时输出 `build/reports/kinspector/kinspector-report.sarif`

为 CI 生成 baseline：

```bash
./gradlew :cli:run --args="--project . --formats json --write-baseline kinspector-baseline.json"
```

基于 baseline 比较，并且只在出现新的 error 时失败：

```bash
./gradlew :cli:run --args="--project . --baseline kinspector-baseline.json --fail-on-new-error"
```

仅输出 baseline diff：

```bash
./gradlew :cli:run --args="--project . --baseline kinspector-baseline.json --diff-only --formats terminal,html,markdown,sarif"
```

在 CI 中输出 PR comment body 和 GitHub workflow annotations：

```bash
./gradlew :cli:run --args="--project . --baseline kinspector-baseline.json --diff-only --formats markdown,sarif --pr-comment-file build/reports/kinspector/kinspector-pr-comment.md --pr-comment-mode compact --pr-comment-max-items 10 --pr-comment-overflow collapse --pr-comment-sort severity --write-github-step-summary --emit-github-annotations --sarif-category architecture-health"
```

将 terminal、Markdown、HTML 以及 SARIF 中的消息文本切换成中文输出：

```bash
./gradlew :cli:run --args="--project . --formats terminal,html,markdown,sarif --report-locale zh-cn"
```

以稳定 category 输出 SARIF，方便 GitHub code scanning 聚合：

```bash
./gradlew :cli:run --args="--project . --formats sarif --sarif-category architecture-health"
```

将 GitHub PR Summary 直接写到当前 Actions job 的 step summary：

```bash
./gradlew :cli:run --args="--project . --formats markdown --write-github-step-summary"
```

### 2. 构建可分发 CLI

```bash
./gradlew :cli:installDist
./cli/build/install/kinspector/bin/kinspector --project .
```

### 3. 通过 Gradle Plugin 使用

```kotlin
plugins {
    id("io.github.kariowan.kinspector")
}

kInspector {
    formats.set(listOf("terminal", "html", "json", "markdown", "sarif"))
    failOnError.set(true)
    failOnNewError.set(true)
    failOnUnownedModule.set(true)
    failOnOwnerDriftStatuses.set(listOf("BECAME_UNOWNED"))
    baselineFile.set(layout.projectDirectory.file("kinspector-baseline.json"))
    reportLocale.set("zh-cn")
    sarifCategory.set("architecture-health")
    prCommentFile.set(layout.buildDirectory.file("reports/kinspector/kinspector-pr-comment.md"))
    prCommentMode.set("compact")
    prCommentMaxItems.set(10)
    prCommentOverflowStrategy.set("collapse")
    prCommentIssueSortStrategy.set("severity")
    writeGitHubStepSummary.set(true)
    emitGitHubAnnotations.set(true)
    diffOnly.set(true)
}
```

```bash
./gradlew kInspect
```

首次运行时用 `writeBaselineFile` 生成 baseline。之后配置 `baselineFile` 开启 diff 模式。`diffOnly` 依赖 `baselineFile`，并会把可读报告过滤成当前 `NEW` 问题和 baseline 中的 `FIXED` 问题。`failOnUnownedModule` 要求你已经启用 ownership model，否则 KInspector 会直接 fail fast，因为此时没有 owner coverage 可供约束。`failOnOwnerDrift` 与 `failOnOwnerDriftStatuses` 则要求当前运行和 baseline 运行都带有 owner coverage 数据。

### 4. 可选配置文件

KInspector 同时支持 JSON 和 YAML 配置文件。配置会按 [core/src/main/resources/schema/kinspector-config.schema.json](./core/src/main/resources/schema/kinspector-config.schema.json) 做校验。

你可以用配置文件来：

- 关闭规则
- 调整 severity
- 定义架构约束

示例：

```json
{
  "rules": {
    "gradle.missing-plugin": {
      "enabled": false
    },
    "architecture.boundary": {
      "severity": "ERROR"
    }
  },
  "architecture": {
    "moduleOwners": {
      ":app": "shell"
    },
    "packageOwners": {
      "com.example.feature": "feature-team",
      "com.example.core": "platform"
    },
    "ownerAllowlist": {
      "shell": ["feature-team"],
      "feature-team": ["platform"]
    },
    "dependencyRules": [
      {
        "name": "feature-boundary",
        "from": {
          "modules": [":feature:*"]
        },
        "allow": {
          "layers": ["domain", "core"]
        }
      }
    ],
    "moduleAllowlist": {
      ":app": [":feature:feed"]
    }
  }
}
```

完整示例见 [examples/kinspector.json](./examples/kinspector.json)。

同样支持 YAML：

```yaml
rules:
  architecture.boundary:
    severity: error
  gradle.missing-plugin:
    enabled: false
architecture:
  moduleOwners:
    :app: shell
  packageOwners:
    com.example.feature: feature-team
    com.example.core: platform
  ownerAllowlist:
    shell:
      - feature-team
    feature-team:
      - platform
  dependencyRules:
    - name: feature-boundary
      from:
        modules:
          - :feature:*
      allow:
        layers:
          - domain
          - core
  moduleAllowlist:
    :app:
      - :feature:feed
```

示例文件见 [examples/kinspector.yaml](./examples/kinspector.yaml)。

## 输出示例

### Terminal

```text
KInspector :: SampleApp
Root      :: /workspace/sample
Generated :: 2026-03-06T10:14:28+08:00

Summary   :: modules=18, projectDeps=42, issues=5, errors=1, warnings=3, info=1

Modules
  - :app [layer=app, toolchain=17] deps=[:feature:feed, :core:designsystem]
  - :feature:feed [layer=feature, toolchain=17] deps=[:domain:feed, :core:common]

Issues
  [ERROR] dependency.circular :: Circular dependency detected
  Detected module cycle: :feature:feed -> :data:feed -> :feature:feed.
  suggestion: Break the cycle by extracting shared contracts into a lower-level module.
```

### JSON

```json
{
  "toolName": "KInspector",
  "projectName": "SampleApp",
  "summary": {
    "moduleCount": 18,
    "issueCount": 5,
    "errorCount": 1,
    "warningCount": 3,
    "infoCount": 1
  },
  "issues": [
    {
      "ruleId": "dependency.circular",
      "title": "Circular dependency detected",
      "severity": "ERROR"
    }
  ]
}
```

### HTML

HTML 报告是独立文件，适合本地查看和 CI 归档，包含：

- 模块数和问题数汇总卡片
- baseline 存在时的 diff 汇总
- 便于快速浏览的问题表格
- 模块依赖元数据
- owner coverage 分区，按 owner 分组并列出 unresolved module
- version catalog 与 included build 分区，便于排查 build-logic

### Markdown

Markdown 渲染器主要用于 PR 检查和 step summary，聚焦：

- 顶层模块数和问题数
- owner coverage 与 unresolved module
- 相对 baseline 的 owner drift，包括 owner changed 和 newly unowned
- 开启 baseline diff 时的 `NEW` 问题
- 开启 baseline diff 时的 `FIXED` 问题

如果你希望生成 PR comment body，再由 workflow 去 upsert 到 GitHub PR，可以使用 `--pr-comment-file <path>` 或 `kInspector.prCommentFile`。

如果你想让评论更紧凑，可以使用 `--pr-comment-mode compact` 或 `kInspector.prCommentMode = "compact"`，只保留：

- summary 指标
- owner drift 摘要
- `NEW` 问题
- `FIXED` 问题

可以通过 `--pr-comment-max-items <n>` 和 `--pr-comment-overflow collapse|truncate` 控制每个 compact section 的保留数量，超过时：

- 折叠进 `<details>` 块
- 或直接截断并附带省略说明

可以通过 `--pr-comment-sort severity` 或 `reporting.prComment.issueSortStrategy: severity` 让高 severity 的问题优先展示，避免低优先级问题把高优先级问题挤进 overflow。

如果你只想拦某几类 ownership 回归，可以使用 `--fail-on-owner-drift-statuses` 或 `kInspector.failOnOwnerDriftStatuses`：

```bash
./gradlew :cli:run --args="--project . --baseline kinspector-baseline.json --fail-on-owner-drift-statuses BECAME_UNOWNED"
```

```kotlin
kInspector {
    failOnOwnerDriftStatuses.set(listOf("BECAME_UNOWNED"))
}
```

同样的行为也可以放到 `kinspector.yaml` / `kinspector.json`：

```yaml
gates:
  failOnOwnerDriftStatuses:
    - became_unowned
reporting:
  locale: zh-cn
  prComment:
    mode: compact
    maxItems: 10
    overflowStrategy: collapse
    issueSortStrategy: severity
```

## 发布与依赖

KInspector 当前准备了两条发布链路：

- `core`、`scanner`、`rules` 等 JVM 模块通过 JitPack 分发
- Gradle plugin 通过 Gradle Plugin Portal 分发，插件 ID 为 `io.github.kariowan.kinspector`

当你推送诸如 `v0.1.0` 这样的 release tag 后，JitPack 侧可以这样依赖：

```kotlin
repositories {
    maven("https://jitpack.io")
}

dependencies {
    implementation("com.github.kariowan.kinspector:core:v0.1.0")
    implementation("com.github.kariowan.kinspector:rules:v0.1.0")
}
```

Gradle plugin 这边已经配置好以下发布元数据：

- plugin id: `io.github.kariowan.kinspector`
- website: `https://github.com/kariowan/kinspector`
- VCS URL: `https://github.com/kariowan/kinspector.git`

在真正发布到 Gradle Plugin Portal 之前，仓库内仍然建议优先通过本地构建或 composite build 方式接入插件。

### SARIF

当你需要接入 GitHub code scanning 时，使用 SARIF 渲染器：

```bash
./gradlew :cli:run --args="--project . --baseline kinspector-baseline.json --diff-only --formats markdown,sarif --write-github-step-summary --sarif-category architecture-health"
```

SARIF 输出包含：

- 每个 issue 的 `ruleId` 和 severity
- repo-relative artifact path
- 用于稳定告警匹配的 `partialFingerprints.primaryLocationLineHash`
- 当前问题的 baseline state marker
- 可选的 `--sarif-category <name>`

### GitHub Actions annotations

使用 `--emit-github-annotations` 或 `kInspector.emitGitHubAnnotations` 可以输出 workflow command，用于：

- 当前可见问题
- ownership mode 启用时的当前 unowned module
- owner drift 条目，例如 `OWNER_CHANGED`、`BECAME_UNOWNED`、`NEWLY_UNOWNED` 和 `STILL_UNOWNED`

示例 GitHub Actions step：

```yaml
- name: Run KInspector
  run: ./gradlew :cli:run --args="--project . --baseline kinspector-baseline.json --diff-only --formats markdown,sarif --pr-comment-file build/reports/kinspector/kinspector-pr-comment.md --pr-comment-mode compact --pr-comment-max-items 10 --pr-comment-overflow collapse --pr-comment-sort severity --write-github-step-summary --emit-github-annotations --sarif-category architecture-health --fail-on-owner-drift-statuses BECAME_UNOWNED"

- name: Upload SARIF
  uses: github/codeql-action/upload-sarif@v3
  with:
    sarif_file: build/reports/kinspector/kinspector-report.sarif
```

完整 workflow 模板见 [examples/github-actions/kinspector-code-scanning.yml](./examples/github-actions/kinspector-code-scanning.yml)。

## MVP 范围

KInspector 的 MVP 范围是刻意收敛的：

- Kotlin / Android 多模块工程扫描
- 模块依赖分析
- Gradle 一致性检查
- 架构边界检查
- HTML 和 JSON 报告

MVP 暂时不做：

- 自动修复
- 深度 AST 级 Kotlin 语义分析
- 完整 detekt 集成
- 交互式 UI

详细拆分见 [docs/mvp.md](./docs/mvp.md)。

## Roadmap

- 增强 Android variant 与 plugin management 边界场景下的 Gradle 扫描
- 在报告中增加基于 ownership 的 package / module 可视化
- 增加 SARIF quality gate 与 GitHub Actions 模板
- 增加 detekt bridge，做更深入的 Kotlin / coroutine 分析
- 增加配置文件文档生成和迁移指南
- 发布带 tag 的 JitPack、Gradle Plugin Portal 版本以及独立二进制分发

## 贡献

贡献代码时请保持和当前代码库一致的约束：

- 扫描、规则、渲染三层保持解耦
- 优先使用小接口和 data class，避免框架化过重的抽象
- 新检查项应以独立 rule 的形式接入，不要把规则逻辑塞进 reporter 或入口
- 优先做高信号、低误报率的规则

建议先看：

- [CONTRIBUTING.md](./CONTRIBUTING.zh-CN.md)
- [docs/architecture.md](./docs/architecture.zh-CN.md)
- [docs/rule-system.md](./docs/rule-system.zh-CN.md)

## License

KInspector 基于 [MIT License](./LICENSE) 开源。
