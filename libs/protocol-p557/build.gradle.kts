// TODO: delete the module once l2-protocol has its records (l2nx/nx-gs-adapter#93).
plugins {
    id("nx-l2.java-conventions")
}

dependencies {
    api(libs.l2.protocol.game.p557.packet)

    testImplementation(libs.spring.boot.starter.test)
}
