plugins {
    id("nx-l2.java-conventions")
}

dependencies {
    implementation(project(":chronicles:high-five:server"))
    implementation(project(":engine:mail"))
    implementation(libs.commons.lang3)

    testImplementation(testFixtures(project(":chronicles:high-five:server")))
    testImplementation(testFixtures(project(":engine:core")))
    testImplementation(testFixtures(project(":libs:boot")))
    testImplementation(testFixtures(project(":libs:logging")))
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.fastutil)
}

// The engine reads ./config and ./data against the working directory.
tasks.withType<Test>().configureEach {
    // The datapack takes a third of a gigabyte, the price test holds every deal of it at once, and the rest are the mocks of all
    // tests: Mockito gives back only some of them.
    maxHeapSize = "2g"
    workingDir = layout.projectDirectory.dir("../datapack").asFile
}

tasks.test {
    // FeatureMapPathsTest looks for what the map names; the rest of it is on the class path.
    inputs.files(
        fileTree("../datapack") { include("config/**", "data/**") },
        rootProject.fileTree("docs/public/en/feature-map"),
    ).withPropertyName("featureMap").withPathSensitivity(PathSensitivity.RELATIVE)
    // Of the login server only the names of the files matter.
    val login = rootProject.fileTree("login/server/src/main/java")
    val root = rootDir
    inputs.property("loginFiles", provider { login.files.map { it.relativeTo(root).invariantSeparatorsPath }.sorted() })
}
