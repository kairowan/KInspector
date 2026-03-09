plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
    application
}

dependencies {
    implementation(project(":core"))
    implementation(project(":scanner"))
    implementation(project(":rules"))
    implementation(project(":reporter-json"))
    implementation(project(":reporter-html"))
    implementation(project(":reporter-markdown"))
    implementation(project(":reporter-sarif"))
    implementation(project(":reporter-github"))
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    testImplementation(kotlin("test"))
}

application {
    mainClass = "org.kairowan.kinspector.cli.MainKt"
    applicationName = "kinspector"
}

tasks.named<JavaExec>("run") {
    workingDir = rootProject.projectDir
}
