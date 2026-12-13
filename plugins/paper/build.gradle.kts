plugins {
    java
}

// The mod's version and the plugins' dependencies, from the mod's own file: the top-level keys of
// stonecutter.properties.toml, before its first table, never a version written here.
val modRoot = rootDir.parentFile
val properties: Map<String, String> = modRoot.resolve("stonecutter.properties.toml").readLines()
    .takeWhile { !it.trimStart().startsWith("[") }
    .mapNotNull { Regex("""^\s*([\w.]+)\s*=\s*"([^"]*)"""").find(it) }
    .associate { it.groupValues[1] to it.groupValues[2] }

fun prop(key: String): String = properties[key] ?: error("$key is not set in stonecutter.properties.toml")

group = prop("mod.group")
version = prop("mod.version")
base.archivesName = "${prop("mod.id")}-plugin"

repositories {
    maven("https://repo.papermc.io/repository/maven-public/") {
        name = "PaperMC"
        content {
            includeGroup("io.papermc.paper")
            includeGroup("com.mojang")
            includeGroup("net.md-5")
        }
    }
    mavenCentral()
}

// The mod's code that knows nothing of the game, compiled into the plugin as it is: the message
// layout, the world's file, the owner's settings and what is shared with whom. Never copied: a
// change there reaches every plugin at once, and the plugin's tests run the mod's tests of it.
val shared = listOf(
    "fr/clixmods/livinghorizon/JsonStore.java",
    "fr/clixmods/livinghorizon/Profile.java",
    "fr/clixmods/livinghorizon/ServerConfig.java",
    "fr/clixmods/livinghorizon/track/MobKinds.java",
    "fr/clixmods/livinghorizon/track/PlayerLists.java",
    "fr/clixmods/livinghorizon/track/PositionsMessage.java",
    "fr/clixmods/livinghorizon/track/PublishPhase.java",
    "fr/clixmods/livinghorizon/track/PublisherCore.java",
    "fr/clixmods/livinghorizon/track/ShareRules.java",
)
val sharedTests = listOf(
    "fr/clixmods/livinghorizon/JsonStoreTest.java",
    "fr/clixmods/livinghorizon/ServerConfigTest.java",
    "fr/clixmods/livinghorizon/track/MobKindsTest.java",
    "fr/clixmods/livinghorizon/track/PositionsFileTest.java",
    "fr/clixmods/livinghorizon/track/PositionsMessageTest.java",
    "fr/clixmods/livinghorizon/track/PublishPhaseTest.java",
    "fr/clixmods/livinghorizon/track/PublisherCoreTest.java",
    "fr/clixmods/livinghorizon/track/ShareRulesTest.java",
)

val sharedSources by tasks.registering(Sync::class) {
    from(modRoot.resolve("src/main/java")) { include(shared) }
    into(layout.buildDirectory.dir("shared/main"))
}
val sharedTestSources by tasks.registering(Sync::class) {
    from(modRoot.resolve("src/test/java")) { include(sharedTests) }
    into(layout.buildDirectory.dir("shared/test"))
}

sourceSets {
    main { java.srcDir(sharedSources) }
    test { java.srcDir(sharedTestSources) }
}

java {
    // The oldest Paper the jar runs on (1.20.1) runs on Java 17.
    toolchain.languageVersion = JavaLanguageVersion.of(17)
    withSourcesJar()
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:${prop("plugin.paper_api")}")
    compileOnly("org.jspecify:jspecify:${prop("plugin.jspecify")}")
    testImplementation("io.papermc.paper:paper-api:${prop("plugin.paper_api")}")
    testImplementation("org.jspecify:jspecify:${prop("plugin.jspecify")}")
    testImplementation(platform("org.junit:junit-bom:${prop("deps.junit")}"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 17
}

tasks.test {
    useJUnitPlatform()
}

// The same sources compiled against the newest Paper API, still for Java 17: the jar is built
// against the oldest, and a method removed since would only fail on a newer server. Its API is
// built for a newer Java, read by that Java's compiler.
val newestApi by configurations.creating
dependencies {
    newestApi("io.papermc.paper:paper-api:${prop("plugin.paper_api_newest")}")
    newestApi("org.jspecify:jspecify:${prop("plugin.jspecify")}")
}
val checkNewestApi by tasks.registering(JavaCompile::class) {
    description = "Compiles the plugin against the newest Paper API."
    group = "verification"
    source = sourceSets.main.get().java
    classpath = newestApi
    destinationDirectory = layout.buildDirectory.dir("newest-api")
    javaCompiler = javaToolchains.compilerFor { languageVersion = JavaLanguageVersion.of(25) }
    options.release = 17
}
tasks.check { dependsOn(checkNewestApi) }

tasks.processResources {
    val expand = mapOf("version" to project.version, "apiVersion" to prop("plugin.api_version"))
    inputs.properties(expand)
    filesMatching("plugin.yml") { expand(expand) }
}

tasks.jar {
    from(modRoot.resolve("LICENSE")) { rename { "LICENSE_livinghorizon" } }
}
