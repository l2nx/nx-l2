plugins {
    id("nx-l2.java-conventions")
    `java-test-fixtures`
}

dependencies {
    api(libs.netty.handler)
    api(libs.hdrhistogram)
    api(libs.jackson.databind)
    implementation(libs.fastutil)

    testFixturesImplementation(platform(libs.spring.boot.dependencies))
}
