rootProject.name = "android-catalog-fixture"

pluginManagement {
    includeBuild("build-logic")
}

dependencyResolutionManagement {
    versionCatalogs {
        create("libs") {
            from(files("gradle/libs.versions.toml"))
        }
    }
}

include(":app")
include(":feature:feed")
include(":core:common")
