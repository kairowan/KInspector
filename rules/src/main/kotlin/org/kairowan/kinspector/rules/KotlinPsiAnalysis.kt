@file:OptIn(org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi::class)

package org.kairowan.kinspector.rules

import org.jetbrains.kotlin.cli.jvm.compiler.EnvironmentConfigFiles
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreEnvironment
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtPsiFactory
import org.kairowan.kinspector.core.InspectionIssue
import org.kairowan.kinspector.core.InspectionRule
import org.kairowan.kinspector.core.ModuleSnapshot
import org.kairowan.kinspector.core.ProjectSnapshot
import org.kairowan.kinspector.core.RuleContext
import org.kairowan.kinspector.core.SourceFileRef
import kotlin.io.path.Path
import kotlin.io.path.exists
import kotlin.io.path.name
import kotlin.io.path.readText

/** kariowan: Parsed Kotlin source wrapper shared by AST-backed rules so PSI setup stays in one place. */
data class ParsedKotlinSource(
    val modulePath: String,
    val source: SourceFileRef,
    val content: String,
    val file: KtFile,
) {
    fun lineNumber(offset: Int): Int {
        return content.take(offset).count { it == '\n' } + 1
    }
}

/** kariowan: Centralized Kotlin PSI bootstrap so future AST-backed rules do not each wire compiler internals. */
object KotlinPsiParser {
    private val disposable = Disposer.newDisposable("kinspector-kotlin-psi")
    @Suppress("DEPRECATION")
    private val environment: KotlinCoreEnvironment by lazy {
        KotlinCoreEnvironment.createForProduction(
            disposable,
            CompilerConfiguration(),
            EnvironmentConfigFiles.JVM_CONFIG_FILES,
        )
    }
    private val psiFactory: KtPsiFactory by lazy {
        KtPsiFactory(environment.project, false)
    }

    fun parse(
        modulePath: String,
        source: SourceFileRef,
    ): ParsedKotlinSource? {
        val path = Path(source.path)
        if (!path.exists()) return null

        val content = path.readText()
        val file = psiFactory.createFile(path.name, content)
        return ParsedKotlinSource(
            modulePath = modulePath,
            source = source,
            content = content,
            file = file,
        )
    }
}

/** kariowan: Shared base for Kotlin source rules so PSI parsing, source filtering, and module traversal stay flat. */
abstract class KotlinPsiInspectionRule : InspectionRule {
    final override fun inspect(
        project: ProjectSnapshot,
        context: RuleContext,
    ): List<InspectionIssue> {
        return project.modules.flatMap { module ->
            module.kotlinSourceFiles
                .asSequence()
                .filter(::shouldInspectSource)
                .mapNotNull { source -> KotlinPsiParser.parse(module.path, source) }
                .flatMap { source -> inspectSource(module, source, context).asSequence() }
                .toList()
        }
    }

    protected open fun shouldInspectSource(source: SourceFileRef): Boolean {
        // kariowan: Production-source filtering belongs in the shared base because most architectural
        // rules should ignore test helpers by default instead of re-encoding the same path heuristic.
        return !source.relativePath.contains("/src/test/") && !source.relativePath.contains("/src/androidTest/")
    }

    protected abstract fun inspectSource(
        module: ModuleSnapshot,
        source: ParsedKotlinSource,
        context: RuleContext,
    ): List<InspectionIssue>
}
