package chess.server;

import chess.common.chess.ChessEngine;
import chess.common.chess.GameResult;
import chess.common.chess.GameStateSnapshot;
import chess.common.chess.Move;
import chess.common.chess.PieceColor;
import chess.common.protocol.ChatMessage;
import chess.common.protocol.ClockSyncPayload;
import chess.common.protocol.GamePacket;
import chess.common.protocol.GameStartPayload;
import chess.common.protocol.PacketType;
import chess.common.protocol.RoomInfo;
import chess.server.storage.MatchStorage;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Authoritative synchronized match room coordinating two players, chess rules, chat, and clock (CMP180 Ch. 3 & 6).
 */
public class GameRoom {
    public enum Status { WAITING, PLAYING, FINISHED }

    private static final DateTimeFormatter CHAT_TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final String roomId;
    private final int minutesPerSide;
    private final MatchStorage storage;
    private final RoomManager roomManager;

    private final ChessEngine engine = new ChessEngine();
    private Status status = Status.WAITING;
    private ClientHandler whitePlayer;
    private ClientHandler blackPlayer;
    private long whiteTimeMs;
    private long blackTimeMs;
    private ChessClockThread clockThread;
    private PieceColor pendingDrawOfferFrom = null;
    private boolean matchRecorded = false;

    public GameRoom(String roomId, ClientHandler host, int minutesPerSide,
                    MatchStorage storage, RoomManager roomManager) {
        this.roomId = roomId;
        this.whitePlayer = host;
        this.minutesPerSide = Math.max(1, Math.min(60, minutesPerSide));
        this.whiteTimeMs = this.minutesPerSide * 60_000L;
        this.blackTimeMs = this.minutesPerSide * 60_000L;
        this.storage = storage;
        this.roomManager = roomManager;
    }

    public String getRoomId() { return roomId; }

    public synchronized Status getStatus() { return status; }

    public synchronized RoomInfo toRoomInfo() {
        return new RoomInfo(
                roomId,
                whitePlayer != null ? whitePlayer.getUsername() : "",
                blackPlayer != null ? blackPlayer.getUsername() : "",
                minutesPerSide,
                status.name()
        );
    }

    public synchronized boolean join(ClientHandler guest) {
        if (status != Status.WAITING || blackPlayer != null || guest == whitePlayer) {
            return false;
        }
        this.blackPlayer = guest;
        this.status = Status.PLAYING;
        this.engine.reset();
        this.whiteTimeMs = minutesPerSide * 60_000L;
        this.blackTimeMs = minutesPerSide * 60_000L;
        this.pendingDrawOfferFrom = null;
        this.matchRecorded = false;

        GameStateSnapshot initial = snapshot();
        whitePlayer.setCurrentRoom(this);
        blackPlayer.setCurrentRoom(this);

        whitePlayer.send(new GamePacket(PacketType.GAME_START, new GameStartPayload(PieceColor.WHITE, initial)));
        blackPlayer.send(new GamePacket(PacketType.GAME_START, new GameStartPayload(PieceColor.BLACK, initial)));

        clockThread = new ChessClockThread(this);
        clockThread.start();
        return true;
    }

    public synchronized void handleMove(ClientHandler sender, Move requested) {
        if (status != Status.PLAYING) {
            sender.send(new GamePacket(PacketType.ERROR, "Ván đấu chưa bắt đầu hoặc đã kết thúc."));
            return;
        }
        PieceColor senderColor = colorOf(sender);
        if (senderColor == null) {
            sender.send(new GamePacket(PacketType.ERROR, "Bạn không thuộc phòng đấu này."));
            return;
        }
        if (senderColor != engine.getCurrentTurn()) {
            sender.send(new GamePacket(PacketType.ERROR, "Chưa đến lượt đi của bạn."));
            return;
        }

        Move applied = engine.tryMove(requested);
        if (applied == null) {
            sender.send(new GamePacket(PacketType.ERROR, "Nước đi không hợp lệ theo luật cờ vua."));
            return;
        }

        // Moving clears any unanswered draw offer
        pendingDrawOfferFrom = null;

        GameStateSnapshot snap = snapshot();
        broadcast(new GamePacket(PacketType.GAME_STATE, snap));

        if (engine.getResult().isGameOver()) {
            finishGame(engine.getResult());
        }
    }

    public synchronized boolean tickClock(long elapsedMs, boolean syncToClients) {
        if (status != Status.PLAYING) return false;

        if (engine.getCurrentTurn() == PieceColor.WHITE) {
            whiteTimeMs = Math.max(0, whiteTimeMs - elapsedMs);
            if (whiteTimeMs == 0) {
                engine.setResult(GameResult.BLACK_WIN_TIMEOUT);
                finishGame(GameResult.BLACK_WIN_TIMEOUT);
                return false;
            }
        } else {
            blackTimeMs = Math.max(0, blackTimeMs - elapsedMs);
            if (blackTimeMs == 0) {
                engine.setResult(GameResult.WHITE_WIN_TIMEOUT);
                finishGame(GameResult.WHITE_WIN_TIMEOUT);
                return false;
            }
        }

        if (syncToClients) {
            broadcast(new GamePacket(PacketType.CLOCK_SYNC, new ClockSyncPayload(whiteTimeMs, blackTimeMs)));
        }
        return true;
    }

    public synchronized void handleChat(ClientHandler sender, String text) {
        if (text == null || text.isBlank()) return;
        String trimmed = text.trim();
        if (trimmed.length() > 300) trimmed = trimmed.substring(0, 300);
        ChatMessage msg = new ChatMessage(sender.getUsername(), trimmed, LocalTime.now().format(CHAT_TIME));
        broadcast(new GamePacket(PacketType.CHAT, msg));
    }

    public synchronized void handleOfferDraw(ClientHandler sender) {
        if (status != Status.PLAYING) return;
        PieceColor c = colorOf(sender);
        if (c == null) return;
        pendingDrawOfferFrom = c;
        ClientHandler opponent = opponentOf(sender);
        if (opponent != null) {
            opponent.send(new GamePacket(PacketType.OFFER_DRAW, sender.getUsername()));
        }
    }

    public synchronized void handleDrawResponse(ClientHandler sender, boolean accepted) {
        if (status != Status.PLAYING || pendingDrawOfferFrom == null) return;
        PieceColor c = colorOf(sender);
        if (c == null || c == pendingDrawOfferFrom) return;
        pendingDrawOfferFrom = null;
        if (accepted) {
            engine.setResult(GameResult.DRAW_AGREED);
            finishGame(GameResult.DRAW_AGREED);
        } else {
            ClientHandler opponent = opponentOf(sender);
            if (opponent != null) {
                opponent.send(new GamePacket(PacketType.DRAW_RESPONSE, Boolean.FALSE));
            }
        }
    }

    public synchronized void handleResign(ClientHandler sender) {
        if (status != Status.PLAYING) return;
        PieceColor c = colorOf(sender);
        if (c == null) return;
        GameResult res = (c == PieceColor.WHITE) ? GameResult.BLACK_WIN_RESIGN : GameResult.WHITE_WIN_RESIGN;
        engine.setResult(res);
        finishGame(res);
    }

    public synchronized void handleLeaveOrDisconnect(ClientHandler leaver, boolean disconnected) {
        if (status == Status.WAITING) {
            if (leaver == whitePlayer) {
                leaver.setCurrentRoom(null);
                status = Status.FINISHED;
                roomManager.removeRoom(roomId);
            }
            return;
        }
        if (status == Status.PLAYING) {
            PieceColor c = colorOf(leaver);
            if (c != null) {
                GameResult res;
                if (disconnected) {
                    res = (c == PieceColor.WHITE) ? GameResult.BLACK_WIN_DISCONNECT : GameResult.WHITE_WIN_DISCONNECT;
                } else {
                    res = (c == PieceColor.WHITE) ? GameResult.BLACK_WIN_RESIGN : GameResult.WHITE_WIN_RESIGN;
                }
                engine.setResult(res);
                finishGame(res);
            }
        }
        leaver.setCurrentRoom(null);
    }

    private void finishGame(GameResult finalResult) {
        if (status == Status.FINISHED) return;
        status = Status.FINISHED;
        if (clockThread != null) {
            clockThread.stopClock();
            clockThread = null;
        }
        GameStateSnapshot finalSnap = snapshot();
        if (!matchRecorded && whitePlayer != null && blackPlayer != null) {
            matchRecorded = true;
            String pgn = engine.toPgn(whitePlayer.getUsername(), blackPlayer.getUsername());
            storage.recordMatch(
                    whitePlayer.getUsername(),
                    blackPlayer.getUsername(),
                    finalResult,
                    engine.getMoveNotations().size(),
                    pgn
            );
        }
        broadcast(new GamePacket(PacketType.GAME_OVER, finalSnap));
        if (whitePlayer != null) whitePlayer.setCurrentRoom(null);
        if (blackPlayer != null) blackPlayer.setCurrentRoom(null);
        roomManager.removeRoom(roomId);
    }

    private GameStateSnapshot snapshot() {
        String wName = whitePlayer != null ? whitePlayer.getUsername() : "Trắng";
        String bName = blackPlayer != null ? blackPlayer.getUsername() : "Đang chờ...";
        return engine.createSnapshot(roomId, wName, bName, whiteTimeMs, blackTimeMs);
    }

    private PieceColor colorOf(ClientHandler ch) {
        if (ch == whitePlayer) return PieceColor.WHITE;
        if (ch == blackPlayer) return PieceColor.BLACK;
        return null;
    }

    private ClientHandler opponentOf(ClientHandler ch) {
        if (ch == whitePlayer) return blackPlayer;
        if (ch == blackPlayer) return whitePlayer;
        return null;
    }

    private void broadcast(GamePacket packet) {
        if (whitePlayer != null) whitePlayer.send(packet);
        if (blackPlayer != null) blackPlayer.send(packet);
    }
}
