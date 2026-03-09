plugins {
    kotlin("jvm")
}

dependencies {
    implementation(project(":core"))
    implementation("org.jetbrains.kotlin:kotlin-compiler-embeddable:2.3.0")
    testImplementation(project(":scanner"))
    testImplementation(kotlin("test"))
}
