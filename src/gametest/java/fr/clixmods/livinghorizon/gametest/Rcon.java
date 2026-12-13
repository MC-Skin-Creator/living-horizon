package fr.clixmods.livinghorizon.gametest;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/**
 * The console of a server the test did not start through the Fabric API (a Paper server), over the
 * game's remote console protocol: a scenario runs commands on it as an operator would.
 */
public final class Rcon implements AutoCloseable {
    private static final int LOGIN = 3, COMMAND = 2;
    private final Socket socket;
    private int request;

    public Rcon(int port, String password) throws IOException {
        socket = new Socket("127.0.0.1", port);
        socket.setSoTimeout(20_000);
        send(LOGIN, password);
        if (read() == -1) throw new IOException("the server refused the console's password");
    }

    /** Runs a command; what the server answered. */
    public String run(String command) {
        try {
            send(COMMAND, command);
            DataInputStream in = new DataInputStream(socket.getInputStream());
            int length = Integer.reverseBytes(in.readInt());
            byte[] body = in.readNBytes(length);
            Scene.log("rcon " + command);
            return new String(body, 8, Math.max(0, length - 10), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new AssertionError("the server's console did not answer " + command, e);
        }
    }

    private void send(int type, String payload) throws IOException {
        byte[] text = payload.getBytes(StandardCharsets.UTF_8);
        ByteBuffer packet = ByteBuffer.allocate(14 + text.length).order(ByteOrder.LITTLE_ENDIAN);
        packet.putInt(10 + text.length).putInt(++request).putInt(type).put(text).put((byte) 0).put((byte) 0);
        OutputStream out = socket.getOutputStream();
        out.write(packet.array());
        out.flush();
    }

    /** The id of the answer: -1 when a login is refused. */
    private int read() throws IOException {
        DataInputStream in = new DataInputStream(socket.getInputStream());
        int length = Integer.reverseBytes(in.readInt());
        ByteBuffer body = ByteBuffer.wrap(in.readNBytes(length)).order(ByteOrder.LITTLE_ENDIAN);
        return body.getInt();
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
