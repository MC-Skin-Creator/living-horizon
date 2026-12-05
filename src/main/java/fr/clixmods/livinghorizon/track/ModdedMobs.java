package fr.clixmods.livinghorizon.track;

import fr.clixmods.livinghorizon.compat.AlexsFlyers;
import fr.clixmods.livinghorizon.compat.AmbientBirds;
import fr.clixmods.livinghorizon.compat.Graveyard;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Mobs of other mods this mod knows, by type id, and what it does for them far away.
 *
 * <p>Any mob of another mod is shown far away like the game's own: it is remembered where it
 * was met and walks its loop there. A mob listed here gets more: it flies instead
 * ({@link MobFlight}), and its copy is made ready to be drawn the way that mod draws it
 * (its wings out rather than perched). Supporting another mod's mob is one entry in
 * {@link #KNOWN}; what reaches into that mod lives in {@code compat/}, by reflection, so that
 * nothing here needs it installed.
 */
public final class ModdedMobs {
    /** What this mod knows of one mob of another mod. */
    record Known(@Nullable MobFlight flight, @Nullable Consumer<Entity> prepare) {
    }

    /** Every mob of another mod known here, by type id. */
    private static final Map<String, Known> KNOWN = new HashMap<>();

    static {
        // Ambient Birds (Fabric, 1.21.2 to 1.21.10): birds this client alone sees, which perch
        // round the player and fly off in flocks. Far away they wheel in the sky, wings out.
        for (String bird : List.of("tit", "crow", "jay", "bullfinch", "sparrow", "lark", "seagull", "owl", "woodpecker")) {
            KNOWN.put("ambientbirds:" + bird, new Known(MobFlight.WHEEL, AmbientBirds::flying));
        }
        // The Graveyard (every version): crows, ravens and magpies, which fly about graveyards and
        // perch on gravestones. Far away they wheel over where they were met, wings flapping.
        for (String bird : List.of("crow", "raven", "magpie")) {
            KNOWN.put("graveyard:" + bird, new Known(MobFlight.WHEEL, Graveyard::flying));
        }
    }

    private ModdedMobs() {
    }

    /** How a mob of another mod flies far away: null for one that walks, or one not known here. */
    static @Nullable MobFlight flight(String type) {
        Known known = KNOWN.get(type);
        return known == null ? null : known.flight();
    }

    /**
     * How the copy of a mob of another mod flies far away when it was left in the air, whatever
     * its kind (Alex's Mobs' birds, Ice and Fire's dragons: {@link AlexsFlyers}); null for one that
     * walks. Asked once its copy is {@link #prepare made ready}.
     */
    static @Nullable MobFlight flight(Entity copy) {
        Boolean large = AlexsFlyers.flies(copy);
        return large == null ? null : large ? MobFlight.SOAR : MobFlight.WHEEL;
    }

    /** Makes a copy of a mob of another mod ready to be drawn far away: nothing for one not known here. */
    static void prepare(String type, Entity copy) {
        Known known = KNOWN.get(type);
        if (known != null && known.prepare() != null) known.prepare().accept(copy);
        // Left in the air: wings spread, as its mod spreads them once it has flown a while.
        if (known == null) AlexsFlyers.prepare(copy);
    }
}
