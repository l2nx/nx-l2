plugins {
    id("nx-l2.java-conventions")
    application
    id("org.springframework.boot")
    id("com.gorylenko.gradle-git-properties")
    id("app.cash.licensee")
}

val libs = versionCatalogs.named("libs")

configurations.configureEach {
    exclude(group = "org.springframework.boot", module = "spring-boot-starter-logging")
    // Liquibase asks for it and uses no class of it, and its license is not permissive.
    exclude(group = "javax.xml.bind", module = "jaxb-api")
}

dependencies {
    implementation(libs.findLibrary("spring-boot-starter-actuator").get())
    implementation(libs.findLibrary("spring-boot-starter-jdbc").get())
    implementation(libs.findLibrary("spring-boot-starter-liquibase").get())
    implementation(libs.findLibrary("liquibase-core").get())
    implementation(libs.findLibrary("spring-boot-starter-log4j2").get())
    implementation(libs.findLibrary("spring-boot-starter-webmvc").get())
    runtimeOnly(libs.findLibrary("disruptor").get())
    runtimeOnly(libs.findLibrary("micrometer-registry-prometheus").get())
    runtimeOnly(libs.findLibrary("postgresql").get())

    testImplementation(libs.findLibrary("spring-boot-starter-test").get())
    testImplementation(testFixtures(project(":libs:boot")))
}

// What a server ships with is permissive (spec 001 §2, Third-party licenses): a library with another license fails the build.
licensee {
    allow("Apache-2.0")
    allow("MIT")
    allow("BSD-2-Clause")
    allow("BSD-3-Clause")
    // Addresses the checker does not know.
    allowUrl("https://repository.jboss.org/licenses/apache-2.0.txt") { because("Apache-2.0") }
    allowUrl("https://opensource.org/license/mit") { because("MIT") }
    allowUrl("https://spdx.org/licenses/MIT.txt") { because("MIT") }
    allowUrl("https://www.bouncycastle.org/licence.html") { because("MIT") }
    allowUrl("https://jdbc.postgresql.org/about/license.html") { because("BSD-2-Clause") }
    // The exceptions, by name and without a version, so an update does not ask again.
    ignoreDependencies("org.liquibase", "liquibase-core") { because("FSL-1.1-ALv2, accepted in spec 001") }
    ignoreDependencies("jakarta.annotation", "jakarta.annotation-api") {
        because("EPL-2.0 or GPL-2.0 with the classpath exception, part of Spring, spec 001")
    }
}

// Two builds of one commit give the same jar: neither the time of the build nor who builds it, and where, goes into it.
springBoot {
    buildInfo { excludes = setOf("time") }
}
gitProperties {
    keys = listOf("git.commit.id", "git.commit.id.abbrev", "git.commit.time")
    dateFormatTimeZone = "UTC"
    // A source archive without .git must still build; info then has no git section.
    failOnNoGitDirectory = false
}

// After an OutOfMemoryError the process is in an unknown state (a listener may survive and refuse clients),
// so it exits with code 3 and the supervisor restarts it.
val jvmFlags = listOf(
    "-Dfile.encoding=UTF-8",
    "-Djava.awt.headless=true",
    "-XX:+ExitOnOutOfMemoryError",
    // Lets Netty 4.2 use malloc and free for direct buffers, its preferred way on Java 25.
    "--enable-native-access=ALL-UNNAMED",
)

application {
    // log/ is writable in every distribution and image. HotSpot never overwrites a dump, so a restart loop leaves one.
    applicationDefaultJvmArgs = jvmFlags + listOf(
        "-XX:+HeapDumpOnOutOfMemoryError",
        "-XX:HeapDumpPath=log/heap.hprof",
        // By a thread of its own: whoever ends a pause would wait for the disk otherwise.
        "-Xlog:async",
        "-Xlog:gc*,safepoint:file=log/gc.log:time,level,tags:filecount=5,filesize=20m",
    )
}

// The JVM opens gc.log before the server can make log/, and does not start without the directory.
tasks.named<CreateStartScripts>("startScripts") {
    doLast {
        listOf(
            Triple(unixScript, "exec \"\$JAVACMD\" \"\$@\"", "mkdir -p log\n"),
            Triple(windowsScript, "@rem Execute ", "if not exist log mkdir log\r\n"),
        ).forEach { (script, start, before) ->
            val text = script.readText()
            check(start in text) { "No start of the JVM in $script" }
            script.writeText(text.replaceFirst(start, before + start))
        }
    }
}

// The distribution runs the plain jar from lib/; the fat jar and its distribution are not built.
tasks.named("bootJar") {
    enabled = false
}
tasks.named<Jar>("jar") {
    archiveClassifier = ""
}
listOf("bootStartScripts", "bootDistZip", "bootDistTar", "installBootDist", "bootRun").forEach {
    tasks.named(it) {
        enabled = false
    }
}

// `run` starts in the installed distribution (the server resolves ./config, ./data, ./log against the working dir);
// installDist is a Sync, so server-written and operator-added files must be preserved.
val serverFiles = listOf("log/**", "data/geodata/**", "config/hexid.txt", "config/ipconfig.xml")
val installDist = tasks.named<Sync>("installDist") {
    preserve {
        include(serverFiles)
    }
}

tasks.named<JavaExec>("run") {
    dependsOn(installDist)
    workingDir = installDist.get().destinationDir
    standardInput = System.`in`
    doFirst { workingDir.resolve("log").mkdirs() }
}

// The tests run in a copy, so what a test run writes (logs, config/hexid.txt) never reaches the distribution or the image.
val testDistribution = tasks.register<Sync>("testDistribution") {
    from(installDist) {
        exclude(serverFiles)
    }
    into(layout.buildDirectory.dir("test-distribution"))
}

tasks.withType<Test>().configureEach {
    dependsOn(testDistribution)
    workingDir = testDistribution.get().destinationDir
    jvmArgs(jvmFlags)
    maxHeapSize = "2g"
    // Pausing a cached test context stops and restarts its lifecycle beans; the servers hold static state and start once per JVM.
    systemProperty("spring.test.context.cache.pause", "never")
}
