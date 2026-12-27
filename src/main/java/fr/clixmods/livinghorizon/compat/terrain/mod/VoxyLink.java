package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.compat.InstalledMod;
import fr.clixmods.livinghorizon.compat.Links;
import fr.clixmods.livinghorizon.compat.VersionTable;
import fr.clixmods.livinghorizon.platform.Platform;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.atomic.AtomicLong;

/**
 * What {@link VoxyDepth} (its depth), {@link VoxyWorld} (its world) and {@link VoxyFog} (its fog) share of
 * Voxy: the mod as installed, its renderer and its settings. Voxy has no API, and changed its classes more
 * than any other: what changed from version to version is a {@link VersionTable} each, chosen here
 * ({@link #choose}), which says in {@code /livinghorizon lod} how the installed version is read.
 */
final class VoxyLink {
    static final String CORE = "me.cortex.voxy.client.core.";
    private static final Links.Status STATUS = new Links.Status();
    /** How often {@code VoxyRenderSystemMixin} ran: never, with Voxy drawing, means {@code renderOpaque} was renamed. */
    private static final AtomicLong TARGET_HOOK = new AtomicLong();
    private static boolean ready, linked;

    private static InstalledMod mod;
    private static VoxyRenderer renderer;
    /** Null where its settings are not read: how far it draws and its fog are not known then. */
    private static @Nullable VoxySettings settings;

    private VoxyLink() {
    }

    /** Whether Voxy is there, in a version whose renderer this mod knows. */
    static synchronized boolean linked() {
        if (ready) return linked;
        ready = true;
        if (!Platform.isModLoaded("voxy")) {
            STATUS.set("not installed");
            return false;
        }
        try {
            link(InstalledMod.of("Voxy", "voxy"));
            linked = true;
            STATUS.set("linked");
        } catch (ReflectiveOperationException | LinkageError e) {
            STATUS.set("off: " + e);
            LivingHorizonClient.LOGGER.warn("Voxy found, but not the version this mod knows: distant mobs show through its terrain", e);
        }
        return linked;
    }

    static void link(InstalledMod installed) throws ReflectiveOperationException {
        mod = installed;
        renderer = choose(VoxyRenderer.VERSIONS);
        settings = chooseOptional(VoxySettings.VERSIONS, "its settings not read: neither its render distance nor its fog");
    }

    /** Voxy as installed here, once {@link #linked}. */
    static InstalledMod mod() {
        return mod;
    }

    static VoxyRenderer renderer() {
        return renderer;
    }

    static @Nullable VoxySettings settings() {
        return linked() ? settings : null;
    }

    /** How the installed version is read, of one of the parts of Voxy that changed from version to version. */
    static <T> T choose(VersionTable<T> versions) throws ReflectiveOperationException {
        return Links.choose(versions, mod, STATUS);
    }

    /** {@link #choose}, for a part the mod can do without: null then, {@code without} noted. */
    static <T> @Nullable T chooseOptional(VersionTable<T> versions, String without) {
        return Links.chooseOptional(versions, mod, STATUS, without);
    }

    /** Something one of its parts does without on this version. */
    static void fallback(String what) {
        STATUS.fallback(what);
    }

    /** Called by {@code VoxyRenderSystemMixin}: its hook still finds {@code renderOpaque}. */
    static void targetHooked() {
        TARGET_HOOK.incrementAndGet();
    }

    /** For {@code /livinghorizon lod}. */
    static String status() {
        linked();
        if (!linked) return STATUS.describe();
        return STATUS.describe() + "; renderOpaque hook called " + TARGET_HOOK.get() + " times";
    }
}
