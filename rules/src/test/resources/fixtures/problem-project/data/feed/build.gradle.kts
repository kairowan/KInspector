plugins {
    kotlin("jvm")
}

dependencies {
    implementation(project(":feature:feed"))
    implementation(project(":core:common"))
}

kotlin {
    jvmToolchain(17)
}
