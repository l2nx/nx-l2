plugins {
    id("nx-l2.java-base-conventions")
}

val libs = versionCatalogs.named("libs")

dependencies {
    implementation(platform(libs.findLibrary("spring-boot-dependencies").get()))
    implementation(platform(libs.findLibrary("spring-modulith-bom").get()))
    implementation(libs.findLibrary("slf4j-api").get())
}
