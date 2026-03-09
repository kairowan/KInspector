plugins {
    kotlin("jvm")
}

dependencies {
    implementation(project(":data:feed"))
    implementation(project(":core:common"))
}

kotlin {
    jvmToolchain(11)
}
