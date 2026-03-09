package org.kairowan.kinspector.scanner

import org.kairowan.kinspector.core.VersionCatalogSnapshot
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.readText

/** kariowan: Settings parsing is isolated so module discovery rules do not sprawl through the scanner entrypoint. */
internal object GradleSettingsParser {
    fun resolveSettingsFile(root: Path): Path? {
        return sequenceOf(
            root.resolve("settings.gradle.kts"),
            root.resolve("settings.gradle"),
        ).firstOrNull { it.exists() }
    }

    fun resolveProjectName(root: Path, settingsText: String): String {
        return GradleScanPatterns.rootNameRegex.find(settingsText)?.groupValues?.get(1)
            ?: root.fileName?.toString().orEmpty().ifBlank { "UnnamedProject" }
    }

    fun collectModulePaths(settingsText: String): Set<String> {
        return linkedSetOf<String>().apply {
            add(":")
            addAll(parseIncludedModules(settingsText))
        }
    }

    fun parseProjectDirOverrides(settingsText: String): Map<String, String> {
        return GradleScanPatterns.projectDirRegex.findAll(settingsText)
            .associate { it.groupValues[1] to it.groupValues[2] }
    }

    fun parseVersionCatalogs(root: Path, settingsText: String): List<VersionCatalogSnapshot> {
        return versionCatalogSources(root, settingsText)
            .mapNotNull { (name, file) -> VersionCatalogParser.parse(name, file) }
    }

    fun includedBuildDirectories(root: Path, settingsText: String): List<Path> {
        return GradleScanPatterns.includeBuildRegex.findAll(settingsText)
            .map { match -> root.resolve(match.groupValues[1]).normalize() }
            .distinct()
            .toList()
    }

    fun resolveIncludedBuildName(directory: Path): String {
        val settingsText = resolveSettingsFile(directory)?.readText().orEmpty()
        return GradleScanPatterns.rootNameRegex.find(settingsText)?.groupValues?.get(1)
            ?: directory.fileName?.toString().orEmpty().ifBlank { directory.invariantSeparatorsPathString }
    }

    private fun parseIncludedModules(settingsText: String): Set<String> {
        return GradleScanPatterns.includeRegex.findAll(settingsText)
            .flatMap { match ->
                GradleScanPatterns.quotedValueRegex.findAll(match.groupValues[1]).map { quoted -> quoted.groupValues[1] }
            }
            .toCollection(linkedSetOf())
    }

    private fun versionCatalogSources(root: Path, settingsText: String): Map<String, Path> {
        val standardCatalog = root.resolve("gradle/libs.versions.toml")
        val configuredCatalogs =
            GradleScanPatterns.versionCatalogDeclarationRegex.findAll(settingsText)
                .map { match -> match.groupValues[1] to root.resolve(match.groupValues[2]).normalize() }
                .toList()

        return linkedMapOf<String, Path>().apply {
            if (standardCatalog.exists()) {
                put("libs", standardCatalog)
            }
            configuredCatalogs.forEach { (name, path) -> put(name, path) }
        }
    }
}
