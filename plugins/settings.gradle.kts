// The server plugins: a Gradle build of their own, apart from the mod's Stonecutter nodes, so
// that building them never configures a game version. Run from the repository's root with
// ./gradlew -p plugins build (the CI: .github/scripts/gradle.sh -p plugins build).
// .claude/skills/server-plugin/ says how they are laid out and kept in step with the mod.
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "living-horizon-plugins"

// Paper and its forks (Purpur, Pufferfish, Leaf).
include("paper")
