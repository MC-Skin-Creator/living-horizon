package fr.clixmods.trailer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/**
 * What the script outside asks of the game, one line of JSON each way, on this computer alone.
 * {@code {"classes": folder, "script": class, "args": {...}}} loads a {@link Script} afresh and runs
 * it, so that a shot is changed and filmed again without starting the game again; {@code {"stop": true}}
 * closes the game; {@code {}} says whether a world is open.
 */
final class Remote {
    private Remote() {
    }

    static void start(int port) {
        if (port == 0) return;
        Thread thread = new Thread(() -> listen(port), "lh-director-remote");
        thread.setDaemon(true);
        thread.start();
    }

    private static void listen(int port) {
        try (ServerSocket server = new ServerSocket(port, 5, InetAddress.getLoopbackAddress())) {
            while (true) {
                Socket socket = server.accept();
                Thread thread = new Thread(() -> serve(socket), "lh-director-script");
                thread.setDaemon(true);
                thread.start();
            }
        } catch (IOException e) {
            Director.LOG.error("No remote", e);
        }
    }

    private static void serve(Socket socket) {
        try (socket; BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             PrintStream out = new PrintStream(socket.getOutputStream(), true, StandardCharsets.UTF_8)) {
            for (String line = in.readLine(); line != null; line = in.readLine()) out.println(answer(line));
        } catch (IOException e) {
            Director.LOG.info("A script left: {}", e.toString());
        }
    }

    private static String answer(String line) {
        JsonObject answer = new JsonObject();
        try {
            JsonObject asked = JsonParser.parseString(line).getAsJsonObject();
            Minecraft minecraft = Minecraft.getInstance();
            if (asked.has("stop")) {
                minecraft.execute(minecraft::stop);
                answer.addProperty("ok", true);
            } else if (asked.has("script")) {
                URL folder = Path.of(asked.get("classes").getAsString()).toUri().toURL();
                // Closed once run: Windows holds an open folder, and the next build writes there.
                try (URLClassLoader loader = new URLClassLoader(new URL[]{folder}, Remote.class.getClassLoader())) {
                    Script script = (Script) loader.loadClass(asked.get("script").getAsString()).getDeclaredConstructor().newInstance();
                    Object result = script.run(asked.has("args") ? asked.getAsJsonObject("args") : new JsonObject());
                    answer.addProperty("ok", true);
                    JsonElement said = result instanceof JsonElement json ? json : JsonParser.parseString(Director.json(result));
                    answer.add("result", said);
                }
            } else {
                answer.addProperty("ok", true);
                answer.addProperty("world", minecraft != null && minecraft.level != null && minecraft.player != null
                        && minecraft.gui.screen() == null && minecraft.gui.overlay() == null);
                answer.addProperty("screen", minecraft == null || minecraft.gui == null || minecraft.gui.screen() == null
                        ? null : minecraft.gui.screen().getClass().getSimpleName());
            }
        } catch (Throwable e) {
            StringWriter trace = new StringWriter();
            e.printStackTrace(new PrintWriter(trace));
            answer.addProperty("ok", false);
            answer.addProperty("error", trace.toString());
        }
        return answer.toString();
    }
}
