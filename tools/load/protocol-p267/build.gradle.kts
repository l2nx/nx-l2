plugins {
    id("nx-l2.java-conventions")
}

dependencies {
    api(project(":tools:load:core"))
    implementation(libs.l2.protocol.login.c621.packet)
    implementation(libs.l2.protocol.game.p267.packet)
    implementation(project(":libs:logging"))
    implementation(project(":libs:network"))

    testImplementation(testFixtures(project(":libs:network")))
}
