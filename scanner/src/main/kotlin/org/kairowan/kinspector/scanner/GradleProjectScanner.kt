package org.kairowan.kinspector.scanner

import org.kairowan.kinspector.core.AndroidModuleSnapshot
import org.kairowan.kinspector.core.IncludedBuildSnapshot
import org.kairowan.kinspector.core.KInspectorConfig
import org.kairowan.kinspector.core.ModuleSnapshot
import org.kairowan.kinspector.core.PrecompiledScriptPluginSnapshot
import org.kairowan.kinspector.core.ProjectScanner
import org.kairowan.kinspector.core.ProjectSnapshot
import org.kairowan.kinspector.core.ScanRequest
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.name
import kotlin.io.path.readText

private data class ModuleBuildSnapshot(
    val file: Path?,
    val text: String,
)

/** kariowan: Gradle-oriented scanner that converts project files into a normalized ProjectSnapshot. */
class GradleProjectScanner : ProjectScanner {
    override fun scan(request: ScanRequest, config: KInspectorConfig): ProjectSnapshot {
        val root = request.projectDir.toAbsolutePath().normalize()
        val settingsFile = GradleSettingsParser.resolveSettingsFile(root)
        val settingsText = settingsFile?.readText().orEmpty()
        val versionCatalogs = GradleSettingsParser.parseVersionCatalogs(root, settingsText)
        val versionCatalogIndex = VersionCatalogIndex(versionCatalogs)
        val modulePaths = GradleSettingsParser.collectModulePaths(settingsText)
        val projectDirOverrides = GradleSettingsParser.parseProjectDirOverrides(settingsText)

        return ProjectSnapshot(
            name = GradleSettingsParser.resolveProjectName(root, settingsText),
            rootDirectory = root.invariantSeparatorsPathString,
            modules = scanModules(root, modulePaths, projectDirOverrides, config, versionCatalogIndex),
            versionCatalogs = versionCatalogs.sortedBy { it.name },
            includedBuilds = parseIncludedBuilds(root, settingsText).sortedBy { it.directory },
        )
    }

    private fun scanModules(
        root: Path,
        modulePaths: Set<String>,
        projectDirOverrides: Map<String, String>,
        config: KInspectorConfig,
        versionCatalogIndex: VersionCatalogIndex,
    ): List<ModuleSnapshot> {
        return modulePaths.map { modulePath ->
            parseModule(
                root = root,
                modulePath = modulePath,
                overriddenDirectory = projectDirOverrides[modulePath],
                config = config,
                versionCatalogIndex = versionCatalogIndex,
            )
        }.sortedBy { it.path }
    }

    private fun parseModule(
        root: Path,
        modulePath: String,
        overriddenDirectory: String?,
        config: KInspectorConfig,
        versionCatalogIndex: VersionCatalogIndex,
    ): ModuleSnapshot {
        val directory = resolveModuleDirectory(root, modulePath, overriddenDirectory)
        val build = loadBuild(directory)
        val kotlinSourceFiles = ModuleSourceScanner.findKotlinFiles(root, directory)
        val pluginIds = GradleBuildParser.parsePluginIds(build.text, versionCatalogIndex)

        return ModuleSnapshot(
            path = modulePath,
            name = resolveModuleName(root, modulePath),
            directory = directory.invariantSeparatorsPathString,
            buildFile = build.file?.invariantSeparatorsPathString,
            layer = config.architecture.moduleLayerOverrides[modulePath] ?: GradleBuildParser.inferLayer(modulePath),
            packageNames = ModuleSourceScanner.parsePackageNames(kotlinSourceFiles),
            pluginIds = pluginIds,
            conventionPlugins = pluginIds.filter(GradleBuildParser::isConventionPlugin),
            projectDependencies = GradleBuildParser.parseProjectDependencies(build.text),
            externalDependencies = GradleBuildParser.parseExternalDependencies(build.text, versionCatalogIndex),
            dependencyAliases = GradleBuildParser.parseDependencyAliases(build.text, versionCatalogIndex),
            dependencyBuckets = GradleBuildParser.parseDependencyBuckets(build.text),
            kotlinSourceFiles = kotlinSourceFiles,
            jvmToolchain = GradleBuildParser.parseJvmToolchain(build.text),
            android = GradleBuildParser.parseAndroidModule(build.text, versionCatalogIndex),
        )
    }

    private fun resolveModuleDirectory(
        root: Path,
        modulePath: String,
        overriddenDirectory: String?,
    ): Path {
        // kariowan: Settings-level projectDir overrides must win over the conventional :a:b -> a/b mapping,
        // otherwise legacy or relocated modules resolve to the wrong directory and poison the whole scan.
        return when {
            modulePath == ":" -> root
            overriddenDirectory != null -> root.resolve(overriddenDirectory).normalize()
            else -> root.resolve(modulePath.trim(':').replace(':', '/')).normalize()
        }
    }

    private fun resolveModuleName(root: Path, modulePath: String): String {
        return if (modulePath == ":") root.name else modulePath.substringAfterLast(':')
    }

    private fun loadBuild(directory: Path): ModuleBuildSnapshot {
        val buildFile = resolveBuildFile(directory)
        return ModuleBuildSnapshot(
            file = buildFile,
            text = buildFile?.readText().orEmpty(),
        )
    }

    private fun resolveBuildFile(directory: Path): Path? {
        return sequenceOf(
            directory.resolve("build.gradle.kts"),
            directory.resolve("build.gradle"),
        ).firstOrNull { it.exists() }
    }

    private fun parseIncludedBuilds(
        root: Path,
        settingsText: String,
    ): List<IncludedBuildSnapshot> {
        return GradleSettingsParser.includedBuildDirectories(root, settingsText).map(::parseIncludedBuild)
    }

    private fun parseIncludedBuild(directory: Path): IncludedBuildSnapshot {
        return IncludedBuildSnapshot(
            name = GradleSettingsParser.resolveIncludedBuildName(directory),
            directory = directory.toAbsolutePath().normalize().invariantSeparatorsPathString,
            precompiledScriptPlugins = ModuleSourceScanner.parsePrecompiledScriptPlugins(directory),
        )
    }
}
