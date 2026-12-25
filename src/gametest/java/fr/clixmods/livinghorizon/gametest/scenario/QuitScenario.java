package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.DepthFar;
import fr.clixmods.livinghorizon.render.impostor.BakeThread;
import fr.clixmods.livinghorizon.render.impostor.PictureBurst;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.Map;

/**
 * The game closed while the picture thread draws, with minutes of figures waiting: its process
 * must end. Closing the window under that thread froze the game for good, about once in three
 * runs (with OpenGL, on llvmpipe: each waited for the driver's threads). Last of the scenarios,
 * since the game closes after it. A game that has not ended in time is killed, and one that ends
 * with the thread still there had only luck: both fail the run.
 */
public final class QuitScenario implements Scenario {
    private static final String PICTURE_THREAD = "Living Horizon picture drawing";
    /** Seconds of work: thousands are drawn a second with OpenGL, one a frame with Vulkan. */
    private static final int FIGURES = 200_000, FIGURES_VULKAN = 5_000;
    /** Far more than closing takes, here where everything is drawn on the CPU. */
    private static final long LIMIT_MILLIS = 30_000;

    @Override
    public String name() {
        return "quit";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> PictureBurst.load());
        context.waitTicks(20);
        int figures = context.computeOnClient(minecraft -> DepthFar.openGl()) ? FIGURES : FIGURES_VULKAN;
        int taken = context.computeOnClient(minecraft -> PictureBurst.queue(figures));
        if (taken < figures) throw new AssertionError("quit: the picture thread took " + taken + " figures of " + figures);
        context.waitTicks(40);
        int waiting = context.computeOnClient(minecraft -> BakeThread.waiting());
        Scene.log("quit with " + waiting + " figures waiting of " + figures);
        // It takes no more once it failed.
        boolean works = context.computeOnClient(minecraft -> PictureBurst.queue(1)) == 1;
        if (!works || waiting == 0 || waiting == figures) throw new AssertionError("quit: the picture thread is not at work");
        Thread watch = new Thread(QuitScenario::killIfStuck, "quit scenario watch");
        // Never what keeps the game from ending.
        watch.setDaemon(true);
        watch.start();
        Runtime.getRuntime().addShutdownHook(new Thread(QuitScenario::failIfDrawing, "quit scenario check"));
    }

    /** Once the game is closed: the picture thread must have ended before its window did. */
    private static void failIfDrawing() {
        for (Thread thread : Thread.getAllStackTraces().keySet()) {
            if (!thread.getName().startsWith(PICTURE_THREAD)) continue;
            print("quit AssertionError: the game closed under \"" + thread.getName() + "\"");
            Runtime.getRuntime().halt(1);
        }
        print("quit: the picture thread ended before the game");
    }

    /** Past the game's log, which is closed as the process ends. */
    private static void print(String message) {
        new PrintStream(new FileOutputStream(FileDescriptor.out), true).println("LHTEST " + message);
    }

    private static void killIfStuck() {
        try {
            Thread.sleep(LIMIT_MILLIS);
        } catch (InterruptedException e) {
            return;
        }
        Scene.log("quit AssertionError: the game has not ended " + LIMIT_MILLIS / 1000 + " s after the last scenario");
        for (Map.Entry<Thread, StackTraceElement[]> thread : Thread.getAllStackTraces().entrySet()) {
            String name = thread.getKey().getName();
            if (!name.equals("Render thread") && !name.startsWith(PICTURE_THREAD)) continue;
            for (StackTraceElement at : thread.getValue()) Scene.log("quit " + name + ": " + at);
        }
        Runtime.getRuntime().halt(1);
    }
}
