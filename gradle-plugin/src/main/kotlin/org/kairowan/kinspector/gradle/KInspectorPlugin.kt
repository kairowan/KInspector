package org.kairowan.kinspector.gradle

import org.gradle.api.Plugin
import org.gradle.api.Project

/** kariowan: Gradle plugin entrypoint that wires the kInspect task and its extension. */
class KInspectorPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        val extension = target.extensions.create("kInspector", KInspectorExtension::class.java)

        target.tasks.register("kInspect", KInspectTask::class.java) { task ->
            task.group = "verification"
            task.description = "Inspect Kotlin/Android multi-module project health."
            task.projectDirectory.convention(target.layout.projectDirectory)
            task.configFile.convention(extension.configFile)
            task.baselineFile.convention(extension.baselineFile)
            task.writeBaselineFile.convention(extension.writeBaselineFile)
            task.formats.convention(extension.formats)
            task.outputDir.convention(extension.outputDir.orElse(target.layout.buildDirectory.dir("reports/kinspector")))
            task.reportLocale.convention(extension.reportLocale)
            task.sarifCategory.convention(extension.sarifCategory)
            task.prCommentFile.convention(extension.prCommentFile)
            task.prCommentMode.convention(extension.prCommentMode)
            task.prCommentMaxItems.convention(extension.prCommentMaxItems)
            task.prCommentOverflowStrategy.convention(extension.prCommentOverflowStrategy)
            task.prCommentIssueSortStrategy.convention(extension.prCommentIssueSortStrategy)
            task.writeGitHubStepSummary.convention(extension.writeGitHubStepSummary)
            task.emitGitHubAnnotations.convention(extension.emitGitHubAnnotations)
            task.diffOnly.convention(extension.diffOnly)
            task.failOnError.convention(extension.failOnError)
            task.failOnNewError.convention(extension.failOnNewError)
            task.failOnUnownedModule.convention(extension.failOnUnownedModule)
            task.failOnOwnerDrift.convention(extension.failOnOwnerDrift)
            task.failOnOwnerDriftStatuses.convention(extension.failOnOwnerDriftStatuses)
        }
    }
}
