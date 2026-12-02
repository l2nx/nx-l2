plugins {
    id("nx-l2.publishing-conventions")
}

description = "Lineage 2 login protocol revision c621: wire records, keys and the frame cipher of both sides"

dependencies {
    api(project(":libs:codec"))

    testImplementation(testFixtures(project(":libs:codec")))
}
