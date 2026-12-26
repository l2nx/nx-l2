pluginManagement {
    includeBuild("build-logic")
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
        exclusiveContent {
            forRepository { maven("https://artifacts.l2nx.online/repository/maven-oss/") }
            filter { includeGroup("app.l2nx") }
        }
    }
}

rootProject.name = "nx-l2"

include(":libs:boot", ":libs:database", ":libs:gslink", ":libs:logging", ":libs:network", ":libs:password", ":libs:protocol-p557")
include(":engine:core", ":engine:geo", ":engine:mail")
include(":login:server", ":login:boot")
include(":tools:load:core", ":tools:load:protocol-p267", ":tools:load:protocol-p557", ":tools:load:app")

val everyChronicle = rootDir.resolve("chronicles").listFiles { file -> file.isDirectory }.orEmpty().map { it.name }.sorted()
val chronicles = providers.gradleProperty("chronicles").orNull?.split(',')?.map { it.trim() } ?: everyChronicle

for (chronicle in chronicles) {
    require(rootDir.resolve("chronicles/$chronicle").isDirectory) { "Unknown chronicle: $chronicle" }
    include(":chronicles:$chronicle:server", ":chronicles:$chronicle:scripts", ":chronicles:$chronicle:boot")
}

// Its rules judge the whole repository: without a chronicle, what only that one uses would look unused.
if (chronicles.containsAll(everyChronicle)) {
    include(":architecture")
}
