package chess.client.net;

import chess.common.util.NetworkUtils;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.MulticastSocket;
import java.net.NetworkInterface;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * UDP Multicast listener discovering LAN chess servers automatically (CMP180 Ch. 7 & 8).
 * Uses ByteArrayInputStream to parse incoming DatagramPacket payloads (CMP180 Fig. 7.2, p. 71).
 */
public class MulticastDiscoveryClient extends Thread {
    private static final long SERVER_TTL_MS = 7000L;

    private final String multicastGroup;
    private final int multicastPort;
    private final Consumer<List<DiscoveredServer>> onUpdate;
    private final Map<String, DiscoveredServer> servers = new LinkedHashMap<>();
    private volatile boolean running = true;
    private MulticastSocket socket;

    public MulticastDiscoveryClient(String multicastGroup, int multicastPort,
                                    Consumer<List<DiscoveredServer>> onUpdate) {
        super("MulticastDiscoveryClient");
        setDaemon(true);
        this.multicastGroup = multicastGroup;
        this.multicastPort = multicastPort;
        this.onUpdate = onUpdate;
    }

    public void shutdown() {
        running = false;
        if (socket != null) {
            socket.close();
        }
        interrupt();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void run() {
        InetAddress group = null;
        InetSocketAddress groupAddr = null;
        NetworkInterface nif = null;
        try {
            socket = new MulticastSocket(multicastPort);
            socket.setReuseAddress(true);
            socket.setSoTimeout(2000);

            group = InetAddress.getByName(multicastGroup);
            groupAddr = new InetSocketAddress(group, multicastPort);
            nif = NetworkUtils.findMulticastInterface();
            if (nif != null) {
                socket.joinGroup(groupAddr, nif);
            } else {
                socket.joinGroup(group);
            }

            byte[] buffer = new byte[512];
            while (running && !socket.isClosed()) {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                boolean changed = false;
                try {
                    socket.receive(packet);
                    // Read datagram bytes via ByteArrayInputStream as taught in CMP180 Fig. 7.2
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(
                            new ByteArrayInputStream(packet.getData(), packet.getOffset(), packet.getLength()),
                            StandardCharsets.UTF_8))) {
                        String line = br.readLine();
                        DiscoveredServer parsed = parseBeacon(line, packet.getAddress().getHostAddress());
                        if (parsed != null) {
                            servers.put(parsed.getKey(), parsed);
                            changed = true;
                        }
                    }
                } catch (SocketTimeoutException ignored) {
                    // Periodic sweep for expired servers
                }

                long now = System.currentTimeMillis();
                Iterator<Map.Entry<String, DiscoveredServer>> it = servers.entrySet().iterator();
                while (it.hasNext()) {
                    if (now - it.next().getValue().getLastSeenMs() > SERVER_TTL_MS) {
                        it.remove();
                        changed = true;
                    }
                }

                if (changed && onUpdate != null) {
                    List<DiscoveredServer> snapshot = new ArrayList<>(servers.values());
                    snapshot.sort(Comparator.comparing(DiscoveredServer::getServerName));
                    onUpdate.accept(snapshot);
                }
            }
        } catch (Exception e) {
            if (running) {
                System.err.println("[MulticastDiscovery] Listener warning: " + e.getMessage());
            }
        } finally {
            if (socket != null && !socket.isClosed()) {
                try {
                    if (nif != null && groupAddr != null) socket.leaveGroup(groupAddr, nif);
                    else if (group != null) socket.leaveGroup(group);
                } catch (Exception ignored) {
                }
                socket.close();
            }
        }
    }

    private static DiscoveredServer parseBeacon(String line, String senderIp) {
        if (line == null || !line.startsWith("CHESS_SERVER|")) return null;
        String[] p = line.split("\\|");
        if (p.length < 7) return null;
        try {
            String name = p[1];
            String ip = p[2].isBlank() ? senderIp : p[2];
            int tcpPort = Integer.parseInt(p[3]);
            int rmiPort = Integer.parseInt(p[4]);
            int waiting = Integer.parseInt(p[5]);
            int online = Integer.parseInt(p[6]);
            return new DiscoveredServer(name, ip, tcpPort, rmiPort, waiting, online, System.currentTimeMillis());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
