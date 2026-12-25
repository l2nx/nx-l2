plugins {
    id("nx-l2.java-conventions")
    `java-test-fixtures`
}

dependencies {
    api(libs.micrometer.core)
    api(libs.spring.boot)
    implementation(libs.bucket4j.core)
    implementation(libs.spring.boot.autoconfigure)
    implementation(libs.spring.boot.configuration.metadata)
    // The servers bring it with the starter; the tests of the libraries log through another one.
    compileOnly(platform(libs.spring.boot.dependencies))
    compileOnly(libs.log4j.core)

    testImplementation(libs.spring.boot.starter.test)

    testFixturesImplementation(platform(libs.spring.boot.dependencies))
    testFixturesImplementation(libs.spring.boot.starter.test)
    testFixturesImplementation(libs.spring.boot.testcontainers)
    testFixturesImplementation(libs.spring.boot.configuration.metadata)
    testFixturesImplementation(testFixtures(project(":libs:database")))
    testFixturesApi(libs.testcontainers.junit.jupiter)
    testFixturesApi(libs.archunit.junit5)
}
