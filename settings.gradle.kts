plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "KInspector"

include(
    ":core",
    ":scanner",
    ":rules",
    ":reporter-json",
    ":reporter-html",
    ":reporter-markdown",
    ":reporter-sarif",
    ":reporter-github",
    ":cli",
    ":gradle-plugin",
)
