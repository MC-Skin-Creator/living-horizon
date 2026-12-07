// Living Horizon for Minecraft 1.7.10 and Forge 10.13.4.1614, built with RetroFuturaGradle
// (MCP names in the sources, reobfuscated to SRG names in the jar). See README.md.
plugins {
    id("com.gtnewhorizons.retrofuturagradle") version "2.0.6"
}

// The mod version is the one every other target ships, kept in the Stonecutter properties.
val modVersion: String = run {
    val toml = rootDir.resolve("../../stonecutter.properties.toml").readText()
    Regex("""(?m)^mod\.version\s*=\s*"([^"]+)"""").find(toml)?.groupValues?.get(1)
        ?: error("mod.version not found in stonecutter.properties.toml")
}
val minecraftVersion = "1.7.10"
val forgeVersion = "10.13.4.1614"

group = "fr.clixmods"
// Named like every other target's jar, which the release and the platforms find by it:
// livinghorizon-0.20.0+mc1.7.10-forge.jar.
version = "$modVersion+mc$minecraftVersion-forge"
base.archivesName.set("livinghorizon")

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(8))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

minecraft {
    mcVersion.set(minecraftVersion)
    username.set("Developer")
    // The release and the version shown by Forge come from here.
    injectedTags.put("VERSION", modVersion)
    injectedTags.put("MC_VERSION", minecraftVersion)
    injectedTags.put("FORGE_VERSION", forgeVersion)
}

// The Tags class RetroFuturaGradle writes from injectedTags (Tags.VERSION in @Mod).
tasks.injectTags.configure {
    outputClassName.set("fr.clixmods.livinghorizon.Tags")
}

// Ubuntu's Java 8 turns on an accessibility bridge that is not installed, and LWJGL 2 fails
// to start the game's window over it.
tasks.withType<JavaExec>().configureEach {
    jvmArgs("-Djavax.accessibility.assistive_technologies=")
    // A scripted check in the game (client.Scenario), for the game-test skill's runs.
    providers.gradleProperty("lh.scenario").orNull?.let { jvmArgs("-Dlh.scenario=$it") }
}

repositories {
    maven("https://nexus.gtnewhorizons.com/repository/public/") { name = "GTNH" }
    mavenCentral()
}

dependencies {
    // The main tree's @Nullable, in the classes shared with it.
    compileOnly("org.jspecify:jspecify:1.0.0")
    testCompileOnly("org.jspecify:jspecify:1.0.0")
    // JUnit 5.13 is the last to run on Java 8.
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// The main tree's pure classes and their tests, compiled here as they are (shared-sources.txt):
// one source for both, never a copy.
val repository: File = rootDir.resolve("../..").canonicalFile
val sharedSources: List<String> = rootDir.resolve("shared-sources.txt").readLines()
    .map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }

fun shared(set: String, into: String) = tasks.register<Sync>("shared${set.replaceFirstChar { it.uppercase() }}Sources") {
    val prefix = "src/$set/java/"
    sharedSources.filter { it.startsWith(prefix) }.forEach { path ->
        val file = repository.resolve(path)
        check(file.isFile) { "shared-sources.txt names $path, which does not exist" }
        from(file) { into(path.removePrefix(prefix).substringBeforeLast('/')) }
    }
    into(layout.buildDirectory.dir(into))
}

val sharedMain = shared("main", "shared/main")
val sharedTest = shared("test", "shared/test")
sourceSets.main { java.srcDir(sharedMain) }
sourceSets.test { java.srcDir(sharedTest) }

tasks.test {
    useJUnitPlatform()
}

// mcmod.info: the version, the authors and contributors from CREDITS.md.
val contributors: List<String> = run {
    val credits = rootDir.resolve("../../CREDITS.md").readText()
    val section = credits.substringAfter("## Contributors", "").substringBefore("\n## ")
    Regex("""\[\*\*([^*]+)\*\*]""").findAll(section).map { it.groupValues[1] }.toList()
}

tasks.processResources {
    inputs.property("version", modVersion)
    inputs.property("contributors", contributors)
    filesMatching("mcmod.info") {
        expand(
            "version" to modVersion,
            "mcversion" to minecraftVersion,
            "contributors" to contributors.joinToString(", "),
        )
    }
    // The licence ships in the jar, as on every other target.
    from(rootDir.resolve("../../LICENSE")) { rename { "LICENSE_livinghorizon" } }
    // The icon is the one of every other target.
    from(rootDir.resolve("../../src/main/resources/assets/livinghorizon/icon.png")) {
        into("assets/livinghorizon")
    }
}

// What the release takes: the reobfuscated jar, in the repository's build/libs/<mod version>/,
// where every Stonecutter target's buildAndCollect puts its own.
tasks.register<Copy>("buildAndCollect") {
    group = "build"
    description = "Builds the mod jar and copies it to ../../build/libs/{mod version}/"
    dependsOn(tasks.build)
    from(tasks.named("reobfJar"))
    into(rootDir.resolve("../../build/libs/$modVersion"))
}
