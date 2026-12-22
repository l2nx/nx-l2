plugins {
    id("nx-l2.java-conventions")
    `java-test-fixtures`
}

dependencies {
    implementation(libs.bucket4j.core)

    testImplementation(libs.spring.boot.starter.test)

    testFixturesImplementation(platform(libs.spring.boot.dependencies))
    // Logback for RecordedLogs: the tests that use it bring it.
    testFixturesCompileOnly(libs.spring.boot.starter.test)
}
