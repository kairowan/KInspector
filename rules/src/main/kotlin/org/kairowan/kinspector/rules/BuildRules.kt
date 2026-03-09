package org.kairowan.kinspector.rules

import org.kairowan.kinspector.core.AndroidModuleSnapshot
import org.kairowan.kinspector.core.InspectionRule
import org.kairowan.kinspector.core.IssueLocation
import org.kairowan.kinspector.core.ModuleSnapshot
import org.kairowan.kinspector.core.ProjectSnapshot
import org.kairowan.kinspector.core.RuleContext
import org.kairowan.kinspector.core.RuleDescriptor
import org.kairowan.kinspector.core.Severity
import org.kairowan.kinspector.core.issue
import org.kairowan.kinspector.core.localizedMessage

/** kariowan: Flags modules declared in settings that do not have a backing Gradle build file. */
class MissingBuildFileRule : InspectionRule {
    override val descriptor =
        RuleDescriptor(
            id = "gradle.missing-build-file",
            title = "Missing Gradle build file",
            description = "Detect declared modules that do not have build.gradle(.kts).",
            defaultSeverity = Severity.WARNING,
            titleMessageKey = "rule.gradle.missing-build-file.title",
            descriptionMessageKey = "rule.gradle.missing-build-file.description",
        )

    override fun inspect(project: ProjectSnapshot, context: RuleContext) =
        modulesWithoutBuildFile(project).map(::missingBuildFileIssue)

    private fun modulesWithoutBuildFile(project: ProjectSnapshot) =
        project.modules.filter { it.buildFile == null }

    private fun missingBuildFileIssue(module: org.kairowan.kinspector.core.ModuleSnapshot) =
        issue(
            title = "Module has no build file",
            description = "Module ${module.path} is declared in settings.gradle but no build.gradle or build.gradle.kts was found.",
            location = IssueLocation(modulePath = module.path),
            suggestion = "Add a Gradle build file or remove the module include from settings.gradle.",
            titleMessage = localizedMessage("issue.gradle.missing-build-file.title"),
            descriptionMessage = localizedMessage("issue.gradle.missing-build-file.description", "modulePath" to module.path),
            suggestionMessage = localizedMessage("issue.gradle.missing-build-file.suggestion"),
        )
}

/** kariowan: Flags modules whose build file exists but exposes no parseable plugins block entries. */
class MissingPluginDeclarationRule : InspectionRule {
    override val descriptor =
        RuleDescriptor(
            id = "gradle.missing-plugin",
            title = "Missing plugin declaration",
            description = "Detect modules with a build file but no visible plugins block entries.",
            defaultSeverity = Severity.INFO,
            titleMessageKey = "rule.gradle.missing-plugin.title",
            descriptionMessageKey = "rule.gradle.missing-plugin.description",
        )

    override fun inspect(project: ProjectSnapshot, context: RuleContext) =
        modulesWithoutParsedPlugins(project).map(::missingPluginIssue)

    private fun modulesWithoutParsedPlugins(project: ProjectSnapshot) =
        project.modules.filter { it.buildFile != null && it.pluginIds.isEmpty() }

    private fun missingPluginIssue(module: org.kairowan.kinspector.core.ModuleSnapshot) =
        issue(
            title = "No plugins detected",
            description = "Module ${module.path} has a Gradle build file, but no plugin ids were parsed from the plugins block.",
            location = IssueLocation(modulePath = module.path),
            suggestion = "Verify the module uses a plugins block or extend the scanner if plugins are declared through convention plugins only.",
            titleMessage = localizedMessage("issue.gradle.missing-plugin.title"),
            descriptionMessage = localizedMessage("issue.gradle.missing-plugin.description", "modulePath" to module.path),
            suggestionMessage = localizedMessage("issue.gradle.missing-plugin.suggestion"),
        )
}

/** kariowan: Detects modules that diverge from the dominant declared JVM toolchain. */
class JvmToolchainConsistencyRule : InspectionRule {
    override val descriptor =
        RuleDescriptor(
            id = "gradle.jvm-toolchain-consistency",
            title = "Inconsistent JVM toolchain",
            description = "Detect modules that use a different JVM toolchain than the dominant project setting.",
            defaultSeverity = Severity.WARNING,
            titleMessageKey = "rule.gradle.jvm-toolchain-consistency.title",
            descriptionMessageKey = "rule.gradle.jvm-toolchain-consistency.description",
        )

    override fun inspect(project: ProjectSnapshot, context: RuleContext): List<org.kairowan.kinspector.core.InspectionIssue> {
        val declaredToolchains = declaredToolchains(project)

        // kariowan: The rule only fires when the project actually declares competing toolchains.
        // Missing toolchain declarations are treated as "unknown", not as inconsistency by themselves.
        if (declaredToolchains.size <= 1) return emptyList()

        val dominantToolchain = dominantToolchain(declaredToolchains) ?: return emptyList()

        return inconsistentModules(project, dominantToolchain).map { module ->
            inconsistentToolchainIssue(module, dominantToolchain)
        }
    }

    private fun declaredToolchains(project: ProjectSnapshot) =
        project.modules
            .filter { it.jvmToolchain != null }
            .groupBy { it.jvmToolchain.orEmpty() }

    private fun dominantToolchain(declaredToolchains: Map<String, List<org.kairowan.kinspector.core.ModuleSnapshot>>): String? {
        return declaredToolchains.maxByOrNull { (_, modules) -> modules.size }?.key
    }

    private fun inconsistentModules(
        project: ProjectSnapshot,
        dominantToolchain: String,
    ) = project.modules.filter { it.jvmToolchain != null && it.jvmToolchain != dominantToolchain }

    private fun inconsistentToolchainIssue(
        module: org.kairowan.kinspector.core.ModuleSnapshot,
        dominantToolchain: String,
    ) = issue(
        title = "Module uses a different JVM toolchain",
        description =
            "Module ${module.path} uses JVM toolchain ${module.jvmToolchain}, " +
                "while the dominant project toolchain is $dominantToolchain.",
        location = IssueLocation(modulePath = module.path),
        suggestion = "Align the module toolchain with the project convention unless the difference is intentional.",
        titleMessage = localizedMessage("issue.gradle.jvm-toolchain-consistency.title"),
        descriptionMessage =
            localizedMessage(
                "issue.gradle.jvm-toolchain-consistency.description",
                "modulePath" to module.path,
                "moduleToolchain" to module.jvmToolchain.orEmpty(),
                "dominantToolchain" to dominantToolchain,
            ),
        suggestionMessage = localizedMessage("issue.gradle.jvm-toolchain-consistency.suggestion"),
    )
}

internal data class AndroidSdkField(
    val ruleId: String,
    val ruleTitle: String,
    val ruleDescription: String,
    val titleMessageKey: String,
    val descriptionMessageKey: String,
    val issueTitle: String,
    val issueTitleMessageKey: String,
    val issueDescriptionMessageKey: String,
    val issueSuggestion: String,
    val issueSuggestionMessageKey: String,
    val readValue: (AndroidModuleSnapshot) -> Int?,
)

/** kariowan: Generic Android SDK drift rule so compileSdk/minSdk/targetSdk stay behaviorally consistent. */
internal abstract class AndroidSdkConsistencyRule(
    private val field: AndroidSdkField,
) : InspectionRule {
    override val descriptor =
        RuleDescriptor(
            id = field.ruleId,
            title = field.ruleTitle,
            description = field.ruleDescription,
            defaultSeverity = Severity.WARNING,
            titleMessageKey = field.titleMessageKey,
            descriptionMessageKey = field.descriptionMessageKey,
        )

    override fun inspect(
        project: ProjectSnapshot,
        context: RuleContext,
    ): List<org.kairowan.kinspector.core.InspectionIssue> {
        val declaredValues = declaredValues(project)
        if (declaredValues.size <= 1) return emptyList()

        val dominantValue = dominantValue(declaredValues) ?: return emptyList()
        return inconsistentModules(project, dominantValue).map { module ->
            inconsistentAndroidSdkIssue(module, dominantValue)
        }
    }

    private fun declaredValues(project: ProjectSnapshot) =
        androidModules(project)
            .mapNotNull { module -> field.readValue(module.android ?: return@mapNotNull null)?.let { value -> value to module } }
            .groupBy(keySelector = { it.first }, valueTransform = { it.second })

    private fun dominantValue(declaredValues: Map<Int, List<ModuleSnapshot>>): Int? {
        return declaredValues.maxByOrNull { (_, modules) -> modules.size }?.key
    }

    private fun inconsistentModules(
        project: ProjectSnapshot,
        dominantValue: Int,
    ): List<ModuleSnapshot> {
        return androidModules(project).filter { module ->
            val value = field.readValue(module.android ?: return@filter false) ?: return@filter false
            value != dominantValue
        }
    }

    private fun androidModules(project: ProjectSnapshot): List<ModuleSnapshot> {
        return project.modules.filter { it.android != null }
    }

    private fun inconsistentAndroidSdkIssue(
        module: ModuleSnapshot,
        dominantValue: Int,
    ) = issue(
        title = field.issueTitle,
        description =
            "Module ${module.path} uses ${fieldName()} ${field.readValue(module.android!!) ?: dominantValue}, " +
                "while the dominant Android ${fieldName()} is $dominantValue.",
        location = IssueLocation(modulePath = module.path, filePath = module.buildFile),
        suggestion = field.issueSuggestion,
        titleMessage = localizedMessage(field.issueTitleMessageKey),
        descriptionMessage =
            localizedMessage(
                field.issueDescriptionMessageKey,
                "modulePath" to module.path,
                "moduleValue" to (field.readValue(module.android!!) ?: dominantValue),
                "dominantValue" to dominantValue,
            ),
        suggestionMessage = localizedMessage(field.issueSuggestionMessageKey),
    )

    private fun fieldName(): String {
        return when (field.ruleId) {
            "gradle.android-compile-sdk-consistency" -> "compileSdk"
            "gradle.android-min-sdk-consistency" -> "minSdk"
            else -> "targetSdk"
        }
    }
}

/** kariowan: Detects Android modules that diverge from the dominant compileSdk. */
internal class AndroidCompileSdkConsistencyRule : AndroidSdkConsistencyRule(
    AndroidSdkField(
        ruleId = "gradle.android-compile-sdk-consistency",
        ruleTitle = "Inconsistent Android compileSdk",
        ruleDescription = "Detect Android modules whose compileSdk differs from the dominant project setting.",
        titleMessageKey = "rule.gradle.android-compile-sdk-consistency.title",
        descriptionMessageKey = "rule.gradle.android-compile-sdk-consistency.description",
        issueTitle = "Module uses a different compileSdk",
        issueTitleMessageKey = "issue.gradle.android-compile-sdk-consistency.title",
        issueDescriptionMessageKey = "issue.gradle.android-compile-sdk-consistency.description",
        issueSuggestion = "Align compileSdk with the dominant Android convention unless the difference is intentional.",
        issueSuggestionMessageKey = "issue.gradle.android-compile-sdk-consistency.suggestion",
        readValue = AndroidModuleSnapshot::compileSdk,
    ),
)

/** kariowan: Detects Android modules that diverge from the dominant minSdk. */
internal class AndroidMinSdkConsistencyRule : AndroidSdkConsistencyRule(
    AndroidSdkField(
        ruleId = "gradle.android-min-sdk-consistency",
        ruleTitle = "Inconsistent Android minSdk",
        ruleDescription = "Detect Android modules whose minSdk differs from the dominant project setting.",
        titleMessageKey = "rule.gradle.android-min-sdk-consistency.title",
        descriptionMessageKey = "rule.gradle.android-min-sdk-consistency.description",
        issueTitle = "Module uses a different minSdk",
        issueTitleMessageKey = "issue.gradle.android-min-sdk-consistency.title",
        issueDescriptionMessageKey = "issue.gradle.android-min-sdk-consistency.description",
        issueSuggestion = "Align minSdk with the dominant Android convention unless the difference is intentional.",
        issueSuggestionMessageKey = "issue.gradle.android-min-sdk-consistency.suggestion",
        readValue = AndroidModuleSnapshot::minSdk,
    ),
)

/** kariowan: Detects Android modules that diverge from the dominant targetSdk. */
internal class AndroidTargetSdkConsistencyRule : AndroidSdkConsistencyRule(
    AndroidSdkField(
        ruleId = "gradle.android-target-sdk-consistency",
        ruleTitle = "Inconsistent Android targetSdk",
        ruleDescription = "Detect Android modules whose targetSdk differs from the dominant project setting.",
        titleMessageKey = "rule.gradle.android-target-sdk-consistency.title",
        descriptionMessageKey = "rule.gradle.android-target-sdk-consistency.description",
        issueTitle = "Module uses a different targetSdk",
        issueTitleMessageKey = "issue.gradle.android-target-sdk-consistency.title",
        issueDescriptionMessageKey = "issue.gradle.android-target-sdk-consistency.description",
        issueSuggestion = "Align targetSdk with the dominant Android convention unless the difference is intentional.",
        issueSuggestionMessageKey = "issue.gradle.android-target-sdk-consistency.suggestion",
        readValue = AndroidModuleSnapshot::targetSdk,
    ),
)

/** kariowan: Flags modules that declare kapt dependencies without applying the kapt plugin. */
internal class KaptDependencyWithoutPluginRule : InspectionRule {
    override val descriptor =
        RuleDescriptor(
            id = "gradle.kapt-dependency-without-plugin",
            title = "KAPT dependency without kapt plugin",
            description = "Detect modules that use kapt dependencies but do not apply org.jetbrains.kotlin.kapt.",
            defaultSeverity = Severity.ERROR,
            titleMessageKey = "rule.gradle.kapt-dependency-without-plugin.title",
            descriptionMessageKey = "rule.gradle.kapt-dependency-without-plugin.description",
        )

    override fun inspect(project: ProjectSnapshot, context: RuleContext) =
        project.modules
            .filter { "kapt" in it.dependencyBuckets && "org.jetbrains.kotlin.kapt" !in it.pluginIds }
            .map(::kaptWithoutPluginIssue)

    private fun kaptWithoutPluginIssue(module: ModuleSnapshot) =
        issue(
            title = "Module uses kapt dependencies without kapt plugin",
            description = "Module ${module.path} declares kapt(...) dependencies but does not apply org.jetbrains.kotlin.kapt.",
            location = IssueLocation(modulePath = module.path, filePath = module.buildFile),
            suggestion = "Apply org.jetbrains.kotlin.kapt or move annotation processors to the intended dependency bucket.",
            titleMessage = localizedMessage("issue.gradle.kapt-dependency-without-plugin.title"),
            descriptionMessage = localizedMessage("issue.gradle.kapt-dependency-without-plugin.description", "modulePath" to module.path),
            suggestionMessage = localizedMessage("issue.gradle.kapt-dependency-without-plugin.suggestion"),
        )
}

/** kariowan: Flags modules that declare ksp dependencies without applying the KSP plugin. */
internal class KspDependencyWithoutPluginRule : InspectionRule {
    override val descriptor =
        RuleDescriptor(
            id = "gradle.ksp-dependency-without-plugin",
            title = "KSP dependency without KSP plugin",
            description = "Detect modules that use ksp dependencies but do not apply com.google.devtools.ksp.",
            defaultSeverity = Severity.ERROR,
            titleMessageKey = "rule.gradle.ksp-dependency-without-plugin.title",
            descriptionMessageKey = "rule.gradle.ksp-dependency-without-plugin.description",
        )

    override fun inspect(project: ProjectSnapshot, context: RuleContext) =
        project.modules
            .filter { "ksp" in it.dependencyBuckets && "com.google.devtools.ksp" !in it.pluginIds }
            .map(::kspWithoutPluginIssue)

    private fun kspWithoutPluginIssue(module: ModuleSnapshot) =
        issue(
            title = "Module uses ksp dependencies without KSP plugin",
            description = "Module ${module.path} declares ksp(...) dependencies but does not apply com.google.devtools.ksp.",
            location = IssueLocation(modulePath = module.path, filePath = module.buildFile),
            suggestion = "Apply com.google.devtools.ksp or move annotation processors to the intended dependency bucket.",
            titleMessage = localizedMessage("issue.gradle.ksp-dependency-without-plugin.title"),
            descriptionMessage = localizedMessage("issue.gradle.ksp-dependency-without-plugin.description", "modulePath" to module.path),
            suggestionMessage = localizedMessage("issue.gradle.ksp-dependency-without-plugin.suggestion"),
        )
}

/** kariowan: Flags modules that mix kapt and ksp because migrations are easier to govern when explicit. */
internal class MixedAnnotationProcessingRule : InspectionRule {
    override val descriptor =
        RuleDescriptor(
            id = "gradle.annotation-processing-mixed",
            title = "Mixed annotation processing model",
            description = "Detect modules that mix kapt and ksp in the same Gradle module.",
            defaultSeverity = Severity.WARNING,
            titleMessageKey = "rule.gradle.annotation-processing-mixed.title",
            descriptionMessageKey = "rule.gradle.annotation-processing-mixed.description",
        )

    override fun inspect(project: ProjectSnapshot, context: RuleContext) =
        project.modules
            .filter { "kapt" in it.dependencyBuckets && "ksp" in it.dependencyBuckets }
            .map(::mixedAnnotationProcessingIssue)

    private fun mixedAnnotationProcessingIssue(module: ModuleSnapshot) =
        issue(
            title = "Module mixes kapt and ksp",
            description = "Module ${module.path} declares both kapt(...) and ksp(...) dependencies.",
            location = IssueLocation(modulePath = module.path, filePath = module.buildFile),
            suggestion = "Converge on one annotation processing path per module unless the mixed setup is explicitly intentional and documented.",
            titleMessage = localizedMessage("issue.gradle.annotation-processing-mixed.title"),
            descriptionMessage = localizedMessage("issue.gradle.annotation-processing-mixed.description", "modulePath" to module.path),
            suggestionMessage = localizedMessage("issue.gradle.annotation-processing-mixed.suggestion"),
        )
}

/** kariowan: Flags Android modules that pull in Compose UI artifacts without enabling compose build features. */
internal class ComposeDependenciesWithoutComposeRule : InspectionRule {
    override val descriptor =
        RuleDescriptor(
            id = "gradle.compose-dependencies-without-compose",
            title = "Compose dependencies without compose enabled",
            description = "Detect Android modules that depend on Compose artifacts while compose build features are disabled.",
            defaultSeverity = Severity.ERROR,
            titleMessageKey = "rule.gradle.compose-dependencies-without-compose.title",
            descriptionMessageKey = "rule.gradle.compose-dependencies-without-compose.description",
        )

    override fun inspect(project: ProjectSnapshot, context: RuleContext) =
        project.modules
            .filter(::usesComposeWithoutComposeEnabled)
            .map(::composeWithoutComposeIssue)

    private fun usesComposeWithoutComposeEnabled(module: ModuleSnapshot): Boolean {
        val android = module.android ?: return false
        if (android.composeEnabled) return false
        return module.externalDependencies.any(::isComposeCoordinate) || module.dependencyAliases.any(::isComposeAlias)
    }

    private fun composeWithoutComposeIssue(module: ModuleSnapshot) =
        issue(
            title = "Module uses Compose dependencies without compose enabled",
            description = "Module ${module.path} depends on Compose UI artifacts but compose build features are disabled.",
            location = IssueLocation(modulePath = module.path, filePath = module.buildFile),
            suggestion = "Enable compose build features for the Android module or remove the Compose UI dependencies if they are no longer needed.",
            titleMessage = localizedMessage("issue.gradle.compose-dependencies-without-compose.title"),
            descriptionMessage = localizedMessage("issue.gradle.compose-dependencies-without-compose.description", "modulePath" to module.path),
            suggestionMessage = localizedMessage("issue.gradle.compose-dependencies-without-compose.suggestion"),
        )

    private fun isComposeCoordinate(coordinate: String): Boolean {
        return coordinate.startsWith("androidx.compose.") || coordinate.startsWith("androidx.activity:activity-compose")
    }

    private fun isComposeAlias(alias: String): Boolean {
        return ".compose" in alias || alias.contains("activity.compose")
    }
}
