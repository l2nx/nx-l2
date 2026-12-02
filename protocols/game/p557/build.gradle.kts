plugins {
    id("nx-l2.publishing-conventions")
}

description = "Lineage 2 game protocol of the Essence 557 client: wire records and keys of both sides"

dependencies {
    api(project(":libs:codec"))

    testImplementation(testFixtures(project(":libs:codec")))
}
