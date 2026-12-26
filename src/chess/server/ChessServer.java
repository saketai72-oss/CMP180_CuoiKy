package chess.server;

import chess.common.rmi.RankingService;
import chess.common.util.NetworkUtils;
import chess.server.discovery.MulticastBeacon;
import chess.server.rmi.RankingServiceImpl;
import chess.server.storage.MatchStorage;

import java.io.File;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;

/**
 * Main concurrent TCP Chess Server hosting:
 * - TCP ServerSocket + multi-threaded ClientHandlers (CMP180 Ch. 5 & 6)
 * - UDP Multicast LAN Discovery Beacon (CMP180 Ch. 7 & 8)
 * - Embedded Java RMI RankingService Registry (CMP180 Ch. 9)
 */
public class ChessServer {
    private final String serverName;
    private final int tcpPort;
    private final int rmiPort;
    private final String multicastGroup;
    private final int multicastPort;
    private final String advertisedIp;
    private final MatchStorage storage;
    private final RoomManager roomManager;

    private ServerSocket serverSocket;
    private MulticastBeacon beacon;
    private Registry rmiRegistry;
    private RankingServiceImpl rankingService;
    private Thread acceptThread;
    private volatile boolean running = false;

    public ChessServer(String serverName, int tcpPort, int rmiPort,
                       String multicastGroup, int multicastPort,
                       String advertisedIp, File dataDir) {
        this.serverName = serverName;
        this.tcpPort = tcpPort;
        this.rmiPort = rmiPort;
        this.multicastGroup = multicastGroup;
        this.multicastPort = multicastPort;
        this.advertisedIp = advertisedIp;
        this.storage = new MatchStorage(dataDir);
        this.roomManager = new RoomManager(storage);
    }

    public void start() throws Exception {
        if (running) return;
        running = true;

        // 1. Start embedded Java RMI Registry & export RankingService (CMP180 Ch. 9, p. 91)
        System.setProperty("java.rmi.server.hostname", advertisedIp);
        rankingService = new RankingServiceImpl(storage);
        try {
            rmiRegistry = LocateRegistry.createRegistry(rmiPort);
        } catch (Exception alreadyExists) {
            rmiRegistry = LocateRegistry.getRegistry(rmiPort);
        }
        rmiRegistry.rebind(RankingService.SERVICE_NAME, rankingService);

        // 2. Open TCP ServerSocket (CMP180 Ch. 5)
        serverSocket = new ServerSocket(tcpPort);

        // 3. Start UDP Multicast LAN Discovery Beacon (CMP180 Ch. 8)
        beacon = new MulticastBeacon(
                serverName, advertisedIp, tcpPort, rmiPort,
                multicastGroup, multicastPort,
                roomManager::getWaitingRoomCount,
                roomManager::getOnlinePlayerCount
        );
        beacon.start();

        // 4. Concurrent accept loop (CMP180 Ch. 6)
        acceptThread = new Thread(this::acceptLoop, "ChessServer-Accept");
        acceptThread.start();

        System.out.println("====================================================");
        System.out.println("  CMP180 CHESS SERVER ĐANG HOẠT ĐỘNG");
        System.out.println("  Tên máy chủ : " + serverName);
        System.out.println("  IP LAN      : " + advertisedIp);
        System.out.println("  TCP Socket  : " + tcpPort);
        System.out.println("  RMI Registry: rmi://" + advertisedIp + ":" + rmiPort + "/" + RankingService.SERVICE_NAME);
        System.out.println("  Multicast   : " + multicastGroup + ":" + multicastPort + " (TTL=1)");
        System.out.println("====================================================");
    }

    private void acceptLoop() {
        while (running && serverSocket != null && !serverSocket.isClosed()) {
            try {
                Socket clientSocket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(clientSocket, roomManager);
                handler.start();
            } catch (IOException e) {
                if (running) {
                    System.err.println("[Server] Accept error: " + e.getMessage());
                }
            }
        }
    }

    public void stop() {
        running = false;
        if (beacon != null) beacon.shutdown();
        if (serverSocket != null) {
            try { serverSocket.close(); } catch (IOException ignored) {}
        }
        if (rmiRegistry != null) {
            try { rmiRegistry.unbind(RankingService.SERVICE_NAME); } catch (Exception ignored) {}
        }
        if (rankingService != null) {
            try { UnicastRemoteObject.unexportObject(rankingService, true); } catch (Exception ignored) {}
        }
    }

    public MatchStorage getStorage() { return storage; }
    public RoomManager getRoomManager() { return roomManager; }

    public static void main(String[] args) throws Exception {
        int tcpPort = args.length >= 1 ? Integer.parseInt(args[0]) : NetworkUtils.DEFAULT_TCP_PORT;
        int rmiPort = args.length >= 2 ? Integer.parseInt(args[1]) : NetworkUtils.DEFAULT_RMI_PORT;
        String serverName = args.length >= 3 ? args[2] : "Phòng Cờ HUTECH LAN";
        String lanIp = NetworkUtils.getPreferredLanAddress();

        ChessServer server = new ChessServer(
                serverName, tcpPort, rmiPort,
                NetworkUtils.MULTICAST_GROUP, NetworkUtils.MULTICAST_PORT,
                lanIp, new File("data")
        );
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        server.start();
    }
}
