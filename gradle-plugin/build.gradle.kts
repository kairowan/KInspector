plugins {
    kotlin("jvm")
    `java-gradle-plugin`
}

dependencies {
    implementation(gradleApi())
    implementation(project(":core"))
    implementation(project(":scanner"))
    implementation(project(":rules"))
    implementation(project(":reporter-json"))
    implementation(project(":reporter-html"))
    implementation(project(":reporter-markdown"))
    implementation(project(":reporter-sarif"))
    implementation(project(":reporter-github"))
    testImplementation(gradleTestKit())
    testImplementation(kotlin("test"))
}

gradlePlugin {
    plugins {
        create("kInspectorPlugin") {
            id = "org.kairowan.kinspector"
            implementationClass = "org.kairowan.kinspector.gradle.KInspectorPlugin"
            displayName = "KInspector"
            description = "Inspect Kotlin and Android multi-module projects."
        }
    }
}
