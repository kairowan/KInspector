package org.kairowan.kinspector.scanner

import org.kairowan.kinspector.core.PrecompiledScriptPluginSnapshot
import org.kairowan.kinspector.core.SourceFileRef
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.extension
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.isDirectory
import kotlin.io.path.readText
import kotlin.streams.asSequence

/** kariowan: Source scanning stays separate from Gradle parsing so file traversal policies remain explicit. */
internal object ModuleSourceScanner {
    fun findKotlinFiles(root: Path, moduleDir: Path): List<SourceFileRef> {
        val sourceDir = moduleDir.resolve("src")
        if (!moduleDir.exists() || !moduleDir.isDirectory()) return emptyList()
        if (!sourceDir.exists() || !sourceDir.isDirectory()) return emptyList()

        return Files.walk(sourceDir).use { paths ->
            paths.asSequence()
                .filter(::isKotlinSourceFile)
                .filter { file -> isInspectableSourceFile(moduleDir, file) }
                .map { file -> toSourceFileRef(root, file) }
                .sortedBy { it.relativePath }
                .toList()
        }
    }

    fun parsePackageNames(sourceFiles: List<SourceFileRef>): List<String> {
        return sourceFiles.asSequence()
            .mapNotNull { sourceFile ->
                GradleScanPatterns.packageRegex.find(Path.of(sourceFile.path).readText())?.groupValues?.get(1)
            }
            .distinct()
            .sorted()
            .toList()
    }

    fun parsePrecompiledScriptPlugins(directory: Path): List<PrecompiledScriptPluginSnapshot> {
        if (!directory.exists() || !directory.isDirectory()) return emptyList()

        return precompiledPluginRoots(directory)
            .flatMap { sourceRoot -> scanPrecompiledPluginRoot(sourceRoot).asSequence() }
            .distinctBy { it.pluginId }
            .sortedBy { it.pluginId }
            .toList()
    }

    private fun precompiledPluginRoots(directory: Path): Sequence<Path> {
        // kariowan: Gradle only materializes precompiled script plugins from src/main/{kotlin,groovy}
        // inside an included build, so scanning broader roots would mostly create false positives.
        return sequenceOf(
            directory.resolve("src/main/kotlin"),
            directory.resolve("src/main/groovy"),
        ).filter { it.exists() && it.isDirectory() }
    }

    private fun scanPrecompiledPluginRoot(sourceRoot: Path): List<PrecompiledScriptPluginSnapshot> {
        return Files.walk(sourceRoot).use { paths ->
            paths.asSequence()
                .filter(::isPrecompiledScriptFile)
                .mapNotNull { script ->
                    derivePrecompiledPluginId(sourceRoot, script)?.let { pluginId ->
                        PrecompiledScriptPluginSnapshot(
                            pluginId = pluginId,
                            sourceFile = script.toAbsolutePath().normalize().invariantSeparatorsPathString,
                        )
                    }
                }
                .toList()
        }
    }

    private fun isPrecompiledScriptFile(file: Path): Boolean {
        if (!Files.isRegularFile(file)) return false
        val name = file.fileName.toString()
        return name.endsWith(".gradle.kts") || name.endsWith(".gradle")
    }

    private fun derivePrecompiledPluginId(
        sourceRoot: Path,
        script: Path,
    ): String? {
        val content = script.readText()
        val packageName = GradleScanPatterns.packageRegex.find(content)?.groupValues?.get(1)
        val relative = sourceRoot.relativize(script).invariantSeparatorsPathString
        val normalizedName =
            relative
                .removeSuffix(".gradle.kts")
                .removeSuffix(".gradle")
                .replace('/', '.')

        val rawPluginId =
            if (packageName.isNullOrBlank()) {
                normalizedName
            } else {
                // kariowan: A declared package becomes part of the published plugin id, which is why we
                // cannot derive the id from the relative script path alone.
                "$packageName.${script.fileName.toString().removeSuffix(".gradle.kts").removeSuffix(".gradle")}"
            }

        return rawPluginId.takeIf { it.isNotBlank() }
    }

    private fun isKotlinSourceFile(file: Path): Boolean {
        return Files.isRegularFile(file) && file.extension == "kt"
    }

    private fun isInspectableSourceFile(moduleDir: Path, file: Path): Boolean {
        val relative = moduleDir.relativize(file).invariantSeparatorsPathString.split('/')
        return relative.size >= 3 && relative[0] == "src" && relative[2] in GradleScanPatterns.sourceLanguageDirectories
    }

    private fun toSourceFileRef(
        root: Path,
        file: Path,
    ): SourceFileRef {
        val normalized = file.toAbsolutePath().normalize()
        return SourceFileRef(
            path = normalized.invariantSeparatorsPathString,
            relativePath = root.relativize(normalized).invariantSeparatorsPathString,
            sizeBytes = Files.size(file),
        )
    }
}
