package fr.clixmods.livinghorizon;

import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

/** What the mod does on every side; a dedicated server uses this class alone. */
public class CommonProxy {
    public void preInit(FMLPreInitializationEvent event) {}

    public void init(FMLInitializationEvent event) {}

    public String side() {
        return "dedicated server";
    }
}
