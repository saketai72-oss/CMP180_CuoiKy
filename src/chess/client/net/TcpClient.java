package chess.client.net;

import chess.common.protocol.GamePacket;
import chess.common.protocol.PacketType;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.function.Consumer;

/**
 * Full-duplex TCP client with dedicated reader thread & object serialization (CMP180 Ch. 5 & 6).
 */
public class TcpClient {
    private final Object sendLock = new Object();
    private Socket socket;
    private ObjectOutputStream oos;
    private ObjectInputStream ois;
    private Thread readerThread;
    private volatile boolean connected = false;
    private String connectedHost;
    private int connectedPort;

    private Consumer<GamePacket> onPacket;
    private Consumer<String> onDisconnected;

    public void setListeners(Consumer<GamePacket> onPacket, Consumer<String> onDisconnected) {
        this.onPacket = onPacket;
        this.onDisconnected = onDisconnected;
    }

    public void connect(String host, int port) throws IOException {
        disconnect();
        Socket s = new Socket();
        s.connect(new InetSocketAddress(host, port), 5000);
        s.setTcpNoDelay(true);

        // Create and flush ObjectOutputStream BEFORE ObjectInputStream (anti-deadlock)
        ObjectOutputStream out = new ObjectOutputStream(new BufferedOutputStream(s.getOutputStream()));
        out.flush();
        ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(s.getInputStream()));

        synchronized (sendLock) {
            this.socket = s;
            this.oos = out;
            this.ois = in;
            this.connectedHost = host;
            this.connectedPort = port;
            this.connected = true;
        }

        readerThread = new Thread(this::readLoop, "TcpClient-Reader");
        readerThread.setDaemon(true);
        readerThread.start();
    }

    private void readLoop() {
        String reason = "Đã ngắt kết nối máy chủ.";
        try {
            while (connected && socket != null && !socket.isClosed()) {
                Object obj = ois.readObject();
                if (obj instanceof GamePacket packet) {
                    if (packet.getType() == PacketType.PING) {
                        send(new GamePacket(PacketType.PONG));
                        continue;
                    }
                    Consumer<GamePacket> listener = this.onPacket;
                    if (listener != null) {
                        listener.accept(packet);
                    }
                }
            }
        } catch (EOFException eof) {
            reason = "Máy chủ đã đóng kết nối.";
        } catch (Exception e) {
            if (connected) {
                reason = "Mất kết nối mạng: " + e.getMessage();
            }
        } finally {
            boolean wasConnected = connected;
            connected = false;
            closeStreams();
            if (wasConnected && onDisconnected != null) {
                onDisconnected.accept(reason);
            }
        }
    }

    public boolean send(GamePacket packet) {
        synchronized (sendLock) {
            if (!connected || oos == null) return false;
            try {
                oos.reset();
                oos.writeObject(packet);
                oos.flush();
                return true;
            } catch (IOException e) {
                connected = false;
                closeStreams();
                return false;
            }
        }
    }

    public void disconnect() {
        connected = false;
        closeStreams();
    }

    public boolean isConnected() { return connected; }
    public String getConnectedHost() { return connectedHost; }
    public int getConnectedPort() { return connectedPort; }

    private void closeStreams() {
        synchronized (sendLock) {
            try { if (ois != null) ois.close(); } catch (IOException ignored) {}
            try { if (oos != null) oos.close(); } catch (IOException ignored) {}
            try { if (socket != null && !socket.isClosed()) socket.close(); } catch (IOException ignored) {}
            ois = null;
            oos = null;
            socket = null;
        }
    }
}
