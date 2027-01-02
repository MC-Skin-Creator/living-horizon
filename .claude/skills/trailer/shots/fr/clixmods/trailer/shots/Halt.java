package fr.clixmods.trailer.shots;

import com.google.gson.JsonObject;
import fr.clixmods.trailer.Script;

/** Ends whatever other script is under way: a take that waits for what will not come. */
public final class Halt implements Script {
    @Override
    public Object run(JsonObject a) {
        StringBuilder out = new StringBuilder();
        Thread.getAllStackTraces().forEach((thread, stack) -> {
            if (thread == Thread.currentThread()) return;
            for (StackTraceElement at : stack) {
                if (!at.getClassName().startsWith("fr.clixmods.trailer.shots.")) continue;
                out.append(thread.getName()).append(" at ").append(at).append("; ");
                thread.interrupt();
                return;
            }
        });
        return out.isEmpty() ? "nothing was under way" : "ended " + out;
    }
}
