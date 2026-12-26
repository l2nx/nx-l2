plugins {
    id("nx-l2.java-conventions")
    `java-test-fixtures`
    alias(libs.plugins.protobuf)
}

dependencies {
    api(libs.grpc.protobuf)
    api(libs.grpc.stub)
    api(libs.protobuf.java)
    implementation(project(":libs:logging"))
    implementation(libs.spring.boot.autoconfigure)
    implementation(libs.spring.boot.starter.validation)
    // Each server brings its side through its starter; the auto-configuration activates the side it finds.
    compileOnly(platform(libs.spring.boot.dependencies))
    compileOnly(libs.spring.boot.grpc.server)
    compileOnly(libs.spring.boot.grpc.client)
    annotationProcessor(platform(libs.spring.boot.dependencies))
    annotationProcessor(libs.spring.boot.configuration.processor)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.boot.starter.grpc.server)
    testImplementation(libs.spring.boot.starter.grpc.client)
    testImplementation(libs.grpc.inprocess)
    testImplementation(libs.netty.pkitesting)

    testFixturesImplementation(platform(libs.spring.boot.dependencies))
    testFixturesApi(libs.grpc.stub)

    constraints {
        listOf(libs.bcpkix, libs.bcprov, libs.bcutil).forEach {
            testImplementation(it) {
                because("netty-pkitesting brings a version with known vulnerabilities; the three are released together")
            }
        }
    }
}

// protoc and protoc-gen-grpc-java take the versions of the protobuf-java and grpc-java runtimes in the Spring Boot BOM.
fun bomVersionOf(library: Provider<MinimalExternalModuleDependency>): String {
    val module = library.get().module
    val graph = configurations.detachedConfiguration(
        dependencies.platform(libs.spring.boot.dependencies.get()),
        // GitHub reports vulnerabilities of this graph too, and no constraint of the project reaches it.
        (dependencies.create(module.toString()) as ModuleDependency).apply { isTransitive = false },
    )
    return graph.incoming.resolutionResult.allComponents
        .mapNotNull { it.moduleVersion }
        .single { it.group == module.group && it.name == module.name }
        .version
}

protobuf {
    protoc {
        artifact = "${libs.protoc.asProvider().get().module}:${bomVersionOf(libs.protobuf.java)}"
    }
    plugins {
        create("grpc") {
            artifact = "${libs.protoc.gen.grpc.java.get().module}:${bomVersionOf(libs.grpc.stub)}"
        }
    }
    generateProtoTasks {
        all().configureEach {
            plugins {
                // The default @javax.annotation.Generated would need javax.annotation-api for nothing.
                create("grpc") {
                    option("@generated=omit")
                }
            }
        }
    }
}
