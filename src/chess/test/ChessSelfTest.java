package chess.test;

import chess.client.net.DiscoveredServer;
import chess.client.net.MulticastDiscoveryClient;
import chess.client.net.RmiRankingClient;
import chess.client.net.TcpClient;
import chess.common.chess.ChessEngine;
import chess.common.chess.GameResult;
import chess.common.chess.GameStateSnapshot;
import chess.common.chess.Move;
import chess.common.chess.PieceColor;
import chess.common.chess.PieceType;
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
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Standalone automated test suite (no external test framework required).
 * Run with: java -ea -cp out chess.test.ChessSelfTest
 */
public class ChessSelfTest {
    public static void main(String[] args) throws Exception {
        testFoolsMateAndPgn();
        testEnPassantAndCastling();
        testPromotionAndPinRejection();
        testEndToEndNetworkTcpRmiMulticast();
        System.out.println("\n[PASS] Tat ca cac ca kiem thu luat co, TCP Serialization, RMI va UDP Multicast deu thanh cong!");
    }

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAILED: " + msg);
    }

    private static void testFoolsMateAndPgn() {
        ChessEngine e = new ChessEngine();
        check(e.tryMove(new Move(6, 5, 5, 5)) != null, "1. f3");
        check(e.tryMove(new Move(1, 4, 3, 4)) != null, "1... e5");
        check(e.tryMove(new Move(6, 6, 4, 6)) != null, "2. g4");
        Move mate = e.tryMove(new Move(0, 3, 4, 7));
        check(mate != null && "Qh4#".equals(mate.getNotation()), "2... Qh4# expected, got " + mate);
        check(e.getResult() == GameResult.BLACK_WIN_CHECKMATE, "Expected BLACK_WIN_CHECKMATE");
        String pgn = e.toPgn("Alice", "Bob");
        check(pgn.contains("Qh4#") && pgn.contains("0-1"), "PGN should contain Qh4# and 0-1");
        System.out.println("[OK] testFoolsMateAndPgn");
    }

    private static void testEnPassantAndCastling() {
        ChessEngine e = new ChessEngine();
        // 1. e4 c5 2. e5 d5 3. exd6 (en passant)
        check(e.tryMove(new Move(6, 4, 4, 4)) != null, "e4");
        check(e.tryMove(new Move(1, 2, 3, 2)) != null, "c5");
        check(e.tryMove(new Move(4, 4, 3, 4)) != null, "e5");
        check(e.tryMove(new Move(1, 3, 3, 3)) != null, "d5");
        Move ep = e.tryMove(new Move(3, 4, 2, 3));
        check(ep != null && ep.isEnPassant(), "Expected en passant capture exd6");
        check(e.getPiece(3, 3) == null, "Captured en passant pawn must be removed from d5");

        // Continue clearing king-side for White castling: 3... e6 4. Nf3 Nc6 5. Be2 Nf6 6. O-O
        check(e.tryMove(new Move(1, 4, 2, 4)) != null, "e6");
        check(e.tryMove(new Move(7, 6, 5, 5)) != null, "Nf3");
        check(e.tryMove(new Move(0, 1, 2, 2)) != null, "Nc6");
        check(e.tryMove(new Move(7, 5, 6, 4)) != null, "Be2");
        check(e.tryMove(new Move(0, 6, 2, 5)) != null, "Nf6");
        Move castle = e.tryMove(new Move(7, 4, 7, 6));
        check(castle != null && castle.isCastle() && "O-O".equals(castle.getNotation()), "Expected O-O");
        check(e.getPiece(7, 6).getType() == PieceType.KING && e.getPiece(7, 5).getType() == PieceType.ROOK,
                "King on g1 and Rook on f1 after O-O");
        System.out.println("[OK] testEnPassantAndCastling");
    }

    private static void testPromotionAndPinRejection() {
        // Test quick promotion path: 1. a4 b5 2. axb5 a6 3. bxa6 Nc6 4. a7 Bb7 5. a8=N (Knight promotion)
        ChessEngine e = new ChessEngine();
        check(e.tryMove(new Move(6, 0, 4, 0)) != null, "a4");
        check(e.tryMove(new Move(1, 1, 3, 1)) != null, "b5");
        check(e.tryMove(new Move(4, 0, 3, 1)) != null, "axb5");
        check(e.tryMove(new Move(1, 0, 2, 0)) != null, "a6");
        check(e.tryMove(new Move(3, 1, 2, 0)) != null, "bxa6");
        check(e.tryMove(new Move(0, 1, 2, 2)) != null, "Nc6");
        check(e.tryMove(new Move(2, 0, 1, 0)) != null, "a7");
        check(e.tryMove(new Move(0, 2, 1, 1)) != null, "Bb7");
        // Capture rook on a8? Wait: rook is still on a8! Pawn on a7 cannot move forward onto a8 occupied by black rook.
        // Instead play 4... Rxa7? Let's clear a8 by moving Rb8 first:
        ChessEngine e2 = new ChessEngine();
        check(e2.tryMove(new Move(6, 0, 4, 0)) != null, "a4");
        check(e2.tryMove(new Move(1, 1, 3, 1)) != null, "b5");
        check(e2.tryMove(new Move(4, 0, 3, 1)) != null, "axb5");
        check(e2.tryMove(new Move(1, 0, 2, 0)) != null, "a6");
        check(e2.tryMove(new Move(3, 1, 2, 0)) != null, "bxa6");
        check(e2.tryMove(new Move(0, 1, 2, 2)) != null, "Nc6");
        check(e2.tryMove(new Move(2, 0, 1, 0)) != null, "a7");
        check(e2.tryMove(new Move(0, 0, 0, 1)) != null, "Rb8");
        Move promo = e2.tryMove(new Move(1, 0, 0, 0, PieceType.KNIGHT));
        check(promo != null && e2.getPiece(0, 0).getType() == PieceType.KNIGHT, "Expected promotion to Knight on a8");

        // Test rejecting move that leaves own king in check (e4 e5 Qh5 g6?? wait: let's pin f7 or move f6? Better: 1. e4 d5 2. Bb5+ c6 3. d3 -> moving c6 pawn away is illegal? No, c6 blocks check!)
        ChessEngine pin = new ChessEngine();
        check(pin.tryMove(new Move(6, 4, 4, 4)) != null, "e4");
        check(pin.tryMove(new Move(1, 3, 3, 3)) != null, "d5");
        check(pin.tryMove(new Move(7, 5, 3, 1)) != null, "Bb5+");
        // Black is in check: illegal to ignore check with a6
        check(pin.tryMove(new Move(1, 0, 2, 0)) == null, "Must not allow ignoring check");
        // Block check with c6
        check(pin.tryMove(new Move(1, 2, 2, 2)) != null, "c6 blocks check");
        check(pin.tryMove(new Move(6, 3, 5, 3)) != null, "d3");
        // Now c6 pawn is pinned by Bb5 to e8 king -> moving c6 to c5 must be rejected!
        check(pin.tryMove(new Move(2, 2, 3, 2)) == null, "Pinned c6 pawn must not be allowed to move");
        System.out.println("[OK] testPromotionAndPinRejection");
    }

    private static void testEndToEndNetworkTcpRmiMulticast() throws Exception {
        int testTcp = 15050;
        int testRmi = 11099;
        int testMc = 14446;
        File tempDir = Files.createTempDirectory("cmp180-chess-test").toFile();
        tempDir.deleteOnExit();

        ChessServer server = new ChessServer(
                "Test-LAN-Server", testTcp, testRmi,
                NetworkUtils.MULTICAST_GROUP, testMc,
                "127.0.0.1", tempDir
        );
        server.start();

        CountDownLatch multicastLatch = new CountDownLatch(1);
        AtomicReference<List<DiscoveredServer>> discoveredRef = new AtomicReference<>();
        MulticastDiscoveryClient discovery = new MulticastDiscoveryClient(
                NetworkUtils.MULTICAST_GROUP, testMc, list -> {
            if (!list.isEmpty()) {
                discoveredRef.set(list);
                multicastLatch.countDown();
            }
        });
        discovery.start();

        TcpClient alice = new TcpClient();
        TcpClient bob = new TcpClient();
        BlockingQueue<GamePacket> aliceInbox = new LinkedBlockingQueue<>();
        BlockingQueue<GamePacket> bobInbox = new LinkedBlockingQueue<>();
        alice.setListeners(aliceInbox::add, r -> {});
        bob.setListeners(bobInbox::add, r -> {});

        try {
            alice.connect("127.0.0.1", testTcp);
            bob.connect("127.0.0.1", testTcp);

            alice.send(new GamePacket(PacketType.LOGIN, "Alice"));
            bob.send(new GamePacket(PacketType.LOGIN, "Bob"));
            check(waitFor(aliceInbox, PacketType.LOGIN_OK) != null, "Alice LOGIN_OK");
            check(waitFor(bobInbox, PacketType.LOGIN_OK) != null, "Bob LOGIN_OK");

            alice.send(new GamePacket(PacketType.CREATE_ROOM, 5));
            GamePacket created = waitFor(aliceInbox, PacketType.ROOM_CREATED);
            check(created != null, "Alice ROOM_CREATED");
            RoomInfo roomInfo = created.payloadAs(RoomInfo.class);
            check(roomInfo != null && roomInfo.getRoomId().startsWith("P-"), "Valid RoomInfo");

            bob.send(new GamePacket(PacketType.JOIN_ROOM, roomInfo.getRoomId()));
            GamePacket startA = waitFor(aliceInbox, PacketType.GAME_START);
            GamePacket startB = waitFor(bobInbox, PacketType.GAME_START);
            check(startA != null && startB != null, "Both receive GAME_START");
            check(startA.payloadAs(GameStartPayload.class).getAssignedColor() == PieceColor.WHITE, "Alice is WHITE");
            check(startB.payloadAs(GameStartPayload.class).getAssignedColor() == PieceColor.BLACK, "Bob is BLACK");

            // Server-authoritative check: Bob tries to move out of turn -> ERROR
            bob.send(new GamePacket(PacketType.MOVE_REQUEST, new Move(1, 4, 3, 4)));
            check(waitFor(bobInbox, PacketType.ERROR) != null, "Server rejects Bob moving out of turn");

            // Chat check
            alice.send(new GamePacket(PacketType.CHAT, "Chúc bạn chơi vui!"));
            GamePacket chatB = waitFor(bobInbox, PacketType.CHAT);
            check(chatB != null && "Alice".equals(chatB.payloadAs(ChatMessage.class).getSender()), "Chat relayed to Bob");

            // Play Fool's Mate over TCP
            alice.send(new GamePacket(PacketType.MOVE_REQUEST, new Move(6, 5, 5, 5)));
            check(waitFor(bobInbox, PacketType.GAME_STATE) != null, "Bob receives f3");

            bob.send(new GamePacket(PacketType.MOVE_REQUEST, new Move(1, 4, 3, 4)));
            check(waitFor(aliceInbox, PacketType.GAME_STATE) != null, "Alice receives e5");

            alice.send(new GamePacket(PacketType.MOVE_REQUEST, new Move(6, 6, 4, 6)));
            check(waitFor(bobInbox, PacketType.GAME_STATE) != null, "Bob receives g4");

            bob.send(new GamePacket(PacketType.MOVE_REQUEST, new Move(0, 3, 4, 7)));
            GamePacket overA = waitFor(aliceInbox, PacketType.GAME_OVER);
            GamePacket overB = waitFor(bobInbox, PacketType.GAME_OVER);
            check(overA != null && overB != null, "Both receive GAME_OVER");
            check(overA.payloadAs(GameStateSnapshot.class).getResult() == GameResult.BLACK_WIN_CHECKMATE,
                    "Expected BLACK_WIN_CHECKMATE over TCP");

            // Verify Java RMI RankingService (CMP180 Ch. 9)
            RmiRankingClient rmi = new RmiRankingClient("127.0.0.1", testRmi);
            List<PlayerStats> lb = rmi.fetchLeaderboard();
            check(lb.size() == 2, "Leaderboard has 2 players");
            check("Bob".equals(lb.get(0).getUsername()) && lb.get(0).getWins() == 1 && lb.get(0).getElo() > 1200,
                    "Bob ranked #1 with Elo > 1200");
            check("Alice".equals(lb.get(1).getUsername()) && lb.get(1).getLosses() == 1 && lb.get(1).getElo() < 1200,
                    "Alice ranked #2 with Elo < 1200");
            List<MatchRecord> matches = rmi.fetchRecentMatches("Bob");
            check(matches.size() == 1 && matches.get(0).getPgn().contains("Qh4#"),
                    "RMI match history returns Fool's Mate PGN");

            // Verify UDP Multicast discovery (CMP180 Ch. 8)
            boolean gotBeacon = multicastLatch.await(5, TimeUnit.SECONDS);
            check(gotBeacon && discoveredRef.get() != null
                    && discoveredRef.get().stream().anyMatch(s -> s.getTcpPort() == testTcp),
                    "UDP Multicast discovery should find Test-LAN-Server");

            System.out.println("[OK] testEndToEndNetworkTcpRmiMulticast");
        } finally {
            alice.disconnect();
            bob.disconnect();
            discovery.shutdown();
            server.stop();
        }
    }

    private static GamePacket waitFor(BlockingQueue<GamePacket> queue, PacketType expected) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < deadline) {
            GamePacket p = queue.poll(250, TimeUnit.MILLISECONDS);
            if (p != null && p.getType() == expected) return p;
        }
        return null;
    }
}
