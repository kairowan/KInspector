import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    kotlin("jvm") version "2.3.0" apply false
    kotlin("plugin.serialization") version "2.3.0" apply false
}

group = "io.github.kariowan.kinspector"
version = "0.1.0"

description = "Engineering health checks for Kotlin and Android multi-module projects."

val releaseProjectUrl = "https://github.com/kariowan/kinspector"
val releaseScmUrl = "$releaseProjectUrl.git"
val publishableLibraryModules =
    setOf(
        "core",
        "scanner",
        "rules",
        "reporter-json",
        "reporter-html",
        "reporter-markdown",
        "reporter-sarif",
        "reporter-github",
    )

allprojects {
    group = rootProject.group
    version = rootProject.version

    repositories {
        mavenCentral()
        google()
    }
}

subprojects {
    plugins.withId("org.jetbrains.kotlin.jvm") {
        extensions.configure(KotlinJvmProjectExtension::class.java) {
            jvmToolchain(17)
        }

        extensions.configure(JavaPluginExtension::class.java) {
            withSourcesJar()
        }

        if (name in publishableLibraryModules) {
            apply(plugin = "maven-publish")
            extensions.configure(PublishingExtension::class.java) {
                publications.register("mavenJava", MavenPublication::class.java) {
                    from(components.getByName("java"))
                    artifactId = project.name

                    pom {
                        name.set("KInspector ${project.name}")
                        description.set(rootProject.description)
                        url.set(releaseProjectUrl)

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
                            url.set(releaseProjectUrl)
                            connection.set("scm:git:$releaseScmUrl")
                            developerConnection.set("scm:git:$releaseScmUrl")
                        }
                    }
                }
            }
        }
    }

    tasks.withType(KotlinCompile::class.java).configureEach {
        compilerOptions {
            freeCompilerArgs.add("-Xjsr305=strict")
        }
    }

    tasks.withType(Test::class.java).configureEach {
        useJUnitPlatform()
    }
}
