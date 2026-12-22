plugins {
    id("nx-l2.java-conventions")
    alias(libs.plugins.jmh)
}

dependencies {
    api(libs.spring.security.crypto)
    implementation(libs.micrometer.core)
    implementation(libs.spring.boot.autoconfigure)
    implementation(libs.spring.boot.starter.validation)
    runtimeOnly(libs.bcprov)
    annotationProcessor(platform(libs.spring.boot.dependencies))
    annotationProcessor(libs.spring.boot.configuration.processor)

    testImplementation(libs.spring.boot.starter.test)
}

jmh {
    includes.set(providers.gradleProperty("jmh.includes").map { listOf(it) }.orElse(listOf(".*")))
}
