# KInspector Architecture

[English](./architecture.md) | [简体中文](./architecture.zh-CN.md)

## 模块拆分

- `core`
  核心数据模型和稳定接口。
- `scanner`
  把 Gradle 项目文件转换成 `ProjectSnapshot`。
- `rules`
  对 `ProjectSnapshot` 执行策略检查。
- `reporter-json`
  把 `InspectionReport` 序列化为 JSON。
- `reporter-html`
  把 `InspectionReport` 渲染成独立 HTML 报告。
- `reporter-markdown`
  把 `InspectionReport` 渲染成适合 GitHub 的 Markdown 摘要。
- `reporter-sarif`
  把 `InspectionReport` 渲染成适合 GitHub code scanning 的 SARIF。
- `reporter-github`
  从当前可见问题和 owner drift 生成 GitHub workflow annotations。
- `cli`
  命令行入口和终端报告输出。
- `gradle-plugin`
  基于同一套 scanner 与 rule engine 的 Gradle task 包装层。

## 依赖方向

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

规则层不依赖 CLI 或 Gradle。报告层不依赖 scanner。这保证了主要扩展点彼此隔离。

## 核心数据模型

- `ProjectSnapshot`
  被检查项目的完整静态快照。
- `ModuleSnapshot`
  模块级事实，例如 layer、包前缀、plugins、依赖、toolchain 和源码文件。
- `InspectionIssue`
  标准化的问题对象，包含 `ruleId`、`severity`、`location`、`suggestion`。
- `InspectionReport`
  所有输出格式共享的稳定报告对象，包含 issue baseline diff 元数据、owner coverage 和 owner drift comparison。

## 规则引擎

- `ProjectScanner` 负责提取事实。
- `RuleEngine` 负责执行启用的规则。
- `ProjectInspector` 负责串联扫描与规则执行。
- `RuleContext` 负责携带配置、severity override 和架构策略。

这样可以在不重写现有层的前提下继续增加：

- 新的 scanner
- 新的 rule pack
- 新的 report renderer
- 后续集成，比如 detekt bridge 或远程规则包

## 防止架构继续失控的约束

- `core` 除了序列化和标准库，尽量不要引入额外依赖。
- 不要让规则直接去解析 Gradle 文件；规则应只消费 `ProjectSnapshot`。
- 不要让 renderer 计算策略；renderer 只渲染已经由规则确定的问题。
- 优先通过增量注册新规则来扩展，而不是在单体引擎中加入越来越多的条件分支。
- 配置解析放在边界层，内部传递强类型配置对象。
