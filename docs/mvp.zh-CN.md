# KInspector MVP

[English](./mvp.md) | [简体中文](./mvp.zh-CN.md)

## 1. MVP 必须具备的能力

- 扫描 Gradle 多模块结构
- 构建模块依赖图
- 检测循环模块依赖
- 检测第一批架构边界违规
- 检测基础 Gradle 漂移：
  - 缺失 build 文件
  - 缺失 plugin 声明
  - JVM toolchain 不一致
- 检测一小批协程反模式：
  - `GlobalScope`
  - `launchIn(GlobalScope)`
  - 生产代码中的 `runBlocking`
- 生成 terminal、JSON、HTML、Markdown 和 SARIF 报告
- 同时支持 CLI 和 Gradle task
- 支持 CI review 用的 baseline / diff 模式

## 2. MVP 不应该做什么

- 自动修复
- 包级或符号级的深度静态分析
- 完整的 Android variant 建模
- detekt 集成
- 交互式 dashboard

这些都值得做，但不应该阻塞第一个可用版本。

## 3. 输入、输出和数据结构

### 输入

- 项目根目录路径
- 可选 JSON / YAML 配置文件路径
- 指定的输出格式
- 输出目录

### 内部数据结构

- `ProjectSnapshot`
- `ModuleSnapshot`
- `InspectionIssue`
- `InspectionReport`

### 输出

- 面向本地开发的 terminal summary
- 面向 CI 和后处理的 JSON 报告
- 适合人工审查和归档的 HTML 报告
- 面向 PR check 和 GitHub step summary 的 Markdown 摘要


## 4. README 应该回答什么

README 应该尽快回答这五个问题：

1. KInspector 解决的是什么问题？
2. 它现在能检查什么？
3. 我如何在一分钟内跑起来？
4. 输出结果长什么样？
5. 项目下一步准备往哪里走？
