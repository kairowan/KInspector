package org.kairowan.kinspector.gradle

import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import javax.inject.Inject

/** kariowan: Gradle extension that exposes KInspector configuration through Kotlin DSL-friendly properties. */
abstract class KInspectorExtension
    @Inject
    constructor(
        objects: ObjectFactory,
    ) {
        val configFile: RegularFileProperty = objects.fileProperty()
        val baselineFile: RegularFileProperty = objects.fileProperty()
        val writeBaselineFile: RegularFileProperty = objects.fileProperty()
        val formats: ListProperty<String> = objects.listProperty(String::class.java).convention(listOf("terminal", "json", "html"))
        val outputDir: DirectoryProperty = objects.directoryProperty()
        val reportLocale: Property<String> = objects.property(String::class.java)
        val sarifCategory: Property<String> = objects.property(String::class.java)
        val prCommentFile: RegularFileProperty = objects.fileProperty()
        val prCommentMode: Property<String> = objects.property(String::class.java)
        val prCommentMaxItems: Property<Int> = objects.property(Int::class.java)
        val prCommentOverflowStrategy: Property<String> = objects.property(String::class.java)
        val prCommentIssueSortStrategy: Property<String> = objects.property(String::class.java)
        val writeGitHubStepSummary: Property<Boolean> = objects.property(Boolean::class.java).convention(false)
        val emitGitHubAnnotations: Property<Boolean> = objects.property(Boolean::class.java).convention(false)
        val diffOnly: Property<Boolean> = objects.property(Boolean::class.java).convention(false)
        val failOnError: Property<Boolean> = objects.property(Boolean::class.java)
        val failOnNewError: Property<Boolean> = objects.property(Boolean::class.java)
        val failOnUnownedModule: Property<Boolean> = objects.property(Boolean::class.java)
        val failOnOwnerDrift: Property<Boolean> = objects.property(Boolean::class.java)
        val failOnOwnerDriftStatuses: ListProperty<String> = objects.listProperty(String::class.java)
    }
