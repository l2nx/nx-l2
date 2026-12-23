// Loads the convention plugins' classpath once at the root: Spotless 8 shares one build service across modules and
// fails when each module loads the plugin into its own classloader.
plugins {
    id("nx-l2.java-conventions") apply false
    alias(libs.plugins.sonar)
}

sonar {
    properties {
        property("sonar.organization", "l2nx")
        property("sonar.projectKey", "l2nx_nx-l2")
        property("sonar.scanner.javaOpts", "-Xmx6g")
        // Tables of ids written by a script.
        property("sonar.exclusions", "**/NpcStringId.java,**/SystemMessageId.java")
    }
}
