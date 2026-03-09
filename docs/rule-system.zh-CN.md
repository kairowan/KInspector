# Rule System

[English](./rule-system.md) | [简体中文](./rule-system.zh-CN.md)

## 1. 统一规则抽象

所有项目检查都实现同一个接口：

```kotlin
interface InspectionRule {
    val descriptor: RuleDescriptor

    fun inspect(project: ProjectSnapshot, context: RuleContext): List<InspectionIssue>
}
```

`RuleDescriptor` 承载稳定元数据：

```kotlin
data class RuleDescriptor(
    val id: String,
    val title: String,
    val description: String,
    val defaultSeverity: Severity,
)
```

这让每条规则天然具备：

- 稳定的 `ruleId`
- 可读的标题
- 默认 severity
- 明确说明“这条规则在检查什么”的位置

## 2. 规则执行流程

1. `ProjectScanner` 生成 `ProjectSnapshot`
2. `RuleEngine` 创建 `RuleContext`
3. `RuleEngine` 过滤掉被禁用的规则
4. 每个启用的 `InspectionRule` 返回若干 issue
5. `InspectionReportFactory` 聚合并排序最终报告

这样事实提取和策略判断就能保持分离。

## 3. Issue 数据结构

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

`IssueLocation` 刻意保持小而可移植：

```kotlin
data class IssueLocation(
    val modulePath: String? = null,
    val filePath: String? = null,
    val lineNumber: Int? = null,
)
```

同一个 issue 对象可以直接渲染成 terminal、JSON、HTML 和 SARIF。

## 4. Severity 设计

```kotlin
enum class Severity {
    INFO,
    WARNING,
    ERROR,
}
```

建议语义：

- `INFO`
  有参考价值，但通常不需要阻塞构建。
- `WARNING`
  高价值工程问题，值得进入排查队列。
- `ERROR`
  结构性或策略性破坏，通常应该阻断 CI。

## 5. 配置策略

当前配置通过 `KInspectorConfig` 统一建模：

```kotlin
data class KInspectorConfig(
    val rules: Map<String, RuleConfiguration> = emptyMap(),
    val architecture: ArchitectureConfiguration = ArchitectureConfiguration(),
)
```

每条规则都可以按 id 做配置：

```kotlin
data class RuleConfiguration(
    val enabled: Boolean? = null,
    val severity: Severity? = null,
    val params: Map<String, String> = emptyMap(),
)
```

这已经支持：

- 禁用某条规则
- 覆盖 severity
- 透传未来需要的规则参数

架构策略单独建模：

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

未来可以继续扩展：

- 按模块粒度覆盖规则
- 团队级远程共享 preset
- 更丰富的 ownership 可视化

## 6. 示例规则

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

真正重要的不是图算法本身，而是这条规则：

- 消费的是已经标准化的项目事实
- 输出的是已经标准化的 issue
- 不知道最终会由谁来渲染报告

这才是规则系统能持续扩展的关键。
