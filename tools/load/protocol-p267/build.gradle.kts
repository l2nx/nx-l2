plugins {
    id("nx-l2.java-conventions")
}

dependencies {
    api(project(":tools:load:core"))
    // The c621 login exchange both load bots play.
    api(project(":tools:load:protocol-p557"))
    implementation(libs.fastutil)
    implementation(libs.l2.protocol.login.c621.packet)
    implementation(libs.l2.protocol.game.p267.packet)
    implementation(project(":libs:logging"))
    implementation(project(":libs:network"))

    testImplementation(testFixtures(project(":libs:network")))
    testImplementation(testFixtures(project(":tools:load:protocol-p557")))
}
