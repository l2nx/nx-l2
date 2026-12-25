plugins {
    id("nx-l2.java-conventions")
    `java-test-fixtures`
    alias(libs.plugins.jmh)
}

dependencies {
    api(project(":libs:boot"))
    api(libs.spring.boot)
    api(libs.micrometer.core)
    api(libs.spring.data.jdbc)
    api(libs.spring.jdbc)
    api(libs.spring.tx)
    api(libs.uuid.creator)
    api(project(":libs:network"))
    implementation(project(":libs:database"))
    implementation(project(":libs:logging"))
    implementation(libs.spring.boot.autoconfigure)
    implementation(libs.bucket4j.core)
    implementation(libs.fastutil)
    implementation(libs.jctools.core)
    implementation(libs.postgresql)
    annotationProcessor(platform(libs.spring.boot.dependencies))
    annotationProcessor(libs.spring.boot.configuration.processor)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.archunit.junit5)
    testImplementation(libs.jqwik)
    testImplementation(testFixtures(project(":libs:logging")))
    testImplementation(testFixtures(project(":libs:database")))
    testImplementation(testFixtures(project(":libs:network")))
    testImplementation(libs.liquibase.core)

    testFixturesImplementation(platform(libs.spring.boot.dependencies))

    jmhImplementation(testFixtures(project))
}

tasks.test {
    // The inbox must never fall back to sun.misc.Unsafe (JEP 471/498): any use fails the tests here.
    jvmArgs("--sun-misc-unsafe-memory-access=deny")
    // IdentityRegistryTest reads the size of a map of the JDK.
    jvmArgs("--add-opens=java.base/java.util.concurrent=ALL-UNNAMED")
}

jmh {
    includes.set(providers.gradleProperty("jmh.includes").map { listOf(it) }.orElse(listOf(".*")))
}
