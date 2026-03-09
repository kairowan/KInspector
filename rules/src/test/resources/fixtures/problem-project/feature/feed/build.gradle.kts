plugins {
    kotlin("jvm")
}

dependencies {
    implementation(project(":data:feed"))
    implementation(project(":domain:feed"))
    implementation(project(":core:common"))
}

kotlin {
    jvmToolchain(17)
}
