package fr.clixmods.trailer;

import com.google.gson.JsonObject;

/** Something to do in the game, compiled outside and loaded while it runs: a place to look for, a shot to film. */
public interface Script {
    /** On a thread of its own: {@link Director#client} and {@link Director#server} reach the game's. */
    Object run(JsonObject args) throws Exception;
}
