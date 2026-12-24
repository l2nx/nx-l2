// Loads the convention plugins' classpath once at the root: Spotless 8 shares one build service across modules and
// fails when each module loads the plugin into its own classloader.
plugins {
    id("nx-l2.java-conventions") apply false
    alias(libs.plugins.sonar)
    `jacoco-report-aggregation`
}

val coverageReport = layout.buildDirectory.file("reports/jacoco/testCodeCoverageReport/testCodeCoverageReport.xml")

// One report for all modules: most of the server is tested from the module boot.
if (providers.gradleProperty("coverage").isPresent) {
    jacoco {
        toolVersion = libs.versions.jacoco.get()
    }
    dependencies {
        subprojects.filter { it.buildFile.exists() }.forEach { jacocoAggregation(it) }
    }
    reporting {
        reports {
            create<JacocoCoverageReport>("testCodeCoverageReport") {
                testSuiteName = "test"
                reportTask {
                    reports.html.required = false
                    // What other tasks and, in CI, other machines have measured.
                    executionData.from(
                        fileTree("tools/load/app/build/jacoco") { include("serverTest.exec") },
                        fileTree(layout.buildDirectory.dir("coverage")) { include("**/*.exec") },
                    )
                    mustRunAfter(":tools:load:app:serverTest")
                }
            }
        }
    }
}

sonar {
    properties {
        property("sonar.organization", "l2nx")
        property("sonar.projectKey", "l2nx_nx-l2")
        property("sonar.scanner.javaOpts", "-Xmx6g")
        // In seconds; the upload of the report did not fit into the default of 60.
        property("sonar.scanner.responseTimeout", "300")
        // From the build in CI, which has run the tests already.
        property("sonar.coverage.jacoco.xmlReportPaths", coverageReport.get().asFile.path)
    }
}
