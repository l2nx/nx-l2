plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.spring.boot.gradle.plugin)
    implementation(libs.gradle.git.properties.plugin)
    implementation(libs.spotless.gradle.plugin)
    implementation(libs.licensee.gradle.plugin)

    constraints {
        implementation(libs.build.commons.lang3) {
            because("the Spring Boot plugin brings a version with known vulnerabilities")
        }
        implementation(libs.build.plexus.utils) {
            because("the licensee plugin brings a version with known vulnerabilities")
        }
    }
}
