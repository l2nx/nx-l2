plugins {
    id("nx-l2.java-conventions")
    `java-test-fixtures`
    alias(libs.plugins.jmh)
}

dependencies {
    api(project(":libs:boot"))
    api(project(":libs:network"))
    api(libs.l2.protocol.game.p267.packet)
    implementation(project(":libs:database"))
    implementation(project(":libs:gslink"))
    implementation(project(":libs:logging"))
    implementation(project(":libs:password"))
    implementation(project(":libs:protocol-p557"))
    api(project(":engine:core"))
    api(project(":engine:geo"))
    implementation(project(":engine:mail"))
    implementation(libs.bucket4j.core)
    implementation(libs.classgraph)
    implementation(libs.commons.lang3)
    implementation(libs.fastutil)
    implementation(libs.lib.recur)
    implementation(libs.micrometer.core)
    implementation(libs.spring.modulith.api)
    implementation(libs.spring.boot.health)
    implementation(libs.spring.boot.starter.data.jdbc)
    implementation(libs.spring.boot.starter.validation)
    testImplementation(testFixtures(project(":engine:core")))
    testImplementation(testFixtures(project(":libs:boot")))
    testImplementation(testFixtures(project(":libs:logging")))
    testImplementation(testFixtures(project(":libs:database")))
    testImplementation(testFixtures(project(":libs:network")))
    testImplementation(libs.datasource.proxy)
    testImplementation(libs.jqwik)
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(testFixtures(project(":libs:gslink")))
    testImplementation(libs.grpc.inprocess)
    testImplementation(libs.liquibase.core)
    testRuntimeOnly(libs.postgresql)
    annotationProcessor(platform(libs.spring.boot.dependencies))
    annotationProcessor(libs.spring.boot.configuration.processor)

    testFixturesImplementation(platform(libs.spring.boot.dependencies))
    testFixturesImplementation(testFixtures(project(":engine:core")))
    testFixturesImplementation(testFixtures(project(":libs:network")))
    testFixturesImplementation(libs.spring.boot.starter.test)
    testFixturesImplementation(libs.spring.boot.starter.data.jdbc)
    testFixturesImplementation(libs.micrometer.core)
    testFixturesImplementation(libs.datasource.proxy)

    jmhImplementation(platform(libs.spring.boot.dependencies))
    jmhImplementation(testFixtures(project(":libs:network")))
    jmhImplementation(testFixtures(project(":engine:core")))
    jmhImplementation(libs.mockito.core)
    jmhImplementation(testFixtures(project))
}

// The engine reads ./config and ./data against the working directory.
tasks.withType<Test>().configureEach {
    maxHeapSize = "2g"
    workingDir = layout.projectDirectory.dir("../datapack").asFile
    inputs.files(fileTree("../datapack") { include("config/**", "data/**") })
        .withPropertyName("datapack")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

jmh {
    includes.set(providers.gradleProperty("jmh.includes").map { listOf(it) }.orElse(listOf(".*")))
    // The benchmark jar bundles the whole server classpath, past the 65535 entries of a plain zip.
    zip64 = true
    // As the game server has them. They come after those of the annotation, which say the heap.
    jvmArgsAppend = listOf("-XX:InitialCodeCacheSize=240m", "-XX:ReservedCodeCacheSize=240m")
}

tasks.test {
    // StopTimeoutTest compares them with the limits of the stop.
    inputs.files(
        rootProject.file("compose.yaml"),
        rootProject.file("docs/public/en/operations.md"),
        rootProject.file("docs/public/ru/operations.md"),
    ).withPropertyName("stopTimeouts").withPathSensitivity(PathSensitivity.RELATIVE)
}

val settingsPage = rootProject.file("docs/public/en/settings.md")
val modulesWithSettings = listOf(
    "chronicles/high-five/server",
    "engine/core",
    "engine/mail",
    "libs/gslink",
    "libs/network",
    "libs/password",
)

tasks.test {
    // SettingsReferenceTest compares the page with the words of the sources, which no class file has.
    inputs.files(
        settingsPage,
        project.file("../boot/src/main/resources/application.yaml"),
        modulesWithSettings.map { rootProject.fileTree("$it/src/main/java") { include("**/*Settings.java", "**/*Properties.java") } },
    ).withPropertyName("settingsReference").withPathSensitivity(PathSensitivity.RELATIVE)
}

tasks.register<Test>("writeSettingsReference") {
    group = "documentation"
    description = "Writes the page with every setting of this server from the code."
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    filter { includeTestsMatching("*SettingsReferenceTest") }
    systemProperty("settings.write", "true")
    outputs.upToDateWhen { false }
}
