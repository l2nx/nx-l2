import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.api.tasks.testing.logging.TestLogEvent

plugins {
    `java-library`
    id("com.diffplug.spotless")
}

val libs = versionCatalogs.named("libs")

spotless {
    java {
        target("src/**/*.java")
        palantirJavaFormat(libs.findVersion("palantir").get().requiredVersion)
    }
}

// Which lines the tests reach, for SonarQube. Only where CI asks for it: the agent rewrites every class it meets.
if (providers.gradleProperty("coverage").isPresent) {
    apply(plugin = "jacoco")
    configure<JacocoPluginExtension> {
        toolVersion = libs.findVersion("jacoco").get().requiredVersion
    }
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

// Module paths repeat their last segment (login:server, chronicles:high-five:server), so jar names carry the path.
base {
    archivesName = path.removePrefix(":").replace(':', '-')
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-parameters")
}

dependencies {
    testImplementation(platform(libs.findLibrary("junit-bom").get()))
    testImplementation(libs.findLibrary("junit-jupiter").get())
    testImplementation(libs.findLibrary("assertj-core").get())
    testRuntimeOnly(libs.findLibrary("junit-platform-launcher").get())
}

// Every source set, so that testFixtures and jmh, added by other plugins, get Lombok too.
val lombok = libs.findLibrary("lombok").get()
sourceSets.configureEach {
    dependencies.add(compileOnlyConfigurationName, lombok)
    dependencies.add(annotationProcessorConfigurationName, lombok)
}

// The rules of :architecture read the test code of every module.
val testClassesElements = configurations.consumable("testClassesElements")
sourceSets.matching { it.name == "test" || it.name == "testFixtures" }.configureEach {
    val classes = java.classesDirectory
    testClassesElements.configure { outgoing.artifact(classes) }
}

// A benchmark that an API change has broken is found by the build, not when its number is wanted.
plugins.withId("me.champeau.jmh") {
    tasks.named("check") { dependsOn("jmhClasses") }
}

class MockitoAgent(@get:Internal val testClasspath: FileCollection) : CommandLineArgumentProvider {
    override fun asArguments() = testClasspath
        .filter { it.name.startsWith("mockito-core-") }
        .map { "-javaagent:$it" }
}

/**
 * Moves jqwik's failure database out of the working directory, where git would see it. The path is internal, or no
 * checkout could reuse the cached test results of another.
 */
class JqwikDatabase(@get:Internal val file: Provider<RegularFile>) : CommandLineArgumentProvider {
    override fun asArguments() = listOf("-Djqwik.database=${file.get().asFile.path}")
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    // Self-attach drops a short-lived .attach_pid into the working directory, failing a task that copies it meanwhile.
    jvmArgumentProviders.add(MockitoAgent(files({ classpath })))
    jvmArgumentProviders.add(JqwikDatabase(layout.buildDirectory.file("jqwik-database")))
    systemProperty("junit.jupiter.execution.parallel.enabled", "true")
    systemProperty("junit.jupiter.execution.parallel.mode.default", "concurrent")
    systemProperty("junit.jupiter.extensions.autodetection.enabled", "true")
    systemProperty("io.netty.leakDetection.level", "paranoid")
    // CI keeps only the console: a failure must carry its message, causes and stack, not just class and line.
    testLogging {
        events(TestLogEvent.FAILED)
        exceptionFormat = TestExceptionFormat.FULL
    }
}
