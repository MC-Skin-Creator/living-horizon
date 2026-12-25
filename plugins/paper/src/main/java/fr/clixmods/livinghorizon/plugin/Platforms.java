package fr.clixmods.livinghorizon.plugin;

/** Which server platform the plugin runs on, from the classes it has. */
final class Platforms {
    private Platforms() {
    }

    /** Paper or a fork of it: its player profiles and serializers, which the plugin reads. */
    static boolean paper() {
        return present("com.destroystokyo.paper.profile.PlayerProfile");
    }

    /** Folia: regions on threads of their own, no main thread. */
    static boolean folia() {
        return present("io.papermc.paper.threadedregions.RegionizedServer");
    }

    private static boolean present(String name) {
        try {
            Class.forName(name, false, Platforms.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}
