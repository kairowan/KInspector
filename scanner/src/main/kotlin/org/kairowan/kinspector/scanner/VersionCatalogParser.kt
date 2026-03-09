package org.kairowan.kinspector.scanner

import org.kairowan.kinspector.core.VersionCatalogBundle
import org.kairowan.kinspector.core.VersionCatalogLibrary
import org.kairowan.kinspector.core.VersionCatalogPlugin
import org.kairowan.kinspector.core.VersionCatalogSnapshot
import org.tomlj.Toml
import org.tomlj.TomlParseResult
import org.tomlj.TomlTable
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.readText

/** kariowan: Parses Gradle version catalog TOML files into normalized snapshot objects. */
internal object VersionCatalogParser {
    fun parse(
        name: String,
        file: Path,
    ): VersionCatalogSnapshot? {
        if (!file.exists()) return null

        val parsed = Toml.parse(file.readText())
        if (parsed.hasErrors()) return null

        val versions = parseVersions(parsed)

        return VersionCatalogSnapshot(
            name = name,
            sourceFile = file.toAbsolutePath().normalize().invariantSeparatorsPathString,
            versions = versions,
            libraries = parseLibraries(parsed, versions).sortedBy { it.alias },
            plugins = parsePlugins(parsed, versions).sortedBy { it.alias },
            bundles = parseBundles(parsed).sortedBy { it.alias },
        )
    }

    private fun parseVersions(parsed: TomlParseResult): Map<String, String> {
        val table = parsed.getTable("versions") ?: return emptyMap()
        return table.keySet().associateWith { key -> table.getString(key) ?: table.get(key)?.toString().orEmpty() }
    }

    private fun parseLibraries(
        parsed: TomlParseResult,
        versions: Map<String, String>,
    ): List<VersionCatalogLibrary> {
        return parseEntries(parsed, "libraries") { alias, value ->
            when (value) {
                is String -> VersionCatalogLibrary(alias = alias, coordinate = value)
                is TomlTable -> parseLibraryTable(alias, value, versions)
                else -> null
            }
        }
    }

    private fun parseLibraryTable(
        alias: String,
        table: TomlTable,
        versions: Map<String, String>,
    ): VersionCatalogLibrary? {
        // kariowan: Version catalog libraries can be declared either as a ready-made `module`
        // coordinate or as separate `group` + `name` fields, so both forms must normalize here.
        val directModule = table.getString("module")
        if (directModule != null) {
            return VersionCatalogLibrary(alias = alias, coordinate = attachVersion(directModule, table, versions))
        }

        val group = table.getString("group")
        val name = table.getString("name")
        if (group != null && name != null) {
            return VersionCatalogLibrary(alias = alias, coordinate = attachVersion("$group:$name", table, versions))
        }

        return null
    }

    private fun parsePlugins(
        parsed: TomlParseResult,
        versions: Map<String, String>,
    ): List<VersionCatalogPlugin> {
        return parseEntries(parsed, "plugins") { alias, value ->
            parsePlugin(alias, value, versions)
        }
    }

    private fun parsePlugin(
        alias: String,
        value: Any?,
        versions: Map<String, String>,
    ): VersionCatalogPlugin? {
        val table = value as? TomlTable ?: return null
        val pluginId = table.getString("id") ?: return null
        return VersionCatalogPlugin(
            alias = alias,
            pluginId = pluginId,
            version = resolveVersion(table, versions),
        )
    }

    private fun parseBundles(parsed: TomlParseResult): List<VersionCatalogBundle> {
        return parseEntries(parsed, "bundles") { alias, value ->
            val array = value as? org.tomlj.TomlArray ?: return@parseEntries null
            VersionCatalogBundle(
                alias = alias,
                libraryAliases = array.toList().map { it.toString() },
            )
        }
    }

    private fun <T> parseEntries(
        parsed: TomlParseResult,
        tableName: String,
        entryParser: (alias: String, value: Any?) -> T?,
    ): List<T> {
        val table = parsed.getTable(tableName) ?: return emptyList()
        return table.keySet().mapNotNull { alias ->
            entryParser(alias, table.get(alias))
        }
    }

    private fun attachVersion(
        baseCoordinate: String,
        table: TomlTable,
        versions: Map<String, String>,
    ): String {
        val resolvedVersion = resolveVersion(table, versions)
        // kariowan: Some catalogs already carry a fully qualified coordinate with version.
        // Only append a version when the coordinate still has the usual group:name shape.
        return if (resolvedVersion.isNullOrBlank() || baseCoordinate.count { it == ':' } >= 2) {
            baseCoordinate
        } else {
            "$baseCoordinate:$resolvedVersion"
        }
    }

    private fun resolveVersion(
        table: TomlTable,
        versions: Map<String, String>,
    ): String? {
        val versionValue = table.get("version") ?: return null
        if (versionValue is String) return versionValue
        if (versionValue is TomlTable) {
            val ref = versionValue.getString("ref") ?: return null
            return versions[ref]
        }

        return null
    }
}
