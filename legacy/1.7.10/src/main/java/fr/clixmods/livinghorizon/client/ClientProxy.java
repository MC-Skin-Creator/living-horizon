package fr.clixmods.livinghorizon.client;

import fr.clixmods.livinghorizon.CommonProxy;

/** What only a client does. A dedicated server never loads this class. */
public final class ClientProxy extends CommonProxy {
    @Override
    public String side() {
        return "client";
    }
}
