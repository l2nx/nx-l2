plugins {
    id("nx-l2.publishing-conventions")
}

description = "Lineage 2 game protocol of the High Five client (protocol 267 to 273): wire records and keys of both sides"

dependencies {
    api(project(":libs:codec"))

    testImplementation(testFixtures(project(":libs:codec")))
}
