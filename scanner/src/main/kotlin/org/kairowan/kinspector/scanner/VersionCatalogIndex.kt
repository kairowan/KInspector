package org.kairowan.kinspector.scanner

import org.kairowan.kinspector.core.VersionCatalogSnapshot

/** kariowan: Alias resolution is centralized because multiple Gradle parsers need the same catalog semantics. */
internal class VersionCatalogIndex(
    catalogs: List<VersionCatalogSnapshot>,
) {
    private val catalogsByName = catalogs.associateBy { it.name }
    val catalogNames: Set<String> = catalogsByName.keys

    fun resolvePlugin(aliasReference: String): String? {
        val match = GradleScanPatterns.pluginAliasReferenceRegex.matchEntire(aliasReference) ?: return null
        val catalogName = match.groupValues[1]
        val alias = accessorToAlias(match.groupValues[2])
        return catalogsByName[catalogName]
            ?.plugins
            ?.firstOrNull { it.alias == alias }
            ?.pluginId
    }

    fun resolveLibraries(aliasReference: String): List<String> {
        val match = GradleScanPatterns.dependencyAliasReferenceRegex.matchEntire(aliasReference) ?: return emptyList()
        val catalog = catalogsByName[match.groupValues[1]] ?: return emptyList()
        val bundleAccessor = match.groupValues[2]
        val rawAccessor = match.groupValues[3]

        return when {
            bundleAccessor.isNotBlank() -> resolveBundleCoordinates(catalog, accessorToAlias(bundleAccessor))
            else -> resolveDirectAliasCoordinates(catalog, accessorToAlias(rawAccessor))
        }
    }

    fun version(
        catalogName: String,
        alias: String,
    ): String? {
        return catalogsByName[catalogName]?.versions?.get(alias)
    }

    private fun resolveDirectAliasCoordinates(
        catalog: VersionCatalogSnapshot,
        alias: String,
    ): List<String> {
        catalog.libraries.firstOrNull { it.alias == alias }?.let { return listOf(it.coordinate) }
        return resolveBundleCoordinates(catalog, alias)
    }

    private fun resolveBundleCoordinates(
        catalog: VersionCatalogSnapshot,
        bundleAlias: String,
    ): List<String> {
        val bundle = catalog.bundles.firstOrNull { it.alias == bundleAlias } ?: return emptyList()
        return bundle.libraryAliases.mapNotNull { bundledAlias ->
            catalog.libraries.firstOrNull { it.alias == bundledAlias }?.coordinate
        }
    }

    private fun accessorToAlias(accessor: String): String {
        return accessor.split('.').filter { it.isNotBlank() }.joinToString("-")
    }
}
