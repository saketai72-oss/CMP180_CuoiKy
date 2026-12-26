package chess.test;

import chess.client.net.DiscoveredServer;
import chess.client.net.MulticastDiscoveryClient;
import chess.client.net.RmiRankingClient;
import chess.client.net.TcpClient;
import chess.common.chess.GameResult;
import chess.common.chess.GameStateSnapshot;
import chess.common.chess.Move;
import chess.common.chess.PieceColor;
import chess.common.protocol.ChatMessage;
import chess.common.protocol.GamePacket;
import chess.common.protocol.GameStartPayload;
import chess.common.protocol.PacketType;
import chess.common.protocol.RoomInfo;
import chess.common.rmi.MatchRecord;
import chess.common.rmi.PlayerStats;
import chess.common.util.NetworkUtils;
import chess.server.ChessServer;

import java.io.File;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Real two-machine LAN verification runner (Host Windows <-> VMware Windows Guest).
 * Usage:
 *   Host side: java -cp out chess.test.LanCrossMachineTest host
 *   VM side  : java -cp out chess.test.LanCrossMachineTest guest [fallbackHostIp]
 */
public class LanCrossMachineTest {
    private static final int TCP_PORT = NetworkUtils.DEFAULT_TCP_PORT;
    private static final int RMI_PORT = NetworkUtils.DEFAULT_RMI_PORT;

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            System.out.println("Usage: LanCrossMachineTest <host|guest> [fallbackHostIp]");
            System.exit(1);
        }
        if ("host".equalsIgnoreCase(args[0])) {
            runHostSide();
        } else if ("guest".equalsIgnoreCase(args[0])) {
            String fallbackIp = args.length >= 2 ? args[1] : null;
            runGuestSide(fallbackIp);
        } else {
            throw new IllegalArgumentException("Unknown mode: " + args[0]);
        }
    }

    private static void runHostSide() throws Exception {
        String myIp = NetworkUtils.getPreferredLanAddress();
        System.out.println("[HOST] Local LAN IP: " + myIp);

        File testData = new File("data_lan_test");
        ChessServer server = new ChessServer(
                "CMP180-Host-LAN", TCP_PORT, RMI_PORT,
                NetworkUtils.MULTICAST_GROUP, NetworkUtils.MULTICAST_PORT,
                myIp, testData
        );
        server.start();

        TcpClient hostClient = new TcpClient();
        BlockingQueue<GamePacket> inbox = new LinkedBlockingQueue<>();
        hostClient.setListeners(inbox::add, r -> System.out.println("[HOST-CLIENT] Disconnected: " + r));

        try {
            hostClient.connect(myIp, TCP_PORT);
            hostClient.send(new GamePacket(PacketType.LOGIN, "HostPlayer"));
            check(waitFor(inbox, PacketType.LOGIN_OK, 10) != null, "Host LOGIN_OK");

            hostClient.send(new GamePacket(PacketType.CREATE_ROOM, 10));
            GamePacket created = waitFor(inbox, PacketType.ROOM_CREATED, 10);
            check(created != null, "Host ROOM_CREATED");
            RoomInfo room = created.payloadAs(RoomInfo.class);
            System.out.println("[HOST] Room ready: " + room.getRoomId() + " — waiting for VMware Guest client...");

            GamePacket start = waitFor(inbox, PacketType.GAME_START, 90);
            check(start != null, "GAME_START after VM Guest joins");
            GameStartPayload sp = start.payloadAs(GameStartPayload.class);
            System.out.println("[HOST] Match started! White=" + sp.getInitialState().getWhitePlayer()
                    + " vs Black=" + sp.getInitialState().getBlackPlayer());

            // Play Scholar's Mate as White
            hostClient.send(new GamePacket(PacketType.CHAT, "Xin chao tu may Host (" + myIp + ")!"));
            GamePacket guestChat = waitFor(inbox, PacketType.CHAT, 15);
            // Drain own echo if needed until we see guest message or accept both
            if (guestChat != null && "HostPlayer".equals(guestChat.payloadAs(ChatMessage.class).getSender())) {
                guestChat = waitFor(inbox, PacketType.CHAT, 15);
            }
            check(guestChat != null && "VMGuestPlayer".equals(guestChat.payloadAs(ChatMessage.class).getSender()),
                    "Receive chat from VMGuestPlayer");
            System.out.println("[HOST] Received chat from VM: " + guestChat.payloadAs(ChatMessage.class).getText());

            // 1. e4
            hostClient.send(new GamePacket(PacketType.MOVE_REQUEST, new Move(6, 4, 4, 4)));
            waitForTurn(inbox, PieceColor.WHITE, 20); // waits for Black's 1... e5

            // 2. Bc4
            hostClient.send(new GamePacket(PacketType.MOVE_REQUEST, new Move(7, 5, 4, 2)));
            waitForTurn(inbox, PieceColor.WHITE, 20); // waits for Black's 2... Nc6

            // 3. Qh5
            hostClient.send(new GamePacket(PacketType.MOVE_REQUEST, new Move(7, 3, 3, 7)));
            waitForTurn(inbox, PieceColor.WHITE, 20); // waits for Black's 3... Nf6

            // 4. Qxf7#
            hostClient.send(new GamePacket(PacketType.MOVE_REQUEST, new Move(3, 7, 1, 5)));
            GamePacket over = waitFor(inbox, PacketType.GAME_OVER, 20);
            check(over != null, "Host received GAME_OVER");
            GameStateSnapshot finalSnap = over.payloadAs(GameStateSnapshot.class);
            check(finalSnap.getResult() == GameResult.WHITE_WIN_CHECKMATE,
                    "Expected WHITE_WIN_CHECKMATE, got " + finalSnap.getResult());

            System.out.println("[HOST] MATCH FINISHED: " + finalSnap.getResult().getDescription());
            // Keep server alive briefly so VM guest completes RMI query cleanly
            Thread.sleep(6000);
            System.out.println("[HOST] PASS!");
        } finally {
            hostClient.disconnect();
            server.stop();
        }
    }

    private static void runGuestSide(String fallbackIp) throws Exception {
        String myIp = NetworkUtils.getPreferredLanAddress();
        System.out.println("[VM-GUEST] Local LAN IP: " + myIp);

        // Step 1: Test UDP Multicast LAN Auto-Discovery (CMP180 Ch. 8)
        CountDownLatch mcLatch = new CountDownLatch(1);
        AtomicReference<DiscoveredServer> foundServer = new AtomicReference<>();
        MulticastDiscoveryClient discovery = new MulticastDiscoveryClient(
                NetworkUtils.MULTICAST_GROUP, NetworkUtils.MULTICAST_PORT, list -> {
            for (DiscoveredServer ds : list) {
                if ("CMP180-Host-LAN".equals(ds.getServerName())) {
                    foundServer.set(ds);
                    mcLatch.countDown();
                }
            }
        });
        discovery.start();

        boolean mcFound = mcLatch.await(10, TimeUnit.SECONDS);
        discovery.shutdown();

        String hostIp;
        int tcpPort = TCP_PORT;
        int rmiPort = RMI_PORT;
        if (mcFound && foundServer.get() != null) {
            DiscoveredServer ds = foundServer.get();
            hostIp = ds.getIpAddress();
            tcpPort = ds.getTcpPort();
            rmiPort = ds.getRmiPort();
            System.out.println("[VM-GUEST] [OK] UDP Multicast discovered server: "
                    + ds.getServerName() + " @ " + hostIp + ":" + tcpPort + " (RMI " + rmiPort + ")");
        } else if (fallbackIp != null && !fallbackIp.isBlank()) {
            hostIp = fallbackIp;
            System.out.println("[VM-GUEST] [WARN] UDP Multicast not received in 10s, falling back to " + hostIp);
        } else {
            throw new AssertionError("UDP Multicast failed to discover Host server and no fallback IP provided.");
        }

        check(!myIp.equals(hostIp), "Guest IP (" + myIp + ") MUST differ from Host IP (" + hostIp + ")");
        System.out.println("[VM-GUEST] [OK] Verified two distinct LAN IPs: Guest=" + myIp + " <-> Host=" + hostIp);

        // Step 2: Test TCP Socket + Object Serialization match (CMP180 Ch. 5 & 6)
        TcpClient guest = new TcpClient();
        BlockingQueue<GamePacket> inbox = new LinkedBlockingQueue<>();
        guest.setListeners(inbox::add, r -> System.out.println("[VM-GUEST] Disconnected: " + r));

        try {
            guest.connect(hostIp, tcpPort);
            guest.send(new GamePacket(PacketType.LOGIN, "VMGuestPlayer"));
            check(waitFor(inbox, PacketType.LOGIN_OK, 10) != null, "Guest LOGIN_OK");

            GamePacket roomsPkt = waitFor(inbox, PacketType.ROOM_LIST, 10);
            @SuppressWarnings("unchecked")
            List<RoomInfo> rooms = roomsPkt != null ? (List<RoomInfo>) roomsPkt.getPayload() : List.of();
            check(!rooms.isEmpty(), "At least 1 waiting room on Host");
            String roomId = rooms.get(0).getRoomId();
            System.out.println("[VM-GUEST] Joining room " + roomId + " hosted by " + rooms.get(0).getHostName());

            guest.send(new GamePacket(PacketType.JOIN_ROOM, roomId));
            GamePacket start = waitFor(inbox, PacketType.GAME_START, 15);
            check(start != null, "Guest received GAME_START");
            check(start.payloadAs(GameStartPayload.class).getAssignedColor() == PieceColor.BLACK, "Guest is BLACK");

            // Exchange chat
            guest.send(new GamePacket(PacketType.CHAT, "Chao may Host tu may ao VMware (" + myIp + ")!"));
            GamePacket hostChat = waitFor(inbox, PacketType.CHAT, 15);
            if (hostChat != null && "VMGuestPlayer".equals(hostChat.payloadAs(ChatMessage.class).getSender())) {
                hostChat = waitFor(inbox, PacketType.CHAT, 15);
            }
            check(hostChat != null && "HostPlayer".equals(hostChat.payloadAs(ChatMessage.class).getSender()),
                    "Guest received chat from HostPlayer");
            System.out.println("[VM-GUEST] [OK] Received chat from Host: " + hostChat.payloadAs(ChatMessage.class).getText());

            // 1... e5 (after White's e4)
            waitForTurn(inbox, PieceColor.BLACK, 20);
            guest.send(new GamePacket(PacketType.MOVE_REQUEST, new Move(1, 4, 3, 4)));

            // 2... Nc6 (after White's Bc4)
            waitForTurn(inbox, PieceColor.BLACK, 20);
            guest.send(new GamePacket(PacketType.MOVE_REQUEST, new Move(0, 1, 2, 2)));

            // 3... Nf6 (after White's Qh5)
            waitForTurn(inbox, PieceColor.BLACK, 20);
            guest.send(new GamePacket(PacketType.MOVE_REQUEST, new Move(0, 6, 2, 5)));

            // Expect 4. Qxf7# GAME_OVER
            GamePacket over = waitFor(inbox, PacketType.GAME_OVER, 20);
            check(over != null, "Guest received GAME_OVER");
            GameStateSnapshot snap = over.payloadAs(GameStateSnapshot.class);
            check(snap.getResult() == GameResult.WHITE_WIN_CHECKMATE, "Guest sees WHITE_WIN_CHECKMATE");
            System.out.println("[VM-GUEST] [OK] TCP Match complete: " + snap.getResult().getDescription()
                    + " | Moves: " + snap.getMoveNotations());

            // Step 3: Test Cross-Machine Java RMI (CMP180 Ch. 9)
            RmiRankingClient rmi = new RmiRankingClient(hostIp, rmiPort);
            List<PlayerStats> lb = rmi.fetchLeaderboard();
            List<MatchRecord> history = rmi.fetchRecentMatches("VMGuestPlayer");
            check(lb.size() >= 2, "RMI Leaderboard returned >= 2 players");
            check(!history.isEmpty() && history.get(0).getPgn().contains("Qxf7#"),
                    "RMI MatchHistory contains Qxf7# PGN");
            System.out.println("[VM-GUEST] [OK] Java RMI Leaderboard from " + hostIp + ":" + rmiPort + ":");
            for (PlayerStats ps : lb) {
                System.out.println("   - " + ps.getUsername() + " | Elo=" + ps.getElo()
                        + " | W/D/L=" + ps.getWins() + "/" + ps.getDraws() + "/" + ps.getLosses());
            }
            System.out.println("[VM-GUEST] ALL CROSS-MACHINE LAN CHECKS PASSED!");
        } finally {
            guest.disconnect();
        }
    }

    private static void waitForTurn(BlockingQueue<GamePacket> inbox, PieceColor expectedTurn, int sec)
            throws InterruptedException {
        long deadline = System.currentTimeMillis() + sec * 1000L;
        while (System.currentTimeMillis() < deadline) {
            GamePacket p = inbox.poll(250, TimeUnit.MILLISECONDS);
            if (p != null && p.getType() == PacketType.GAME_STATE) {
                GameStateSnapshot s = p.payloadAs(GameStateSnapshot.class);
                if (s != null && s.getCurrentTurn() == expectedTurn) return;
            }
        }
        throw new AssertionError("Timed out waiting for turn " + expectedTurn);
    }

    private static GamePacket waitFor(BlockingQueue<GamePacket> inbox, PacketType type, int sec)
            throws InterruptedException {
        long deadline = System.currentTimeMillis() + sec * 1000L;
        while (System.currentTimeMillis() < deadline) {
            GamePacket p = inbox.poll(250, TimeUnit.MILLISECONDS);
            if (p != null && p.getType() == type) return p;
        }
        return null;
    }

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAILED: " + msg);
    }
}
