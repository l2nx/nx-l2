import groovy.util.Node
import groovy.util.NodeList

plugins {
    id("nx-l2.java-base-conventions")
    `maven-publish`
    signing
}

val libs = versionCatalogs.named("libs")

group = "app.l2nx"
// The published modules release together under one protocols/vX.Y.Z tag; the publish workflow refuses a tag that
// differs from this fallback, since the modules pin each other by it.
version = providers.gradleProperty("protocols.version").getOrElse("0.3.1")

// The Spring Boot BOM manages versions inside this build only: on implementation it would reach the published
// metadata as a platform every consumer imports. The POM gets the resolved versions instead (versionMapping below).
val managedVersions = configurations.dependencyScope("managedVersions")
dependencies {
    managedVersions(platform(libs.findLibrary("spring-boot-dependencies").get()))
}
sourceSets.configureEach {
    configurations.named(compileClasspathConfigurationName) { extendsFrom(managedVersions.get()) }
    configurations.named(runtimeClasspathConfigurationName) { extendsFrom(managedVersions.get()) }
}

java {
    withSourcesJar()
    withJavadocJar()
}

tasks.withType<Javadoc>().configureEach {
    (options as StandardJavadocDocletOptions).addStringOption("Xdoclint:-missing", "-quiet")
}

// Publishing builds the javadoc jar; failing it here keeps a broken doc from reaching a release tag.
tasks.named("check") { dependsOn("javadoc") }

// Test fixtures serve this build's tests only.
plugins.withId("java-test-fixtures") {
    val component = components["java"] as AdhocComponentWithVariants
    component.withVariantsFromConfiguration(configurations["testFixturesApiElements"]) { skip() }
    component.withVariantsFromConfiguration(configurations["testFixturesRuntimeElements"]) { skip() }
}

// The POM lists MIT only if a main source carries its SPDX header; read at POM generation, since a configuration-time
// read would leave the configuration cache with a stale answer.
val mainSources = fileTree("src/main")
tasks.withType<GenerateMavenPom>().configureEach {
    inputs.files(mainSources).withPropertyName("licenseHeaders").withPathSensitivity(PathSensitivity.NONE)
}

publishing {
    repositories {
        maven {
            name = "l2nxOss"
            url = uri("https://artifacts.l2nx.online/repository/maven-oss/")
            credentials(PasswordCredentials::class)
        }
    }
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
            artifactId = base.archivesName.get()
            versionMapping {
                usage("java-api") { fromResolutionOf("runtimeClasspath") }
                usage("java-runtime") { fromResolutionResult() }
            }

            pom {
                name = artifactId
                description = providers.provider { project.description }
                url = "https://github.com/l2nx/nx-l2"

                licenses {
                    license {
                        name = "The Apache License, Version 2.0"
                        url = "https://www.apache.org/licenses/LICENSE-2.0.txt"
                    }
                }
                // A local, since the action may not capture the script for the configuration cache.
                val licenseHeaders = mainSources
                withXml {
                    if (licenseHeaders.any { it.readText().contains("SPDX-License-Identifier: MIT") }) {
                        val licenses = (asNode().get("licenses") as NodeList)[0] as Node
                        licenses.appendNode("license").apply {
                            appendNode("name", "The MIT License")
                            appendNode("url", "https://opensource.org/license/mit")
                        }
                    }
                }

                developers {
                    developer {
                        id = "l2nx"
                        name = "L2NX contributors"
                        url = "https://github.com/l2nx"
                    }
                }

                scm {
                    connection = "scm:git:git://github.com/l2nx/nx-l2.git"
                    developerConnection = "scm:git:ssh://github.com:l2nx/nx-l2.git"
                    url = "https://github.com/l2nx/nx-l2"
                }
            }
        }
    }
}

signing {
    val signingKey = findProperty("signingKey") as String?
    val signingPassword = findProperty("signingPassword") as String?
    if (signingKey != null) {
        useInMemoryPgpKeys(signingKey, signingPassword)
    }
    // The publish workflow runs on CI only, so CI refuses an unsigned release; a local publish may go unsigned.
    isRequired = providers.environmentVariable("CI").isPresent
    sign(publishing.publications["maven"])
}
