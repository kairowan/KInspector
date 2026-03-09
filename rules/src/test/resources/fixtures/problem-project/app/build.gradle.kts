plugins {
    id("com.android.application")
    kotlin("android")
}

android {
    namespace = "com.example.problem.app"
    compileSdk = 35

    defaultConfig {
        minSdk = 24
        targetSdk = 35
    }
}

dependencies {
    implementation(project(":feature:feed"))
}

kotlin {
    jvmToolchain(17)
}
