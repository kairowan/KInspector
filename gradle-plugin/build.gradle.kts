import org.gradle.api.publish.maven.MavenPublication

plugins {
    kotlin("jvm")
    `java-gradle-plugin`
    `maven-publish`
    id("com.gradle.plugin-publish") version "1.2.1"
}

dependencies {
    implementation(gradleApi())
    implementation(project(":core"))
    implementation(project(":scanner"))
    implementation(project(":rules"))
    implementation(project(":reporter-json"))
    implementation(project(":reporter-html"))
    implementation(project(":reporter-markdown"))
    implementation(project(":reporter-sarif"))
    implementation(project(":reporter-github"))
    testImplementation(gradleTestKit())
    testImplementation(kotlin("test"))
}

java {
    withSourcesJar()
}

gradlePlugin {
    website = "https://github.com/kariowan/kinspector"
    vcsUrl = "https://github.com/kariowan/kinspector.git"

    plugins {
        create("kInspectorPlugin") {
            id = "io.github.kariowan.kinspector"
            implementationClass = "org.kairowan.kinspector.gradle.KInspectorPlugin"
            displayName = "KInspector"
            description = "Engineering health checks for Kotlin and Android multi-module projects."
            tags.set(
                listOf(
                    "kotlin",
                    "android",
                    "gradle",
                    "multimodule",
                    "architecture",
                    "ci",
                ),
            )
        }
    }
}

publishing {
    publications.withType(MavenPublication::class.java).configureEach {
        pom {
            name.set("KInspector Gradle Plugin")
            description.set(rootProject.description)
            url.set("https://github.com/kariowan/kinspector")

            licenses {
                license {
                    name.set("MIT License")
                    url.set("https://opensource.org/license/mit")
                }
            }

            developers {
                developer {
                    id.set("kariowan")
                    name.set("kariowan")
                }
            }

            scm {
                url.set("https://github.com/kariowan/kinspector")
                connection.set("scm:git:https://github.com/kariowan/kinspector.git")
                developerConnection.set("scm:git:https://github.com/kariowan/kinspector.git")
            }
        }
    }
}
