package org.kairowan.kinspector.scanner

/** kariowan: Shared parsing patterns keep scanner helpers aligned on the same Gradle text heuristics. */
internal object GradleScanPatterns {
    val includeRegex = Regex("""include\s*\(([^)]*)\)""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.MULTILINE))
    val quotedValueRegex = Regex("\"([^\"]+)\"")
    val rootNameRegex = Regex("""rootProject\.name\s*=\s*"([^"]+)"""")
    val projectDirRegex = Regex("""project\("(:[^"]+)"\)\.projectDir\s*=\s*file\("([^"]+)"\)""")
    val includeBuildRegex = Regex("""includeBuild\s*\(\s*"([^"]+)"""")
    val versionCatalogDeclarationRegex =
        Regex("""create\("([^"]+)"\)\s*\{.*?from\s*\(\s*files\(\s*"([^"]+\.versions\.toml)"\s*\)\s*\)""", setOf(RegexOption.DOT_MATCHES_ALL))
    val pluginIdRegex = Regex("""id\s*\(\s*"([^"]+)"\s*\)""")
    val kotlinPluginRegex = Regex("""kotlin\s*\(\s*"([^"]+)"\s*\)""")
    val aliasPluginRegex = Regex("""alias\s*\(([^)]+)\)""")
    val quotedProjectDependencyRegex = Regex("""project\s*\(\s*"(:[^"]+)"\s*\)""")
    val typesafeProjectDependencyRegex = Regex("""projects((?:\.[A-Za-z0-9_]+)+)""")
    val externalDependencyRegex =
        Regex("""\b(?:api|implementation|compileOnly|runtimeOnly|testImplementation|debugImplementation|androidTestImplementation|kapt|ksp)\s*\(\s*"([^"]+)"""")
    val dependencyAliasRegex =
        Regex("""\b(?:api|implementation|compileOnly|runtimeOnly|testImplementation|debugImplementation|androidTestImplementation|kapt|ksp)\s*\(\s*(?:platform\(\s*)?((?:[A-Za-z_][A-Za-z0-9_]*)\.[A-Za-z0-9_.]+)""")
    val dependencyBucketRegex =
        Regex("""\b(api|implementation|compileOnly|runtimeOnly|testImplementation|debugImplementation|androidTestImplementation|kapt|ksp)\s*\(""")
    val toolchainRegex = Regex("""jvmToolchain\s*\(\s*(\d+)\s*\)""")
    val javaLanguageRegex = Regex("""JavaLanguageVersion\.of\s*\(\s*(\d+)\s*\)""")
    val namespaceRegex = Regex("""namespace\s*=\s*"([^"]+)"""")
    val androidCompileSdkRegex = Regex("""compileSdk\s*=?\s*([A-Za-z0-9_.()]+)""")
    val androidMinSdkRegex = Regex("""minSdk(?:Version)?\s*=?\s*([A-Za-z0-9_.()]+)""")
    val androidTargetSdkRegex = Regex("""targetSdk(?:Version)?\s*=?\s*([A-Za-z0-9_.()]+)""")
    val composeRegex = Regex("""compose\s*=\s*true""")
    val versionAccessorRegex = Regex("""([A-Za-z_][A-Za-z0-9_]*)\.versions\.([A-Za-z0-9_.]+)\.get\(\)(?:\.toInt\(\))?""")
    val pluginAliasReferenceRegex = Regex("""([A-Za-z_][A-Za-z0-9_]*)\.plugins\.([A-Za-z0-9_.]+)""")
    val dependencyAliasReferenceRegex = Regex("""([A-Za-z_][A-Za-z0-9_]*)(?:\.bundles\.([A-Za-z0-9_.]+)|\.([A-Za-z0-9_.]+))""")
    val packageRegex = Regex("""^\s*package\s+([A-Za-z0-9_.]+)""", RegexOption.MULTILINE)
    val standardPluginPrefixes =
        listOf(
            "org.jetbrains.kotlin",
            "com.android",
            "java",
            "jacoco",
            "kotlin-",
            "org.gradle",
        )
    val standardPluginIds =
        setOf(
            "application",
            "java",
            "java-library",
            "org.jetbrains.kotlin.jvm",
            "org.jetbrains.kotlin.android",
            "org.jetbrains.kotlin.kapt",
            "org.jetbrains.kotlin.plugin.serialization",
        )
    val sourceLanguageDirectories = setOf("kotlin", "java")
}
