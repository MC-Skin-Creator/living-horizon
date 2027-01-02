package fr.clixmods.livinghorizon;

import com.google.gson.Gson;
import fr.clixmods.livinghorizon.track.MobKinds;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Each step of {@link FarConfig#migrate}: what an older file had becomes what the settings mean now. */
class FarConfigTest {
    private static final Gson GSON = new Gson();
    private static final String MANNEQUIN = "minecraft:mannequin";

    /** Settings read from a file with this text, brought up to date. */
    private static FarConfig migrated(String json) {
        FarConfig config = GSON.fromJson(json, FarConfig.class);
        FarConfig.migrate(config);
        return config;
    }

    @Test
    void leavesTheDefaultsAsTheyAre() {
        FarConfig migrated = new FarConfig();
        FarConfig.migrate(migrated);
        FarConfig fresh = new FarConfig();
        fresh.version = migrated.version;
        assertEquals(GSON.toJson(fresh), GSON.toJson(migrated));
        assertEquals(19, migrated.version);
    }

    @Test
    void leavesAnUpToDateFileAsItIs() {
        String json = "{\"version\": 11, \"minApparentPixels\": 14, \"birdSize\": 2, \"depthOcclusion\": false,"
                + " \"maxDistantMobs\": 200, \"mobMaxDistance\": 0, \"impostors\": false, \"easterEggs\": false,"
                + " \"mobTypes\": [\"minecraft:cow\"], \"stillMobTypes\": []}";
        FarConfig config = migrated(json);
        assertEquals(14, config.minApparentPixels);
        assertEquals(2, config.birdSize);
        assertFalse(config.depthOcclusion);
        assertEquals(200, config.maxDistantMobs);
        assertEquals(0, config.mobMaxDistance);
        assertEquals(Simplification.OFF, config.impostors);
        assertFalse(config.easterEggs);
        assertEquals(java.util.List.of("minecraft:cow"), config.mobTypes);
        assertEquals(java.util.List.of(), config.stillMobTypes);
    }

    @Test
    void version2ShrinksGiantPlayers() {
        assertEquals(0, migrated("{\"version\": 1, \"minApparentPixels\": 14}").minApparentPixels);
        assertEquals(14, migrated("{\"version\": 2, \"minApparentPixels\": 14}").minApparentPixels);
    }

    @Test
    void version3AddsTheBoats() {
        FarConfig config = migrated("{\"version\": 2, \"mobTypes\": [\"minecraft:cow\"]}");
        for (String type : MobKinds.TYPES) {
            if (MobKinds.isBoat(type)) assertTrue(config.mobTypes.contains(type), type);
        }
        assertFalse(migrated("{\"version\": 3, \"mobTypes\": [\"minecraft:cow\"]}").mobTypes.contains("minecraft:oak_boat"));
    }

    @Test
    void version4ShrinksTheBirds() {
        assertEquals(1, migrated("{\"version\": 3, \"birdSize\": 2}").birdSize);
        assertEquals(3, migrated("{\"version\": 3, \"birdSize\": 3}").birdSize);
        assertEquals(2, migrated("{\"version\": 4, \"birdSize\": 2}").birdSize);
    }

    @Test
    void version5AddsTheMannequins() {
        FarConfig config = migrated("{\"version\": 4, \"mobTypes\": [], \"stillMobTypes\": []}");
        assertTrue(config.mobTypes.contains(MANNEQUIN));
        assertTrue(config.stillMobTypes.contains(MANNEQUIN));
        assertFalse(migrated("{\"version\": 5, \"mobTypes\": []}").mobTypes.contains(MANNEQUIN));
    }

    @Test
    void version6TurnsTheDepthBackOn() {
        String off = "\"depthOcclusion\": false, \"hideOccludedMobs\": false, \"optOcclusionQueries\": false}";
        FarConfig old = migrated("{\"version\": 5, " + off);
        assertTrue(old.depthOcclusion && old.hideOccludedMobs && old.optOcclusionQueries);
        FarConfig kept = migrated("{\"version\": 6, " + off);
        assertFalse(kept.depthOcclusion || kept.hideOccludedMobs || kept.optOcclusionQueries);
    }

    @Test
    void version7TakesTheNewDefaults() {
        String old = "\"maxDistantMobs\": 200, \"mobMaxDistance\": 0, \"impostorDistance\": 200, \"impostors\": false}";
        FarConfig config = migrated("{\"version\": 6, " + old);
        assertEquals(512, config.maxDistantMobs);
        assertEquals(512, config.mobMaxDistance);
        assertEquals(new FarConfig().impostorDistance, config.impostorDistance);
        assertEquals(Simplification.OCTAHEDRAL, config.impostors);
        FarConfig chosen = migrated("{\"version\": 6, \"maxDistantMobs\": 300, \"mobMaxDistance\": 100}");
        assertEquals(300, chosen.maxDistantMobs);
        assertEquals(100, chosen.mobMaxDistance);
        FarConfig kept = migrated("{\"version\": 7, " + old);
        assertEquals(200, kept.maxDistantMobs);
        assertEquals(Simplification.OFF, kept.impostors);
    }

    @Test
    void version13KeepsNoLimitPastTheOldTop() {
        FarConfig unlimited = migrated("{\"version\": 12, \"maxDistantMobs\": 1000, \"maxDistantEntities\": 1000}");
        assertEquals(FarConfig.UNLIMITED_MOBS, unlimited.maxDistantMobs);
        assertEquals(FarConfig.UNLIMITED_MOBS, unlimited.maxDistantEntities);
        assertEquals(9000, unlimited.most(true, 9000));
        FarConfig chosen = migrated("{\"version\": 12, \"maxDistantMobs\": 999}");
        assertEquals(999, chosen.maxDistantMobs);
        assertEquals(1000, migrated("{\"version\": 13, \"maxDistantMobs\": 1000}").maxDistantMobs);
        assertEquals(FarConfig.UNLIMITED_OFFLINE, migrated("{\"version\": 12, \"maxOfflinePlayers\": 1000}").maxOfflinePlayers);
        // A number typed past the slider is a limit, not no limit.
        FarConfig typed = migrated("{\"version\": 13, \"maxDistantMobs\": 6000}");
        assertEquals(6000, typed.most(true, 9000));
    }

    @Test
    void version15KeepsSettingsOnTheirPreset() {
        // Saved on High before the presets set Animated Picture Distance: still on High.
        FarConfig high = migrated("{\"version\": 14, \"impostorDistance\": 256, \"maxDistantMobs\": 1500,"
                + " \"mobMaxDistance\": 1024, \"birdDensity\": 200, \"birdMaxDistance\": 1500}");
        assertEquals(QualityPreset.HIGH, QualityPreset.of(high));
        assertEquals(QualityPreset.NORMAL, QualityPreset.of(migrated("{\"version\": 14}")));
        // A custom setup keeps the default distance, and a distance written out of range is brought back.
        FarConfig custom = migrated("{\"version\": 14, \"impostorDistance\": 100}");
        assertEquals(new FarConfig().impostorAnimationDistance, custom.impostorAnimationDistance);
        assertEquals(FarConfig.MIN_ANIMATION_DISTANCE,
                migrated("{\"version\": 15, \"impostorAnimationDistance\": 1}").impostorAnimationDistance);
    }

    @Test
    void version16MovesPresetsToOctahedralPictures() {
        // On Normal and on High before the presets turned Octahedral Mode on: on them still, with it.
        FarConfig normal = migrated("{\"version\": 15, \"impostorDistance\": 128}");
        assertEquals(QualityPreset.NORMAL, QualityPreset.of(normal));
        assertEquals(Simplification.OCTAHEDRAL, normal.impostors);
        assertEquals(new FarConfig().impostorDistance, normal.impostorDistance);
        FarConfig high = migrated("{\"version\": 15, \"impostorDistance\": 256, \"maxDistantMobs\": 1500,"
                + " \"mobMaxDistance\": 1024, \"birdDensity\": 200, \"birdMaxDistance\": 1500,"
                + " \"impostorAnimationDistance\": 512}");
        assertEquals(QualityPreset.HIGH, QualityPreset.of(high));
        assertEquals(Simplification.OCTAHEDRAL, high.impostors);
        // A custom setup keeps its distance, and the mode off as it was.
        FarConfig custom = migrated("{\"version\": 15, \"impostorDistance\": 100}");
        assertEquals(100, custom.impostorDistance);
        assertEquals(Simplification.CLASSIC, custom.impostors);
        assertEquals(Simplification.CLASSIC, custom.impostorPlayers);
    }

    @Test
    void potatoIsTheLowest() {
        FarConfig potato = new FarConfig();
        QualityPreset.POTATO.apply(potato);
        FarConfig low = new FarConfig();
        QualityPreset.LOW.apply(low);
        assertEquals(QualityPreset.POTATO, QualityPreset.of(potato));
        assertTrue(potato.impostorDistance <= low.impostorDistance && potato.maxDistantMobs <= low.maxDistantMobs
                && potato.mobMaxDistance <= low.mobMaxDistance && potato.birdDensity <= low.birdDensity);
        // The cycle starts from it again after Ultra.
        FarConfig ultra = new FarConfig();
        QualityPreset.ULTRA.apply(ultra);
        assertEquals(QualityPreset.POTATO, QualityPreset.next(ultra));
    }

    @Test
    void version13GivesLimitsToWhatWasNotChosenByHand() {
        // The old High and Ultra presets go to the new ones, with limits.
        FarConfig high = migrated("{\"version\": 12, \"impostorDistance\": 256, \"maxDistantMobs\": 1000,"
                + " \"mobMaxDistance\": 1024, \"birdDensity\": 200, \"birdMaxDistance\": 1500}");
        assertEquals(QualityPreset.HIGH, QualityPreset.of(high));
        FarConfig ultra = migrated("{\"version\": 12, \"impostorDistance\": 512, \"maxDistantMobs\": 1000,"
                + " \"mobMaxDistance\": 0, \"birdDensity\": 400, \"birdMaxDistance\": 3000}");
        assertEquals(QualityPreset.ULTRA, QualityPreset.of(ultra));
        // The distances whose default was no limit.
        FarConfig distances = migrated("{\"version\": 12, \"playerMaxDistance\": 0, \"entityMaxDistance\": 0,"
                + " \"animationMaxDistance\": 0}");
        assertEquals(FarConfig.MAX_DISTANCE, distances.playerMaxDistance);
        assertEquals(FarConfig.MAX_DISTANCE, distances.entityMaxDistance);
        assertEquals(FarConfig.MAX_DISTANCE, distances.animationMaxDistance);
        // No limit set by hand, outside a preset, is kept.
        FarConfig chosen = migrated("{\"version\": 12, \"maxDistantMobs\": 1000, \"mobMaxDistance\": 0}");
        assertEquals(FarConfig.UNLIMITED_MOBS, chosen.maxDistantMobs);
        assertEquals(0, chosen.mobMaxDistance);
        assertEquals(1200, migrated("{\"version\": 12, \"playerMaxDistance\": 1200}").playerMaxDistance);
    }

    @Test
    void version8SplitsTheOutlines() {
        FarConfig glow = migrated("{\"version\": 7, \"glowOutline\": true}");
        assertTrue(glow.outlineLiveMobs && glow.outlineCopies && glow.outlinePlayers && glow.outlineImpostors);
        assertFalse(glow.outlineLeftOut);
        FarConfig debug = migrated("{\"version\": 7, \"debugOutlines\": true}");
        assertTrue(debug.outlineCopies && debug.outlineImpostors && debug.outlineLeftOut);
        assertFalse(debug.outlineLiveMobs || debug.outlinePlayers);
        FarConfig none = migrated("{\"version\": 8, \"glowOutline\": true}");
        assertFalse(none.outlineLiveMobs);
    }

    @Test
    void version9HidesThoseWhoWereHidden() {
        assertFalse(migrated("{\"version\": 8, \"offlinePose\": \"hidden\"}").offlinePlayers);
        assertTrue(migrated("{\"version\": 6, \"offlinePose\": \"sleep\"}").offlinePlayers);
        assertTrue(migrated("{\"version\": 9, \"offlinePose\": \"hidden\"}").offlinePlayers);
    }

    @Test
    void version10KeepsTheOldEasterEggSwitch() {
        assertFalse(migrated("{\"version\": 9, \"ufo\": false}").easterEggs);
        assertTrue(migrated("{\"version\": 9, \"ufo\": true}").easterEggs);
        assertTrue(migrated("{\"version\": 10, \"ufo\": false}").easterEggs);
    }

    @Test
    void version11OffersEveryOtherMob() {
        FarConfig config = migrated("{\"version\": 10, \"mobTypes\": [\"minecraft:cow\"],"
                + " \"knownModdedMobs\": [\"othermod:zombie\"]}");
        // The old defaults keep the player's choice; the game's monsters are left to be offered.
        assertTrue(config.knownMobTypes.contains("minecraft:horse"));
        assertTrue(config.knownMobTypes.contains("othermod:zombie"));
        assertFalse(config.knownMobTypes.contains("minecraft:enderman"));
        assertEquals(java.util.List.of("minecraft:cow"), config.mobTypes);
        assertFalse(migrated("{\"version\": 11, \"knownMobTypes\": []}").knownMobTypes.contains("minecraft:horse"));
    }

    @Test
    void version12SplitsTheSimplifiedFigures() {
        // The one switch off stays off for mobs and for the other entities alike.
        assertEquals(Simplification.OFF, migrated("{\"version\": 11, \"impostors\": false}").impostorEntities);
        assertTrue(migrated("{\"version\": 11, \"impostors\": true}").impostorEntities.on());
        assertTrue(migrated("{\"version\": 12, \"impostors\": false}").impostorEntities.on());
    }

    @Test
    void version17GivesEachKindTheOldOctahedralMode() {
        // Classic pictures for every kind that was on, when Octahedral Mode was off; off stays off.
        FarConfig classic = migrated("{\"version\": 16, \"impostors\": true, \"impostorEntities\": false,"
                + " \"impostorPlayers\": true, \"impostorBirds\": true, \"impostorOctahedral\": false}");
        assertEquals(Simplification.CLASSIC, classic.impostors);
        assertEquals(Simplification.OFF, classic.impostorEntities);
        assertEquals(Simplification.CLASSIC, classic.impostorPlayers);
        assertEquals(Simplification.CLASSIC, classic.impostorBirds);
        // Octahedral for them when it was on, or left out (on by default); birds have classic pictures only.
        for (String octahedral : new String[]{", \"impostorOctahedral\": true", ""}) {
            FarConfig octa = migrated("{\"version\": 16, \"impostors\": true, \"impostorEntities\": false,"
                    + " \"impostorPlayers\": true, \"impostorBirds\": false" + octahedral + "}");
            assertEquals(Simplification.OCTAHEDRAL, octa.impostors);
            assertEquals(Simplification.OFF, octa.impostorEntities);
            assertEquals(Simplification.OCTAHEDRAL, octa.impostorPlayers);
            assertEquals(Simplification.OFF, octa.impostorBirds);
        }
        // Written back by mode, without the old switch, and read again the same.
        String written = GSON.toJson(classic);
        assertTrue(written.contains("\"impostors\":\"classic\""), written);
        assertFalse(written.contains("impostorOctahedral"), written);
        FarConfig again = migrated(written);
        assertEquals(Simplification.CLASSIC, again.impostors);
        assertEquals(Simplification.OFF, again.impostorEntities);
    }

    @Test
    void version17KeepsPresetsOnThemWhateverTheOldMode() {
        // On High with Octahedral Mode on: on High still. With it off, a custom setup, as it was.
        String high = "\"impostorDistance\": 52, \"maxDistantMobs\": 1500, \"mobMaxDistance\": 1024,"
                + " \"birdDensity\": 200, \"birdMaxDistance\": 1500, \"impostorAnimationDistance\": 512";
        assertEquals(QualityPreset.HIGH, QualityPreset.of(migrated("{\"version\": 16, " + high + "}")));
        FarConfig custom = migrated("{\"version\": 16, \"impostorOctahedral\": false, " + high + "}");
        assertEquals(null, QualityPreset.of(custom));
        // A preset pictures every kind that is pictured octahedral, and leaves a kind off as it is.
        custom.impostorPlayers = Simplification.OFF;
        QualityPreset.HIGH.apply(custom);
        assertEquals(QualityPreset.HIGH, QualityPreset.of(custom));
        assertEquals(Simplification.OCTAHEDRAL, custom.impostors);
        assertEquals(Simplification.OFF, custom.impostorPlayers);
    }

    @Test
    void aModeWrittenWrongTakesItsDefault() {
        FarConfig config = migrated("{\"version\": 17, \"impostors\": \"sideways\", \"impostorEntities\": 3,"
                + " \"impostorPlayers\": \"Classic\", \"impostorBirds\": \"octahedral\"}");
        FarConfig defaults = new FarConfig();
        assertEquals(defaults.impostors, config.impostors);
        assertEquals(defaults.impostorEntities, config.impostorEntities);
        assertEquals(Simplification.CLASSIC, config.impostorPlayers);
        // Birds are never octahedral.
        assertEquals(Simplification.CLASSIC, config.impostorBirds);
    }

    @Test
    void version14ListsTheKindsSwitchedOff() {
        FarConfig config = migrated("{\"version\": 12, \"mobTypes\": [\"minecraft:cow\"],"
                + " \"knownMobTypes\": [\"minecraft:cow\", \"minecraft:horse\", \"minecraft:minecart\"],"
                + " \"seatedVehicles\": [\"minecraft:minecart\"]}");
        assertEquals(java.util.List.of("minecraft:horse"), config.hiddenMobs);
        assertTrue(migrated("{\"version\": 14, \"mobTypes\": [], \"knownMobTypes\": [\"minecraft:horse\"]}")
                .hiddenMobs.isEmpty());
    }

    @Test
    void version14HidesWhatWasTakenOutByHand() {
        // A file from before every kind was offered: the old defaults and other mods' mobs it knew.
        FarConfig config = migrated("{\"version\": 10, \"mobTypes\": [\"minecraft:cow\", \"othermod:deer\"],"
                + " \"knownModdedMobs\": [\"othermod:zombie\", \"othermod:deer\", \"othermod:boar\","
                + " \"removedmod:ghost\"]}");
        // The game's kinds were all shown by default: one missing was taken out by hand.
        assertTrue(config.hiddenMobs.contains("minecraft:horse"));
        assertTrue(config.hiddenMobs.contains(MANNEQUIN));
        assertFalse(config.hiddenMobs.contains("minecraft:cow"));
        // Never offered before: shown once the game offers it, as before this list.
        assertFalse(config.hiddenMobs.contains("minecraft:enderman"));
        // Other mods' kinds wait for the game to say which are monsters.
        assertFalse(config.hiddenMobs.contains("othermod:boar"));
        assertFalse(config.hiddenMobs.contains("othermod:zombie"));

        // Saved and read again before the game has started: still to sort.
        config = migrated(GSON.toJson(config));
        assertTrue(config.sortUnsure(java.util.Map.of("othermod:zombie", true, "othermod:boar", false,
                "othermod:deer", false)));
        // Shown by default in every version: taken out by hand.
        assertTrue(config.hiddenMobs.contains("othermod:boar"));
        assertFalse(config.showsMob("othermod:boar", false));
        // A monster, hidden by default before: no telling, so shown.
        assertFalse(config.hiddenMobs.contains("othermod:zombie"));
        assertTrue(config.showsMob("othermod:zombie", false));
        // A mod taken out since: no telling either, shown, and harmless.
        assertTrue(config.showsMob("removedmod:ghost", false));
        // Shown already: left alone.
        assertFalse(config.hiddenMobs.contains("othermod:deer"));
        // Sorted once.
        assertFalse(config.sortUnsure(java.util.Map.of()));
        assertFalse(GSON.toJson(config).contains("unsortedMobs"));
    }

    @Test
    void version14KeepsWhatTheFileAlreadyHid() {
        FarConfig config = migrated("{\"version\": 12, \"mobTypes\": [\"minecraft:cow\"],"
                + " \"knownMobTypes\": [\"minecraft:cow\", \"minecraft:horse\"],"
                + " \"hiddenMobs\": [\"minecraft:horse\", \"cobblemon:*\"]}");
        assertEquals(java.util.List.of("minecraft:horse", "cobblemon:*"), config.hiddenMobs);
        // An old file shown every kind it knew: nothing to hide.
        assertTrue(migrated("{\"version\": 1}").hiddenMobs.isEmpty());
    }

    @Test
    void keepsIdsTheGameDoesNotHave() {
        FarConfig config = migrated("{\"version\": 14, \"hiddenMobs\": [\"removedmod:ghost\", \"removedmod:*\","
                + " \"not a mob at all\"]}");
        assertEquals(java.util.List.of("removedmod:ghost", "removedmod:*", "minecraft:not a mob at all"), config.hiddenMobs);
        assertFalse(config.showsMob("removedmod:ghost", true));
        assertFalse(config.showsMob("removedmod:anything", true));
        assertTrue(config.showsMob("minecraft:horse", false));
        // Read again, written again: the same list.
        assertEquals(config.hiddenMobs, migrated(GSON.toJson(config)).hiddenMobs);
    }

    @Test
    void tidiesTheListWrittenByHand() {
        FarConfig config = migrated("{\"version\": 14, \"hiddenMobs\": [null, \"\", \"   \", \" Minecraft:Pig \","
                + " \"pig\", \"minecraft:pig\", \"Cobblemon:*\"]}");
        assertEquals(java.util.List.of("minecraft:pig", "cobblemon:*"), config.hiddenMobs);
        assertFalse(config.showsMob("minecraft:pig", true));
        assertFalse(config.showsMob("cobblemon:pokemon", false));
    }

    @Test
    void switchesWriteTheList() {
        FarConfig config = migrated("{\"version\": 14, \"mobTypes\": [\"minecraft:cow\", \"minecraft:pig\"],"
                + " \"hiddenMobs\": [\"cobblemon:*\", \"removedmod:ghost\"]}");
        // Shown, switched off: listed.
        config.setMobShown("minecraft:cow", false);
        assertTrue(config.hiddenMobs.contains("minecraft:cow"));
        assertFalse(config.mobTypes.contains("minecraft:cow"));
        // Switched off twice: listed once.
        config.setMobShown("minecraft:cow", false);
        assertEquals(1, java.util.Collections.frequency(config.hiddenMobs, "minecraft:cow"));
        // Back on: out of the list.
        config.setMobShown("minecraft:cow", true);
        assertFalse(config.hiddenMobs.contains("minecraft:cow"));
        assertTrue(config.showsMob("minecraft:cow", false));
        // Never shown (a vehicle waiting to be chosen), switched off: not listed.
        config.setMobShown("minecraft:minecart", false);
        assertFalse(config.hiddenMobs.contains("minecraft:minecart"));
        // Its whole mod hidden: the switch does nothing.
        config.setMobShown("cobblemon:pokemon", true);
        assertFalse(config.mobTypes.contains("cobblemon:pokemon"));
        assertFalse(config.showsMob("cobblemon:pokemon", false));
        // A mob of a mod taken out: listed, and shown again like any other.
        config.setMobShown("removedmod:ghost", true);
        assertFalse(config.hiddenMobs.contains("removedmod:ghost"));
        assertTrue(config.showsMob("removedmod:ghost", false));
        // Defaults: whole mods stay hidden, single kinds are shown again.
        config.setMobShown("minecraft:pig", false);
        config.resetMobs(java.util.List.of());
        assertEquals(java.util.List.of("cobblemon:*"), config.hiddenMobs);
    }

    @Test
    void hiddenMobsBeatEveryOtherChoice() {
        FarConfig config = migrated("{\"version\": 14, \"mobTypes\": [\"minecraft:cow\", \"cobblemon:pokemon\","
                + " \"minecraft:pig\"], \"hiddenMobs\": [\"minecraft:pig\", \"cobblemon:*\"]}");
        assertTrue(config.showsMob("minecraft:cow", false));
        assertTrue(config.showsMob("minecraft:zombie", true));
        assertFalse(config.showsMob("minecraft:zombie", false));
        assertFalse(config.showsMob("minecraft:pig", true));
        assertFalse(config.showsMob("cobblemon:pokemon", true));
        assertEquals("cobblemon:*", FarConfig.wholeMod("cobblemon:pokemon"));
        assertEquals("minecraft:*", FarConfig.wholeMod("pig"));
    }

    @Test
    void fillsInWhatTheFileLeftOut() {
        FarConfig config = migrated("{\"version\": 11, \"mobTypes\": null, \"hiddenBirds\": null, \"birdStyle\": null,"
                + " \"knownMobTypes\": null, \"knownVehicles\": null, \"seatedVehicles\": null, \"stillMobTypes\": null,"
                + " \"hiddenMobs\": null}");
        assertTrue(config.mobTypes.contains("minecraft:horse"));
        assertTrue(config.stillMobTypes.contains(MANNEQUIN));
        assertEquals(java.util.List.of(), config.hiddenBirds);
        assertEquals("3d", config.birdStyle);
        assertTrue(config.knownMobTypes.contains("minecraft:horse"));
        assertEquals(java.util.List.of(), config.knownVehicles);
        assertEquals(java.util.List.of(), config.seatedVehicles);
        assertEquals(java.util.List.of(), config.hiddenMobs);
    }

    @Test
    void clampsTheMemoryWrittenByHand() {
        FarConfig config = migrated("{\"version\": 10, \"impostorMobMemory\": 1, \"impostorPlayerMemory\": 999999}");
        assertEquals(FarConfig.MIN_MOB_MEMORY, config.impostorMobMemory);
        assertEquals(FarConfig.MAX_PLAYER_MEMORY, config.impostorPlayerMemory);
    }

    @Test
    void aimsForNoFrameRateUntilAsked() {
        assertFalse(new FarConfig().targetFpsOn);
        assertFalse(migrated("{\"version\": 18}").targetFpsOn);
        assertEquals(60, migrated("{\"version\": 18}").targetFps);
        assertEquals(90, migrated("{\"version\": 19, \"targetFps\": 90}").targetFps, "kept while it is off");
        assertEquals(FarConfig.MIN_TARGET_FPS, migrated("{\"version\": 19, \"targetFps\": 1}").targetFps);
    }

    @Test
    void theTargetsLimitsStayInOrder() {
        // A file from before them: what the target did then.
        FarConfig old = migrated("{\"version\": 19, \"targetFpsOn\": true}");
        assertTrue(old.targetMobs && old.targetEntities && old.targetPlayers && old.targetBirds && !old.targetOnlyLower);
        assertEquals(64, old.targetLeastMobs);
        assertEquals(FarConfig.MAX_MOBS, old.targetMostMobs);
        assertEquals(FarConfig.MAX_DISTANCE, old.targetMostPlayerDistance);
        // By hand, a least above its most, and numbers out of range.
        FarConfig c = migrated("{\"version\": 19, \"targetMostMobs\": 25, \"targetLeastMobDistance\": 9000, \"targetMostMobDistance\": 0, "
                + "\"targetLeastEntityDistance\": -3, \"targetMostPlayerDistance\": -1}");
        assertEquals(25, c.targetMostMobs);
        assertEquals(25, c.targetLeastMobs);
        assertEquals(FarConfig.MAX_DISTANCE, c.targetLeastMobDistance);
        assertEquals(1, c.targetLeastEntityDistance);
        assertEquals(0, c.targetMostPlayerDistance);
    }

    @Test
    void leavesThePicturesMemoryToTheModUnlessItWasChosen() {
        assertTrue(new FarConfig().impostorMemoryAuto);
        assertTrue(migrated("{\"version\": 18, \"impostorMobMemory\": 1024, \"impostorPlayerMemory\": 512}").impostorMemoryAuto);
        assertTrue(migrated("{\"version\": 5}").impostorMemoryAuto);
        assertFalse(migrated("{\"version\": 18, \"impostorMobMemory\": 2048}").impostorMemoryAuto);
        assertFalse(migrated("{\"version\": 18, \"impostorPlayerMemory\": 256}").impostorMemoryAuto);
        assertFalse(migrated("{\"version\": 19, \"impostorMemoryAuto\": false}").impostorMemoryAuto);
        assertTrue(migrated("{\"version\": 19, \"impostorMobMemory\": 2048}").impostorMemoryAuto, "the numbers are kept meanwhile");
    }

    @Test
    void readsTheOldNames() {
        FarConfig config = migrated("{\"version\": 10, \"voxyOcclusion\": false, \"optHiZ\": false}");
        assertFalse(config.depthOcclusion);
        assertFalse(config.optOcclusionQueries);
    }
}
