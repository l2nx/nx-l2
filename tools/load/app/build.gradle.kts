plugins {
    id("nx-l2.java-conventions")
    application
    id("org.springframework.boot")
}

configurations.configureEach {
    exclude(group = "org.springframework.boot", module = "spring-boot-starter-logging")
}

dependencies {
    implementation(project(":tools:load:core"))
    implementation(project(":tools:load:protocol-p267"))
    implementation(project(":tools:load:protocol-p557"))
    implementation(libs.commons.lang3)
    implementation(libs.postgresql)
    implementation(libs.spring.boot)
    implementation(libs.spring.boot.autoconfigure)
    implementation(libs.spring.boot.starter.log4j2)
    implementation(libs.spring.boot.starter.restclient)
    implementation(libs.spring.boot.starter.validation)
    annotationProcessor(platform(libs.spring.boot.dependencies))
    annotationProcessor(libs.spring.boot.configuration.processor)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(testFixtures(project(":libs:database")))
    testImplementation(testFixtures(project(":tools:load:core")))
    testImplementation(libs.testcontainers)
    testImplementation(libs.l2.protocol.game.p267.packet)
    testImplementation(project(":libs:protocol-p557"))
    testImplementation(project(":engine:geo"))
    // Alone: with the engine would come its asynchronous logging, which needs a library the load bots do not have.
    testImplementation(testFixtures(project(":engine:core")) as ModuleDependency) { isTransitive = false }
}

application {
    applicationName = "load"
    mainClass = "app.l2nx.load.app.LoadApplication"
}

// The integration test starts the real servers in its own copies of their distributions: it patches the game config
// and the servers write into their working dirs, while the servers' own tests run in their test-distribution in
// parallel. -Pchronicles may leave the game out.
val scenarioDistributions = mapOf(
    "login" to ":login:boot",
    "game" to ":chronicles:high-five:boot",
).mapNotNull { (name, path) -> findProject(path)?.let { name to it } }
    .associate { (name, server) ->
        val destination = layout.buildDirectory.dir("scenario-distributions/$name")
        val sync = tasks.register<Sync>("${name}ScenarioDistribution") {
            from(server.tasks.named("installDist")) {
                exclude("data/geodata/**", "log/**")
            }
            into(destination)
        }
        name to (sync to destination)
    }

val crashTag = "crash"
val serversTag = "servers"

tasks.test {
    useJUnitPlatform { excludeTags(crashTag, serversTag) }
    // CrashRoundsTest and ServerLanesTest read it.
    inputs.file(rootProject.file(".github/workflows/ci.yml"))
        .withPropertyName("workflow")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

// They wait for real servers for minutes. CI plays each lane on a machine of its own, beside the build.
val serverTest = tasks.register<Test>("serverTest") {
    description = "Plays against the real servers, -PserverTest.lane=<name> only the tests of one lane."
    group = LifecycleBasePlugin.VERIFICATION_GROUP
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    val lane = providers.gradleProperty("serverTest.lane").orNull
    useJUnitPlatform { includeTags(if (lane == null) serversTag else "$serversTag-$lane") }
    // Both change the config of the same distribution.
    mustRunAfter(tasks.test)
}

tasks.check { dependsOn(serverTest) }

// Not a part of check: it plays for minutes, and only main and the merge trains need it.
tasks.register<Test>("crashTest") {
    description = "Kills the game server under bots that hand items on, -Pcrash.seed repeats what they try, -Pcrash.round=<name> plays one round instead of all on one database, -Pcrash.assertions=false runs the server like a real one."
    group = LifecycleBasePlugin.VERIFICATION_GROUP
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    val round = providers.gradleProperty("crash.round").getOrElse("all")
    useJUnitPlatform { includeTags("$crashTag-$round") }
    // Without a filter by name Gradle takes a round that does not exist for a green run.
    filter { includeTestsMatching("*CrashRunTest") }
    // A result from the build cache would be green for a server nobody played on.
    doNotTrackState("Plays against the real servers")
    // What a green run did: how often items changed hands and how many commits were checked.
    testLogging.showStandardStreams = true
    systemProperty("log4j2.level", "INFO")
    providers.gradleProperty("crash.seed").orNull?.let { systemProperty("l2nx.crash.seed", it) }
    providers.gradleProperty("crash.assertions").orNull?.let { systemProperty("l2nx.crash.assertions", it) }
    // Both change the config of the same distribution.
    mustRunAfter(tasks.test, serverTest)
}

tasks.withType<Test>().configureEach {
    scenarioDistributions.forEach { (name, distribution) ->
        // An input: a change of a server alone would otherwise take the result of the last one from the build cache.
        inputs.files(distribution.first)
            .withPropertyName("${name}Distribution")
            .withPathSensitivity(PathSensitivity.RELATIVE)
        systemProperty("l2nx.load.test.$name-distribution", distribution.second.get().asFile.absolutePath)
    }
}

// By hand, after a change of the spawns: -Pgeodata=<directory with the .l2j files>.
tasks.register<JavaExec>("huntingPlaces") {
    description = "Makes the hunting places of the load bots from the spawns of the datapack and the geodata"
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass = "app.l2nx.load.app.seed.place.HuntingPlacesGenerator"
    args(
        rootDir.resolve("chronicles/high-five/datapack/data"),
        providers.gradleProperty("geodata").orElse("geodata").get(),
        file("src/main/resources/hunting-places.txt"),
    )
}

// By hand, for another castle or place: -Pgeodata=<directory with the .l2j files>.
tasks.register<JavaExec>("siegePlaces") {
    description = "Makes the places of the load bots at a castle from the geodata"
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass = "app.l2nx.load.app.seed.place.SiegePlacesGenerator"
    args(
        rootDir.resolve(providers.gradleProperty("geodata").orElse("geodata").get()),
        file("src/main/resources/siege-places.txt"),
    )
}
