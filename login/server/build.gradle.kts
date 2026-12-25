plugins {
    id("nx-l2.java-conventions")
}

dependencies {
    api(project(":libs:boot"))
    api(project(":libs:network"))
    api(libs.l2.protocol.login.c621.packet)
    implementation(project(":libs:database"))
    implementation(project(":libs:gslink"))
    implementation(project(":libs:logging"))
    implementation(project(":libs:password"))
    implementation(libs.spring.boot.starter.grpc.server)
    implementation(libs.caffeine)
    implementation(libs.commons.lang3)
    implementation(libs.micrometer.core)
    implementation(libs.spring.boot.starter.jdbc)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.uuid.creator)
    annotationProcessor(platform(libs.spring.boot.dependencies))
    annotationProcessor(libs.spring.boot.configuration.processor)

    testImplementation(libs.jqwik)
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(testFixtures(project(":libs:boot")))
    testImplementation(testFixtures(project(":libs:logging")))
    testImplementation(testFixtures(project(":libs:database")))
    testImplementation(testFixtures(project(":libs:network")))
    testImplementation(testFixtures(project(":libs:gslink")))
    testImplementation(libs.grpc.inprocess)
    testImplementation(libs.liquibase.core)
    testRuntimeOnly(libs.postgresql)
}

val settingsPage = rootProject.file("docs/public/en/settings-login.md")
val modulesWithSettings = listOf(
    "login/server",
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
