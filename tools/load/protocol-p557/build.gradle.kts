plugins {
    id("nx-l2.java-conventions")
    `java-test-fixtures`
}

dependencies {
    api(project(":tools:load:core"))
    api(project(":libs:network"))
    implementation(project(":libs:protocol-p557"))
    implementation(libs.l2.protocol.login.c621.packet)
    implementation(project(":libs:logging"))

    testImplementation(testFixtures(project(":libs:network")))

    testFixturesImplementation(platform(libs.spring.boot.dependencies))
    testFixturesApi(project(":tools:load:core"))
    testFixturesApi(project(":libs:network"))
    testFixturesApi(libs.l2.protocol.login.c621.packet)
}
