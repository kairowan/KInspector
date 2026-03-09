package org.kairowan.kinspector.scanner

import org.kairowan.kinspector.core.AndroidModuleSnapshot

/** kariowan: Build file parsing lives here so dependency/plugin heuristics stay reusable and testable. */
internal object GradleBuildParser {
    fun parsePluginIds(
        buildText: String,
        versionCatalogIndex: VersionCatalogIndex,
    ): List<String> {
        val pluginsBlock = extractPluginsBlock(buildText)
        return linkedSetOf<String>().apply {
            GradleScanPatterns.pluginIdRegex.findAll(pluginsBlock).forEach { add(it.groupValues[1]) }
            GradleScanPatterns.kotlinPluginRegex.findAll(pluginsBlock).forEach {
                add("org.jetbrains.kotlin.${it.groupValues[1]}")
            }
            GradleScanPatterns.aliasPluginRegex.findAll(pluginsBlock).forEach { match ->
                val aliasRef = match.groupValues[1].trim()
                add(versionCatalogIndex.resolvePlugin(aliasRef) ?: "alias:$aliasRef")
            }
        }.toList()
    }

    fun parseProjectDependencies(buildText: String): List<String> {
        return linkedSetOf<String>().apply {
            GradleScanPatterns.quotedProjectDependencyRegex.findAll(buildText).forEach { add(it.groupValues[1]) }
            GradleScanPatterns.typesafeProjectDependencyRegex.findAll(buildText).forEach { match ->
                add(typesafeProjectPath(match.groupValues[1]))
            }
        }.toList()
    }

    fun parseExternalDependencies(
        buildText: String,
        versionCatalogIndex: VersionCatalogIndex,
    ): List<String> {
        return linkedSetOf<String>().apply {
            GradleScanPatterns.externalDependencyRegex.findAll(buildText).forEach { add(it.groupValues[1]) }
            GradleScanPatterns.dependencyAliasRegex.findAll(buildText).forEach { match ->
                val aliasRef = match.groupValues[1]
                resolveDependencyAliasCoordinates(aliasRef, versionCatalogIndex).forEach(::add)
            }
        }.toList().sorted()
    }

    fun parseDependencyAliases(
        buildText: String,
        versionCatalogIndex: VersionCatalogIndex,
    ): List<String> {
        val catalogNames = versionCatalogIndex.catalogNames
        return GradleScanPatterns.dependencyAliasRegex.findAll(buildText)
            .map { it.groupValues[1] }
            .filter { reference -> catalogNames.any { catalog -> reference.startsWith("$catalog.") } }
            .distinct()
            .sorted()
            .toList()
    }

    fun parseDependencyBuckets(buildText: String): List<String> {
        return GradleScanPatterns.dependencyBucketRegex.findAll(buildText)
            .map { it.groupValues[1] }
            .distinct()
            .sorted()
            .toList()
    }

    fun parseJvmToolchain(buildText: String): String? {
        return GradleScanPatterns.toolchainRegex.find(buildText)?.groupValues?.get(1)
            ?: GradleScanPatterns.javaLanguageRegex.find(buildText)?.groupValues?.get(1)
    }

    fun parseAndroidModule(
        buildText: String,
        versionCatalogIndex: VersionCatalogIndex,
    ): AndroidModuleSnapshot? {
        if (!looksLikeAndroidModule(buildText)) return null

        return AndroidModuleSnapshot(
            namespace = GradleScanPatterns.namespaceRegex.find(buildText)?.groupValues?.get(1),
            compileSdk = resolveAndroidConfigValue(buildText, GradleScanPatterns.androidCompileSdkRegex, versionCatalogIndex),
            minSdk = resolveAndroidConfigValue(buildText, GradleScanPatterns.androidMinSdkRegex, versionCatalogIndex),
            targetSdk = resolveAndroidConfigValue(buildText, GradleScanPatterns.androidTargetSdkRegex, versionCatalogIndex),
            composeEnabled = GradleScanPatterns.composeRegex.containsMatchIn(buildText),
        )
    }

    fun inferLayer(modulePath: String): String {
        if (modulePath == ":") return "root"

        val segments =
            modulePath.trim(':')
                .split(':')
                .map { it.lowercase() }
                .filter { it.isNotBlank() }

        return when {
            segments.any { it == "app" } -> "app"
            segments.any { it == "feature" || it.startsWith("feature") } -> "feature"
            segments.any { it == "presentation" || it == "ui" } -> "presentation"
            segments.any { it == "domain" } -> "domain"
            segments.any { it in setOf("data", "datasource", "database", "network", "cache", "repo", "repository") } -> "data"
            segments.any { it in setOf("core", "common", "shared", "foundation", "base") } -> "core"
            else -> "other"
        }
    }

    fun isConventionPlugin(pluginId: String): Boolean {
        return pluginId !in GradleScanPatterns.standardPluginIds &&
            GradleScanPatterns.standardPluginPrefixes.none { prefix -> pluginId.startsWith(prefix) } &&
            !pluginId.startsWith("alias:")
    }

    private fun extractPluginsBlock(buildText: String): String {
        val start = Regex("""\bplugins\s*\{""").find(buildText)?.range?.first ?: return ""
        val openBrace = buildText.indexOf('{', start)
        if (openBrace < 0) return ""

        var depth = 0
        for (index in openBrace until buildText.length) {
            when (buildText[index]) {
                '{' -> depth += 1
                '}' -> {
                    depth -= 1
                    if (depth == 0) {
                        return buildText.substring(openBrace + 1, index)
                    }
                }
            }
        }
        return ""
    }

    private fun typesafeProjectPath(accessor: String): String {
        return accessor
            .split('.')
            .filter { it.isNotBlank() }
            .joinToString(separator = ":", prefix = ":")
    }

    private fun resolveDependencyAliasCoordinates(
        aliasRef: String,
        versionCatalogIndex: VersionCatalogIndex,
    ): List<String> {
        return versionCatalogIndex.resolveLibraries(aliasRef).ifEmpty { listOf("alias:$aliasRef") }
    }

    private fun looksLikeAndroidModule(buildText: String): Boolean {
        return "com.android." in buildText || "android {" in buildText
    }

    private fun resolveAndroidConfigValue(
        buildText: String,
        regex: Regex,
        versionCatalogIndex: VersionCatalogIndex,
    ): Int? {
        val rawValue = regex.find(buildText)?.groupValues?.get(1) ?: return null
        return resolveAndroidInt(rawValue, versionCatalogIndex)
    }

    private fun resolveAndroidInt(
        rawValue: String,
        versionCatalogIndex: VersionCatalogIndex,
    ): Int? {
        val trimmed = rawValue.trim().removeSuffix(",")
        trimmed.toIntOrNull()?.let { return it }

        val match = GradleScanPatterns.versionAccessorRegex.matchEntire(trimmed) ?: return null
        val catalogName = match.groupValues[1]
        val alias = match.groupValues[2].replace('.', '-')
        return versionCatalogIndex.version(catalogName, alias)?.toIntOrNull()
    }
}
