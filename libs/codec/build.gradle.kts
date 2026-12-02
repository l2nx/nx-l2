plugins {
    id("nx-l2.publishing-conventions")
    `java-test-fixtures`
}

description = "Lineage 2 wire codec: little-endian packet reader and writer, frames and cipher primitives over Netty buffers"

dependencies {
    api(libs.netty.buffer)

    testFixturesApi(platform(libs.junit.bom))
    testFixturesApi(libs.junit.jupiter)
    testFixturesImplementation(libs.junit.platform.launcher)
}
