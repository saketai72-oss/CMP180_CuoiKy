package chess.server.discovery;

import chess.common.util.NetworkUtils;

import java.net.DatagramPacket;
import java.net.InetAddress;
import java.net.MulticastSocket;
import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;
import java.util.function.IntSupplier;

/**
 * Periodic UDP Multicast beacon broadcasting LAN chess server availability (CMP180 Ch. 7 & 8).
 * Packet format: CHESS_SERVER|<serverName>|<hostIp>|<tcpPort>|<rmiPort>|<waitingRooms>|<onlinePlayers>
 */
public class MulticastBeacon extends Thread {
    private final String serverName;
    private final String advertisedIp;
    private final int tcpPort;
    private final int rmiPort;
    private final String multicastGroup;
    private final int multicastPort;
    private final IntSupplier waitingRoomsSupplier;
    private final IntSupplier onlinePlayersSupplier;
    private volatile boolean running = true;

    public MulticastBeacon(String serverName, String advertisedIp, int tcpPort, int rmiPort,
                           String multicastGroup, int multicastPort,
                           IntSupplier waitingRoomsSupplier, IntSupplier onlinePlayersSupplier) {
        super("MulticastBeacon");
        setDaemon(true);
        this.serverName = serverName;
        this.advertisedIp = advertisedIp;
        this.tcpPort = tcpPort;
        this.rmiPort = rmiPort;
        this.multicastGroup = multicastGroup;
        this.multicastPort = multicastPort;
        this.waitingRoomsSupplier = waitingRoomsSupplier;
        this.onlinePlayersSupplier = onlinePlayersSupplier;
    }

    public void shutdown() {
        running = false;
        interrupt();
    }

    @Override
    public void run() {
        try (MulticastSocket socket = new MulticastSocket()) {
            InetAddress group = InetAddress.getByName(multicastGroup);
            NetworkInterface nif = NetworkUtils.findMulticastInterface();
            if (nif != null) {
                try {
                    socket.setNetworkInterface(nif);
                } catch (Exception ignored) {
                }
            }
            socket.setTimeToLive(1); // Keep beacons strictly within local LAN segment

            while (running) {
                String message = String.join("|",
                        "CHESS_SERVER",
                        serverName.replace("|", " "),
                        advertisedIp,
                        String.valueOf(tcpPort),
                        String.valueOf(rmiPort),
                        String.valueOf(waitingRoomsSupplier.getAsInt()),
                        String.valueOf(onlinePlayersSupplier.getAsInt())
                );
                byte[] data = message.getBytes(StandardCharsets.UTF_8);
                DatagramPacket packet = new DatagramPacket(data, data.length, group, multicastPort);
                try {
                    socket.send(packet);
                } catch (Exception sendErr) {
                    if (running) {
                        System.err.println("[MulticastBeacon] Send warning: " + sendErr.getMessage());
                    }
                }
                Thread.sleep(2000);
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            if (running) {
                System.err.println("[MulticastBeacon] Stopped: " + e.getMessage());
            }
        }
    }
}
