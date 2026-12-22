plugins {
    id("nx-l2.java-conventions")
    `java-test-fixtures`
}

dependencies {
    implementation(libs.bucket4j.core)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.junit.platform.launcher)

    testFixturesImplementation(platform(libs.spring.boot.dependencies))
    // Logback and the launcher for RecordedLogs: the tests that use it bring them.
    testFixturesCompileOnly(libs.spring.boot.starter.test)
    testFixturesCompileOnly(libs.junit.platform.launcher)
}
