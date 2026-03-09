plugins {
    id("com.company.android.feature")
    kotlin("android")
}

android {
    namespace = "com.example.fixture.feature.feed"
    compileSdk = 35

    defaultConfig {
        minSdk = 24
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(libs.androidx.activity.compose)
}
