plugins {
    id("nx-l2.java-conventions")
    alias(libs.plugins.jmh)
}

jmh {
    includes.set(providers.gradleProperty("jmh.includes").map { listOf(it) }.orElse(listOf(".*")))
}

dependencies {
    testImplementation(libs.jqwik)
}
