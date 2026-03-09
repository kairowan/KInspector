package org.kairowan.kinspector.core

import kotlinx.serialization.Serializable

/** kariowan: Lightweight source file reference stored on module snapshots for secondary analyses. */
@Serializable
data class SourceFileRef(
    val path: String,
    val relativePath: String,
    val sizeBytes: Long,
)

/** kariowan: Android-specific module metadata extracted from Gradle configuration. */
@Serializable
data class AndroidModuleSnapshot(
    val namespace: String? = null,
    val compileSdk: Int? = null,
    val minSdk: Int? = null,
    val targetSdk: Int? = null,
    val composeEnabled: Boolean = false,
)

/** kariowan: Resolved library alias from a Gradle version catalog. */
@Serializable
data class VersionCatalogLibrary(
    val alias: String,
    val coordinate: String,
)

/** kariowan: Resolved plugin alias from a Gradle version catalog. */
@Serializable
data class VersionCatalogPlugin(
    val alias: String,
    val pluginId: String,
    val version: String? = null,
)

/** kariowan: Bundle alias from a Gradle version catalog with the library aliases it expands to. */
@Serializable
data class VersionCatalogBundle(
    val alias: String,
    val libraryAliases: List<String>,
)

/** kariowan: Full parsed snapshot of one version catalog file. */
@Serializable
data class VersionCatalogSnapshot(
    val name: String,
    val sourceFile: String,
    val versions: Map<String, String> = emptyMap(),
    val libraries: List<VersionCatalogLibrary> = emptyList(),
    val plugins: List<VersionCatalogPlugin> = emptyList(),
    val bundles: List<VersionCatalogBundle> = emptyList(),
)

/** kariowan: Precompiled script plugin discovered inside an included build. */
@Serializable
data class PrecompiledScriptPluginSnapshot(
    val pluginId: String,
    val sourceFile: String,
)

/** kariowan: Included build metadata plus any precompiled plugins it contributes. */
@Serializable
data class IncludedBuildSnapshot(
    val name: String,
    val directory: String,
    val precompiledScriptPlugins: List<PrecompiledScriptPluginSnapshot> = emptyList(),
)

/** kariowan: Single module snapshot used as the main fact source for rules and reports. */
@Serializable
data class ModuleSnapshot(
    val path: String,
    val name: String,
    val directory: String,
    val buildFile: String? = null,
    val layer: String,
    val packageNames: List<String> = emptyList(),
    val pluginIds: List<String> = emptyList(),
    val conventionPlugins: List<String> = emptyList(),
    val projectDependencies: List<String> = emptyList(),
    val externalDependencies: List<String> = emptyList(),
    val dependencyAliases: List<String> = emptyList(),
    val dependencyBuckets: List<String> = emptyList(),
    val kotlinSourceFiles: List<SourceFileRef> = emptyList(),
    val jvmToolchain: String? = null,
    val android: AndroidModuleSnapshot? = null,
)

/** kariowan: Full static project snapshot produced by the scanner before any policy is applied. */
@Serializable
data class ProjectSnapshot(
    val name: String,
    val rootDirectory: String,
    val modules: List<ModuleSnapshot>,
    val versionCatalogs: List<VersionCatalogSnapshot> = emptyList(),
    val includedBuilds: List<IncludedBuildSnapshot> = emptyList(),
)
