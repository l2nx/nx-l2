plugins {
    id("nx-l2.spring-boot-conventions")
}

dependencies {
    implementation(project(":chronicles:high-five:server"))
    implementation(libs.spring.boot.starter.grpc.client)
    runtimeOnly(project(":chronicles:high-five:scripts"))

    testImplementation(project(":engine:mail"))
    testImplementation(testFixtures(project(":libs:database")))
    testImplementation(libs.spring.modulith.starter.test)
}

application {
    applicationName = "game-server"
    mainClass = "app.l2nx.highfive.boot.HighFiveApplication"
    applicationDefaultJvmArgs = applicationDefaultJvmArgs + listOf(
        "-XX:+UseZGC",
        "-Xms1g",
        "-Xmx3g",
        // Twice: the JDK counts the geodata tiles against it, Netty its buffers with a counter of its own.
        "-XX:MaxDirectMemorySize=1g",
    )
}

distributions {
    main {
        contents {
            from("../datapack")
        }
    }
}

tasks.withType<Test>().configureEach {
    maxHeapSize = "4g"
    // The tests run in build/test-distribution; the frozen legacy violations are committed with the sources.
    val archunitStore = layout.projectDirectory.dir("src/test/archunit-store")
    systemProperty("archunit.freeze.store.default.path", archunitStore.asFile.absolutePath)
    inputs.files(archunitStore.asFileTree).withPropertyName("archunitStore").withPathSensitivity(PathSensitivity.RELATIVE)
    // Store-rewriting flags are forwarded only when passed explicitly with -P.
    listOf("freeze.refreeze", "freeze.store.default.allowStoreCreation").forEach { key ->
        providers.gradleProperty("archunit.$key").orNull?.let { systemProperty("archunit.$key", it) }
    }
}
