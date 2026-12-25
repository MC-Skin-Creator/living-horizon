package fr.clixmods.trailer.shots;

import com.google.gson.JsonObject;
import fr.clixmods.trailer.Director;
import fr.clixmods.trailer.Script;
import net.irisshaders.iris.Iris;

import java.io.IOException;

/** Turns the shader pack on or off ({@code on=true}), takes another ({@code pack=file.zip}), or loads it again. */
public final class Shaders implements Script {
    @Override
    public Object run(JsonObject args) throws Exception {
        return Director.client(minecraft -> {
            try {
                if (args.has("pack")) Iris.getIrisConfig().setShaderPackName(args.get("pack").getAsString());
                if (args.has("on")) Iris.getIrisConfig().setShadersEnabled(args.get("on").getAsBoolean());
                // Loading again reads the settings from their file.
                Iris.getIrisConfig().save();
                Iris.reload();
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            return Iris.getCurrentPackName() + (Iris.getCurrentPack().isPresent() ? " on" : " off");
        });
    }
}
