plugins {
    kotlin("jvm")
}

dependencies {
    implementation(project(":core"))
    implementation("org.tomlj:tomlj:1.1.1")
    testImplementation(kotlin("test"))
}
