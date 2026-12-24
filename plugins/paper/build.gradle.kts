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
            includeGroup("io.papermc")
            includeGroup("com.mojang")
            includeGroup("net.md-5")
        }
    }
    maven("https://hub.spigotmc.org/nexus/content/repositories/public/") {
        name = "Spigot"
        content {
            includeGroup("org.spigotmc")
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

// The plugin's code is compiled against the oldest Spigot API: what it calls has the same name and
// the same return types on Spigot and on Paper, which only adds to it (compiled against Paper's,
// a call returning one of Paper's own types fails on Spigot). Paper's own part (src/paper:
// PaperData, Paper's serializers) is compiled against Paper's API, and loaded on Paper only.
sourceSets {
    main { java.srcDir(sharedSources) }
    test { java.srcDir(sharedTestSources) }
    create("paper") {
        compileClasspath += main.get().output
    }
}
val paperCompileOnly by configurations.getting

java {
    // The oldest server the jar runs on (1.20.1) runs on Java 17.
    toolchain.languageVersion = JavaLanguageVersion.of(17)
    withSourcesJar()
}

dependencies {
    compileOnly("org.spigotmc:spigot-api:${prop("plugin.spigot_api")}")
    compileOnly("org.jspecify:jspecify:${prop("plugin.jspecify")}")
    compileOnly("org.slf4j:slf4j-api:${prop("plugin.slf4j")}")
    paperCompileOnly("io.papermc.paper:paper-api:${prop("plugin.paper_api")}")
    paperCompileOnly("org.jspecify:jspecify:${prop("plugin.jspecify")}")
    testImplementation("org.spigotmc:spigot-api:${prop("plugin.spigot_api")}")
    testImplementation("org.jspecify:jspecify:${prop("plugin.jspecify")}")
    testImplementation("org.slf4j:slf4j-api:${prop("plugin.slf4j")}")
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

// Both parts compiled against the newest APIs too, still for Java 17: the jar is built against the
// oldest, and a method removed since would only fail on a newer server. Those APIs are built for a
// newer Java, read by that Java's compiler.
val newestSpigot by configurations.creating
val newestPaper by configurations.creating
dependencies {
    newestSpigot("org.spigotmc:spigot-api:${prop("plugin.spigot_api_newest")}")
    newestSpigot("org.jspecify:jspecify:${prop("plugin.jspecify")}")
    newestSpigot("org.slf4j:slf4j-api:${prop("plugin.slf4j")}")
    newestPaper("io.papermc.paper:paper-api:${prop("plugin.paper_api_newest")}")
    newestPaper("org.jspecify:jspecify:${prop("plugin.jspecify")}")
}
val checkNewestSpigot by tasks.registering(JavaCompile::class) {
    description = "Compiles the plugin against the newest Spigot API."
    group = "verification"
    source = sourceSets.main.get().java
    classpath = newestSpigot
    destinationDirectory = layout.buildDirectory.dir("newest-spigot")
    javaCompiler = javaToolchains.compilerFor { languageVersion = JavaLanguageVersion.of(25) }
    options.release = 17
}
val checkNewestPaper by tasks.registering(JavaCompile::class) {
    description = "Compiles Paper's part of the plugin against the newest Paper API."
    group = "verification"
    source = sourceSets["paper"].java
    classpath = newestPaper + sourceSets.main.get().output
    destinationDirectory = layout.buildDirectory.dir("newest-paper")
    javaCompiler = javaToolchains.compilerFor { languageVersion = JavaLanguageVersion.of(25) }
    options.release = 17
}
tasks.check { dependsOn(checkNewestSpigot, checkNewestPaper) }

tasks.processResources {
    val expand = mapOf("version" to project.version, "apiVersion" to prop("plugin.api_version"))
    inputs.properties(expand)
    filesMatching("plugin.yml") { expand(expand) }
}

tasks.jar {
    from(sourceSets["paper"].output)
    from(modRoot.resolve("LICENSE")) { rename { "LICENSE_livinghorizon" } }
}
