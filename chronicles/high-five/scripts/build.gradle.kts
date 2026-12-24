plugins {
    id("nx-l2.java-conventions")
}

dependencies {
    implementation(project(":chronicles:high-five:server"))
    implementation(project(":engine:mail"))
    implementation(libs.commons.lang3)

    testImplementation(testFixtures(project(":chronicles:high-five:server")))
    testImplementation(testFixtures(project(":engine:core")))
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.fastutil)
}

// The engine reads ./config and ./data against the working directory.
tasks.withType<Test>().configureEach {
    workingDir = layout.projectDirectory.dir("../datapack").asFile
}
