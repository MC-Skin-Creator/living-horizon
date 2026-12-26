package fr.clixmods.livinghorizon.compat;

import org.junit.jupiter.api.Assumptions;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The jars another mod published, one a version, for a test that links each: downloaded by
 * {@code .claude/skills/far-terrain-mod/jars.py} into {@code build/mod-jars/<slug>/}, named
 * {@code <version>__<minecraft>.jar}, or in the folder of the environment variable {@code LH_MOD_JARS}.
 * Without them (the CI) the test is skipped. Nothing of a jar is started but what a link itself starts.
 */
public final class ModJars {
    /** One of them. */
    public record Jar(String name, ModVersion version, String minecraft, InstalledMod mod) {
    }

    private ModJars() {
    }

    public static List<Jar> of(String slug, String modName) throws IOException {
        String given = System.getenv("LH_MOD_JARS");
        Path folder = Path.of(given == null ? "build/mod-jars" : given).resolve(slug);
        for (Path up = Path.of("").toAbsolutePath(); given == null && up != null && !Files.isDirectory(folder); up = up.getParent()) {
            folder = up.resolve("build/mod-jars").resolve(slug);
        }
        Assumptions.assumeTrue(Files.isDirectory(folder), "no jars of " + slug + ": see jars.py of the far-terrain-mod skill");
        List<Jar> jars = new ArrayList<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "*__*.jar")) {
            for (Path file : files) {
                String[] name = file.getFileName().toString().replaceAll("\\.jar$", "").split("__");
                ClassLoader loader = new Loader(file.toUri().toURL());
                ModVersion version = ModVersion.of(name[0]);
                jars.add(new Jar(String.join(" for ", name), version, name[1],
                        new InstalledMod(modName, version, type -> Class.forName(type, false, loader))));
            }
        }
        return jars;
    }

    /** Whether a line of a {@link VersionTable}, as it says its versions, names this one. */
    public static boolean names(String versions, ModVersion version) {
        String from = versions.startsWith("from ") ? versions.substring(5).split(",")[0] : null;
        String before = versions.contains("before ") ? versions.substring(versions.indexOf("before ") + 7) : null;
        return (from == null || version.compareTo(ModVersion.of(from)) >= 0)
                && (before == null || version.compareTo(ModVersion.of(before)) < 0);
    }

    /** The jar's classes, and an empty one for each of the game's it names that is not here under that name. */
    private static final class Loader extends URLClassLoader {
        Loader(URL jar) {
            super(new URL[]{jar}, ModJars.class.getClassLoader());
        }

        @Override
        protected Class<?> findClass(String name) throws ClassNotFoundException {
            try (InputStream in = getResourceAsStream(name.replace('.', '/') + ".class")) {
                if (in != null) {
                    byte[] bytes = in.readAllBytes();
                    // A jar for 26.x is made for a newer Java than an older game's tests run on: its members are read all the same.
                    int newest = 44 + Runtime.version().feature(), made = (bytes[6] & 0xFF) << 8 | bytes[7] & 0xFF;
                    if (made > newest) {
                        bytes[6] = (byte) (newest >> 8);
                        bytes[7] = (byte) newest;
                    }
                    return defineClass(name, bytes, 0, bytes.length);
                }
            } catch (IOException e) {
                throw new ClassNotFoundException(name, e);
            }
            if (!name.startsWith("net.minecraft.") && !name.startsWith("com.mojang.")) throw new ClassNotFoundException(name);
            ClassWriter empty = new ClassWriter(0);
            empty.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, name.replace('.', '/'), null, "java/lang/Object", null);
            empty.visitEnd();
            byte[] bytes = empty.toByteArray();
            return defineClass(name, bytes, 0, bytes.length);
        }
    }
}
