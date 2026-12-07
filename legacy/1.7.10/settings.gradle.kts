// The Minecraft 1.7.10 port: a Gradle project of its own, apart from the Stonecutter build
// at the root, which never includes it. See README.md.
pluginManagement {
    repositories {
        maven("https://nexus.gtnewhorizons.com/repository/public/") { name = "GTNH" }
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "livinghorizon-1.7.10"
