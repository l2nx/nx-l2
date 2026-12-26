plugins {
    id("nx-l2.spring-boot-conventions")
}

dependencies {
    implementation(project(":chronicles:high-five:server"))
    implementation(libs.spring.boot.starter.grpc.client)
    runtimeOnly(project(":chronicles:high-five:scripts"))

    testImplementation(project(":engine:mail"))
    testImplementation(testFixtures(project(":libs:database")))
    testImplementation(libs.spring.modulith.starter.test)
}

licensee {
    // lib-recur and what it needs give a wrong address of the license.
    allowUrl("http://www.apache.org/license/LICENSE-2.0.txt") { because("Apache-2.0") }
}

// What is measured runs with them too: another collector has other pauses.
val memoryFlags = listOf(
    "-XX:+UseZGC",
    // All of it at the start: a heap that grows, or memory touched for the first time, would hold the world up in play.
    "-Xms3g",
    "-Xmx3g",
    "-XX:+AlwaysPreTouch",
    // The code cache too. A compiler thread grows it under a lock of the JVM the world loop needs, and the kernel makes it
    // wait while anybody reads /proc/<pid>/smaps of the server (#708).
    "-XX:InitialCodeCacheSize=240m",
    "-XX:ReservedCodeCacheSize=240m",
    // Twice: the JDK counts the geodata tiles against it, Netty its buffers with a counter of its own.
    "-XX:MaxDirectMemorySize=1g",
)

application {
    applicationName = "game-server"
    mainClass = "app.l2nx.highfive.boot.HighFiveApplication"
    applicationDefaultJvmArgs = applicationDefaultJvmArgs + memoryFlags
}

distributions {
    main {
        contents {
            from("../datapack")
        }
    }
}

tasks.withType<Test>().configureEach {
    maxHeapSize = "4g"
    // FirstEntry reads HotSpot's timer of class initializers from a bean in a package the JDK does not export.
    jvmArgs("--add-exports=java.management/sun.management=ALL-UNNAMED")
    // The server of the tests reads a copy of it: without this a change of the data alone runs none of them.
    inputs.files(fileTree("../datapack") { include("config/**", "data/**") })
        .withPropertyName("datapack")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    // The tests run in build/test-distribution; the frozen legacy violations are committed with the sources.
    val archunitStore = layout.projectDirectory.dir("src/test/archunit-store")
    systemProperty("archunit.freeze.store.default.path", archunitStore.asFile.absolutePath)
    inputs.files(archunitStore.asFileTree).withPropertyName("archunitStore").withPathSensitivity(PathSensitivity.RELATIVE)
    // Store-rewriting flags are forwarded only when passed explicitly with -P.
    listOf("freeze.refreeze", "freeze.store.default.allowStoreCreation").forEach { key ->
        providers.gradleProperty("archunit.$key").orNull?.let { systemProperty("archunit.$key", it) }
    }
}

val questRecordTag = "quest-record"

// Only the recording binds the clock of the server fixtures. They stay off the classpath of `test`, whose architecture
// rules read every jar there as production code.
val questRecordFixtures = configurations.create("questRecordFixtures") {
    isCanBeConsumed = false
    isTransitive = false
    attributes { attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME)) }
}

dependencies {
    testCompileOnly(testFixtures(project(":chronicles:high-five:server")))
    questRecordFixtures(testFixtures(project(":chronicles:high-five:server")))
}

val fightSpeedTag = "fight-speed"
val wornRecordTag = "worn-record"

tasks.test {
    useJUnitPlatform { excludeTags(questRecordTag, fightSpeedTag, wornRecordTag) }
}

tasks.register<Test>("measureFights") {
    group = "verification"
    description = "Prints what a blow and a cast cost on the booted server. Compare two versions in turns on one machine."
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform { includeTags(fightSpeedTag) }
    // The assertions of tests check the owner of the loop on every call, which costs more than what is measured.
    enableAssertions = false
    // Not those of the other tests, whose heap grows while they run.
    minHeapSize = null
    maxHeapSize = null
    jvmArgs(memoryFlags)
    // The same for the search for leaked buffers, which notes a stack trace for every byte written.
    systemProperty("io.netty.leakDetection.level", "disabled")
    testLogging.showStandardStreams = true
    outputs.upToDateWhen { false }
}

tasks.register<Test>("recordWorn") {
    group = "verification"
    description = "Writes what every item and armor set does to its wearer to build/worn-records, to compare two versions."
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform { includeTags(wornRecordTag) }
    systemProperty("worn.records", layout.buildDirectory.dir("worn-records").get().asFile.absolutePath)
    outputs.upToDateWhen { false }
}

// It plays every quest for minutes and checks nothing, so `test`, and with it `build`, leaves it out.
tasks.register<Test>("recordQuests") {
    group = "verification"
    description = "Writes the answers of every quest to build/quest-records, to compare a rewritten script with its old version."
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath + questRecordFixtures
    useJUnitPlatform { includeTags(questRecordTag) }
    systemProperty("quest.sources", layout.projectDirectory.dir("../scripts/src/main/java").asFile.absolutePath)
    // The record names the line of an exception; without this the JVM leaves the trace out of one thrown often.
    jvmArgs("-XX:-OmitStackTraceInFastThrow")
    // quest.names: a regular expression; quest.plans: the folder of an older record whose cases are played again.
    listOf("quest.names", "quest.plans").forEach { key ->
        providers.gradleProperty(key).orNull?.let { systemProperty(key, it) }
    }
    systemProperty("quest.records", layout.buildDirectory.dir("quest-records").get().asFile.absolutePath)
    outputs.upToDateWhen { false }
}
