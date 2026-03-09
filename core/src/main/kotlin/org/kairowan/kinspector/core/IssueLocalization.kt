package org.kairowan.kinspector.core

/** kariowan: Resolved issue text bundle used by renderers after locale-aware fallback is applied. */
data class LocalizedIssueText(
    val title: String,
    val description: String,
    val suggestion: String? = null,
)

/** kariowan: Resolved rule text bundle so renderers do not need to localize descriptors ad hoc. */
data class LocalizedRuleText(
    val title: String,
    val description: String,
)

/** kariowan: Built-in message catalog for KInspector's first-party rules and report-facing text. */
object IssueLocalization {
    fun resolveIssue(
        issue: InspectionIssue,
        locale: ReportLocale,
    ): LocalizedIssueText {
        return LocalizedIssueText(
            title = resolve(issue.titleMessage, issue.title, locale),
            description = resolve(issue.descriptionMessage, issue.description, locale),
            suggestion = issue.suggestion?.let { resolve(issue.suggestionMessage, it, locale) },
        )
    }

    fun resolveRule(
        descriptor: RuleDescriptor,
        locale: ReportLocale,
    ): LocalizedRuleText {
        return LocalizedRuleText(
            title = resolveKey(descriptor.titleMessageKey, locale, descriptor.title),
            description = resolveKey(descriptor.descriptionMessageKey, locale, descriptor.description),
        )
    }

    private fun resolve(
        reference: LocalizedMessageRef?,
        fallback: String,
        locale: ReportLocale,
    ): String {
        return resolveKey(reference?.key, locale, fallback, reference?.params.orEmpty())
    }

    private fun resolveKey(
        key: String?,
        locale: ReportLocale,
        fallback: String,
        params: Map<String, String> = emptyMap(),
    ): String {
        if (key == null) return fallback
        val template = catalog[locale]?.get(key) ?: return fallback
        return applyParams(template, params)
    }

    private fun applyParams(
        template: String,
        params: Map<String, String>,
    ): String {
        return params.entries.fold(template) { rendered, (name, value) ->
            rendered.replace("{$name}", value)
        }
    }

    private val englishMessages =
        mapOf(
            "rule.dependency.circular.title" to "Circular module dependency",
            "rule.dependency.circular.description" to "Detect cycles in Gradle project dependencies between modules.",
            "rule.architecture.boundary.title" to "Architecture boundary violation",
            "rule.architecture.boundary.description" to "Detect dependencies that cross disallowed module layers or configured boundaries.",
            "rule.gradle.missing-build-file.title" to "Missing Gradle build file",
            "rule.gradle.missing-build-file.description" to "Detect declared modules that do not have build.gradle(.kts).",
            "rule.gradle.missing-plugin.title" to "Missing plugin declaration",
            "rule.gradle.missing-plugin.description" to "Detect modules with a build file but no visible plugins block entries.",
            "rule.gradle.jvm-toolchain-consistency.title" to "Inconsistent JVM toolchain",
            "rule.gradle.jvm-toolchain-consistency.description" to "Detect modules that use a different JVM toolchain than the dominant project setting.",
            "rule.gradle.android-compile-sdk-consistency.title" to "Inconsistent Android compileSdk",
            "rule.gradle.android-compile-sdk-consistency.description" to "Detect Android modules whose compileSdk differs from the dominant project setting.",
            "rule.gradle.android-min-sdk-consistency.title" to "Inconsistent Android minSdk",
            "rule.gradle.android-min-sdk-consistency.description" to "Detect Android modules whose minSdk differs from the dominant project setting.",
            "rule.gradle.android-target-sdk-consistency.title" to "Inconsistent Android targetSdk",
            "rule.gradle.android-target-sdk-consistency.description" to "Detect Android modules whose targetSdk differs from the dominant project setting.",
            "rule.kotlin.coroutines.antipattern.title" to "Coroutine anti-pattern",
            "rule.kotlin.coroutines.antipattern.description" to "Detect a small set of high-signal coroutine and Flow usage mistakes.",
            "issue.dependency.circular.title" to "Circular dependency detected",
            "issue.dependency.circular.description" to "Detected module cycle: {cycle}.",
            "issue.dependency.circular.suggestion" to "Break the cycle by extracting shared contracts into a lower-level module.",
            "issue.architecture.disallowed-owner.title" to "Disallowed owner dependency",
            "issue.architecture.disallowed-owner.description" to "Module {sourceModule} (owner={sourceOwner}) depends on {targetModule} (owner={targetOwner}), which is outside the configured owner allowlist.",
            "issue.architecture.disallowed-owner.suggestion" to "Either move the dependency behind the owning boundary or add an explicit allowance in architecture.ownerAllowlist or architecture.moduleAllowlist.",
            "issue.architecture.disallowed-layer.title" to "Disallowed dependency direction",
            "issue.architecture.disallowed-layer.description" to "Module {sourceModule} (layer={sourceLayer}) depends on {targetModule} (layer={targetLayer}), which violates the current architecture policy.",
            "issue.architecture.disallowed-layer.suggestion" to "Move the dependency behind an interface, or configure an explicit allowance in kinspector.json if the dependency is intentional.",
            "issue.architecture.dsl-deny.title" to "Dependency denied by architecture rule",
            "issue.architecture.dsl-deny.description" to "Module {sourceModule} depends on {targetModule}, which matches deny constraint {ruleLabel}.",
            "issue.architecture.dsl-deny.suggestion" to "Move the dependency behind an allowed boundary or update architecture.dependencyRules if the relationship is intentional.",
            "issue.architecture.dsl-allow.title" to "Dependency outside allowed architecture targets",
            "issue.architecture.dsl-allow.description" to "Module {sourceModule} depends on {targetModule}, but it is outside the allowed target selector of {ruleLabel} ({targetSelector}).",
            "issue.architecture.dsl-allow.suggestion" to "Expand the allow selector only if the dependency is architecturally valid, otherwise move the dependency behind an allowed boundary.",
            "issue.architecture.missing-owner.title" to "Module owner is unresolved",
            "issue.architecture.missing-owner.description" to "Module {modulePath} does not resolve to an owner. Add architecture.moduleOwners for the module or map one of its packages such as `{packageHint}` in architecture.packageOwners.",
            "issue.architecture.missing-owner.suggestion" to "Assign every module participating in dependency boundaries to a stable owner before enforcing owner allowlists.",
            "issue.gradle.missing-build-file.title" to "Module has no build file",
            "issue.gradle.missing-build-file.description" to "Module {modulePath} is declared in settings.gradle but no build.gradle or build.gradle.kts was found.",
            "issue.gradle.missing-build-file.suggestion" to "Add a Gradle build file or remove the module include from settings.gradle.",
            "issue.gradle.missing-plugin.title" to "No plugins detected",
            "issue.gradle.missing-plugin.description" to "Module {modulePath} has a Gradle build file, but no plugin ids were parsed from the plugins block.",
            "issue.gradle.missing-plugin.suggestion" to "Verify the module uses a plugins block or extend the scanner if plugins are declared through convention plugins only.",
            "issue.gradle.jvm-toolchain-consistency.title" to "Module uses a different JVM toolchain",
            "issue.gradle.jvm-toolchain-consistency.description" to "Module {modulePath} uses JVM toolchain {moduleToolchain}, while the dominant project toolchain is {dominantToolchain}.",
            "issue.gradle.jvm-toolchain-consistency.suggestion" to "Align the module toolchain with the project convention unless the difference is intentional.",
            "issue.gradle.android-compile-sdk-consistency.title" to "Module uses a different compileSdk",
            "issue.gradle.android-compile-sdk-consistency.description" to "Module {modulePath} uses compileSdk {moduleValue}, while the dominant Android compileSdk is {dominantValue}.",
            "issue.gradle.android-compile-sdk-consistency.suggestion" to "Align compileSdk with the dominant Android convention unless the difference is intentional.",
            "issue.gradle.android-min-sdk-consistency.title" to "Module uses a different minSdk",
            "issue.gradle.android-min-sdk-consistency.description" to "Module {modulePath} uses minSdk {moduleValue}, while the dominant Android minSdk is {dominantValue}.",
            "issue.gradle.android-min-sdk-consistency.suggestion" to "Align minSdk with the dominant Android convention unless the difference is intentional.",
            "issue.gradle.android-target-sdk-consistency.title" to "Module uses a different targetSdk",
            "issue.gradle.android-target-sdk-consistency.description" to "Module {modulePath} uses targetSdk {moduleValue}, while the dominant Android targetSdk is {dominantValue}.",
            "issue.gradle.android-target-sdk-consistency.suggestion" to "Align targetSdk with the dominant Android convention unless the difference is intentional.",
            "issue.coroutines.globalscope.title" to "GlobalScope usage",
            "issue.coroutines.globalscope.description" to "GlobalScope launches work outside structured concurrency and is hard to cancel safely.",
            "issue.coroutines.globalscope.suggestion" to "Inject a managed CoroutineScope or use a lifecycle-aware scope instead of GlobalScope.",
            "issue.coroutines.flow-launch-in-globalscope.title" to "Flow launched in GlobalScope",
            "issue.coroutines.flow-launch-in-globalscope.description" to "launchIn(GlobalScope) detaches the Flow collection lifecycle from application logic.",
            "issue.coroutines.flow-launch-in-globalscope.suggestion" to "Launch Flow collection in an owned scope and cancel it with the surrounding component.",
            "issue.coroutines.run-blocking.title" to "runBlocking in production source",
            "issue.coroutines.run-blocking.description" to "runBlocking can block threads in production code and usually indicates a boundary problem.",
            "issue.coroutines.run-blocking.suggestion" to "Move the suspend boundary outward or wrap the blocking call in a clearly isolated integration layer.",
        )

    private val chineseMessages =
        mapOf(
            "rule.dependency.circular.title" to "模块循环依赖",
            "rule.dependency.circular.description" to "检测 Gradle 模块之间的项目依赖环。",
            "rule.architecture.boundary.title" to "架构边界违规",
            "rule.architecture.boundary.description" to "检测违反模块层级或显式架构约束的依赖。",
            "rule.gradle.missing-build-file.title" to "缺少 Gradle 构建文件",
            "rule.gradle.missing-build-file.description" to "检测已在 settings 中声明但没有 build.gradle(.kts) 的模块。",
            "rule.gradle.missing-plugin.title" to "缺少插件声明",
            "rule.gradle.missing-plugin.description" to "检测存在构建文件但没有解析到 plugins block 的模块。",
            "rule.gradle.jvm-toolchain-consistency.title" to "JVM toolchain 不一致",
            "rule.gradle.jvm-toolchain-consistency.description" to "检测与项目主流 JVM toolchain 不一致的模块。",
            "rule.gradle.android-compile-sdk-consistency.title" to "Android compileSdk 不一致",
            "rule.gradle.android-compile-sdk-consistency.description" to "检测与项目主流 Android compileSdk 不一致的模块。",
            "rule.gradle.android-min-sdk-consistency.title" to "Android minSdk 不一致",
            "rule.gradle.android-min-sdk-consistency.description" to "检测与项目主流 Android minSdk 不一致的模块。",
            "rule.gradle.android-target-sdk-consistency.title" to "Android targetSdk 不一致",
            "rule.gradle.android-target-sdk-consistency.description" to "检测与项目主流 Android targetSdk 不一致的模块。",
            "rule.kotlin.coroutines.antipattern.title" to "协程反模式",
            "rule.kotlin.coroutines.antipattern.description" to "检测少量高信号的协程和 Flow 使用问题。",
            "issue.dependency.circular.title" to "检测到循环依赖",
            "issue.dependency.circular.description" to "检测到模块循环：{cycle}。",
            "issue.dependency.circular.suggestion" to "将共享契约下沉到更低层模块，打断依赖环。",
            "issue.architecture.disallowed-owner.title" to "不允许的 Owner 依赖",
            "issue.architecture.disallowed-owner.description" to "模块 {sourceModule}（owner={sourceOwner}）依赖了 {targetModule}（owner={targetOwner}），超出了当前 owner allowlist 的允许范围。",
            "issue.architecture.disallowed-owner.suggestion" to "将该依赖收敛到 owner 边界之后，或在 architecture.ownerAllowlist / architecture.moduleAllowlist 中显式放行。",
            "issue.architecture.disallowed-layer.title" to "不允许的依赖方向",
            "issue.architecture.disallowed-layer.description" to "模块 {sourceModule}（layer={sourceLayer}）依赖了 {targetModule}（layer={targetLayer}），违反了当前架构策略。",
            "issue.architecture.disallowed-layer.suggestion" to "把依赖收敛到接口后面，或者如果确实合理，就在 kinspector.json 中显式声明允许关系。",
            "issue.architecture.dsl-deny.title" to "依赖被架构规则拒绝",
            "issue.architecture.dsl-deny.description" to "模块 {sourceModule} 依赖了 {targetModule}，命中了 deny 约束 {ruleLabel}。",
            "issue.architecture.dsl-deny.suggestion" to "把依赖收敛到允许的边界之后，或者如果该关系确实合理，就更新 architecture.dependencyRules。",
            "issue.architecture.dsl-allow.title" to "依赖超出了允许的架构目标",
            "issue.architecture.dsl-allow.description" to "模块 {sourceModule} 依赖了 {targetModule}，但它不在 {ruleLabel} 的 allow 目标范围内（{targetSelector}）。",
            "issue.architecture.dsl-allow.suggestion" to "只有在该依赖确实满足架构约束时才扩展 allow 选择器，否则应把依赖收敛到允许的边界之后。",
            "issue.architecture.missing-owner.title" to "模块 Owner 未解析",
            "issue.architecture.missing-owner.description" to "模块 {modulePath} 没有解析到 owner。请在 architecture.moduleOwners 中直接声明，或在 architecture.packageOwners 中为 `{packageHint}` 这样的包前缀建立映射。",
            "issue.architecture.missing-owner.suggestion" to "在启用 owner allowlist 之前，先为所有参与依赖边界治理的模块分配稳定 owner。",
            "issue.gradle.missing-build-file.title" to "模块缺少构建文件",
            "issue.gradle.missing-build-file.description" to "模块 {modulePath} 已在 settings.gradle 中声明，但没有找到 build.gradle 或 build.gradle.kts。",
            "issue.gradle.missing-build-file.suggestion" to "补充 Gradle 构建文件，或者从 settings.gradle 中移除该模块声明。",
            "issue.gradle.missing-plugin.title" to "未检测到插件",
            "issue.gradle.missing-plugin.description" to "模块 {modulePath} 存在 Gradle 构建文件，但没有从 plugins block 中解析到任何 plugin id。",
            "issue.gradle.missing-plugin.suggestion" to "确认模块使用了 plugins block；如果只通过 convention plugin 声明插件，则扩展 scanner 的解析能力。",
            "issue.gradle.jvm-toolchain-consistency.title" to "模块使用了不同的 JVM toolchain",
            "issue.gradle.jvm-toolchain-consistency.description" to "模块 {modulePath} 使用 JVM toolchain {moduleToolchain}，而项目主流 toolchain 是 {dominantToolchain}。",
            "issue.gradle.jvm-toolchain-consistency.suggestion" to "除非这是有意为之，否则应将该模块的 toolchain 对齐到项目约定。",
            "issue.gradle.android-compile-sdk-consistency.title" to "模块使用了不同的 compileSdk",
            "issue.gradle.android-compile-sdk-consistency.description" to "模块 {modulePath} 使用 compileSdk {moduleValue}，而项目主流 Android compileSdk 是 {dominantValue}。",
            "issue.gradle.android-compile-sdk-consistency.suggestion" to "除非这是有意为之，否则应将 compileSdk 对齐到项目主流约定。",
            "issue.gradle.android-min-sdk-consistency.title" to "模块使用了不同的 minSdk",
            "issue.gradle.android-min-sdk-consistency.description" to "模块 {modulePath} 使用 minSdk {moduleValue}，而项目主流 Android minSdk 是 {dominantValue}。",
            "issue.gradle.android-min-sdk-consistency.suggestion" to "除非这是有意为之，否则应将 minSdk 对齐到项目主流约定。",
            "issue.gradle.android-target-sdk-consistency.title" to "模块使用了不同的 targetSdk",
            "issue.gradle.android-target-sdk-consistency.description" to "模块 {modulePath} 使用 targetSdk {moduleValue}，而项目主流 Android targetSdk 是 {dominantValue}。",
            "issue.gradle.android-target-sdk-consistency.suggestion" to "除非这是有意为之，否则应将 targetSdk 对齐到项目主流约定。",
            "issue.coroutines.globalscope.title" to "使用了 GlobalScope",
            "issue.coroutines.globalscope.description" to "GlobalScope 会让任务脱离结构化并发，取消和生命周期都难以安全管理。",
            "issue.coroutines.globalscope.suggestion" to "改为注入受控的 CoroutineScope，或使用具备生命周期约束的 scope。",
            "issue.coroutines.flow-launch-in-globalscope.title" to "Flow 在 GlobalScope 中启动",
            "issue.coroutines.flow-launch-in-globalscope.description" to "launchIn(GlobalScope) 会让 Flow 收集脱离业务生命周期。",
            "issue.coroutines.flow-launch-in-globalscope.suggestion" to "把 Flow 收集放到受控 scope 中，并由外围组件负责取消。",
            "issue.coroutines.run-blocking.title" to "生产代码中使用 runBlocking",
            "issue.coroutines.run-blocking.description" to "runBlocking 可能阻塞生产线程，通常意味着 suspend 边界放置不合理。",
            "issue.coroutines.run-blocking.suggestion" to "把 suspend 边界外移，或者把阻塞调用隔离到明确的集成层。",
        )

    private val catalog: Map<ReportLocale, Map<String, String>> =
        mapOf(
            ReportLocale.EN to englishMessages,
            ReportLocale.ZH_CN to chineseMessages,
        )
}
