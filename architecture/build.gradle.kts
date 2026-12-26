plugins {
    id("nx-l2.java-conventions")
}

configurations.configureEach {
    exclude(group = "org.springframework.boot", module = "spring-boot-starter-logging")
}

dependencies {
    testImplementation(libs.archunit.junit5)
    rootProject.subprojects.filter { it != project && it.buildFile.exists() }.forEach { module ->
        testImplementation(project(module.path))
        testRuntimeOnly(project(module.path, configuration = "testClassesElements"))
    }
}

tasks.test {
    maxHeapSize = "2g"
    // Frozen violations. A missing store must fail the tests: a new one would freeze every current violation.
    val archunitStore = "src/test/archunit-store"
    systemProperty("archunit.freeze.store.default.path", archunitStore)
    inputs.files(fileTree(archunitStore)).withPropertyName("archunitStore").withPathSensitivity(PathSensitivity.RELATIVE)
    listOf("freeze.refreeze", "freeze.store.default.allowStoreCreation").forEach { key ->
        providers.gradleProperty("archunit.$key").orNull?.let { systemProperty("archunit.$key", it) }
    }
    // A rule the store does not know, new or reworded, would freeze all its violations in the checkout of CI and pass.
    if (providers.environmentVariable("CI").isPresent) {
        systemProperty("archunit.freeze.store.default.allowStoreUpdate", "false")
    }
}
