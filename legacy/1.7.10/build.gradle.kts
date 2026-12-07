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
version = modVersion
base.archivesName.set("livinghorizon-forge-$minecraftVersion")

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
}

repositories {
    maven("https://nexus.gtnewhorizons.com/repository/public/") { name = "GTNH" }
    mavenCentral()
}

dependencies {
    testImplementation("junit:junit:4.13.2")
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
