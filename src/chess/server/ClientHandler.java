package chess.server;

import chess.common.chess.Move;
import chess.common.protocol.GamePacket;
import chess.common.protocol.PacketType;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.SocketTimeoutException;

/**
 * Per-client worker thread handling TCP ObjectInputStream/ObjectOutputStream I/O (CMP180 Ch. 5 & 6).
 */
public class ClientHandler extends Thread {
    private final Socket socket;
    private final RoomManager roomManager;
    private final Object sendLock = new Object();

    private ObjectOutputStream oos;
    private ObjectInputStream ois;

    private volatile String username;
    private volatile GameRoom currentRoom;
    private volatile boolean active = true;

    public ClientHandler(Socket socket, RoomManager roomManager) {
        super("ClientHandler-" + socket.getRemoteSocketAddress());
        this.socket = socket;
        this.roomManager = roomManager;
    }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public GameRoom getCurrentRoom() { return currentRoom; }
    public void setCurrentRoom(GameRoom room) { this.currentRoom = room; }

    public void send(GamePacket packet) {
        synchronized (sendLock) {
            if (!active || oos == null) return;
            try {
                // Reset object reference cache so mutated snapshots always serialize fresh (CMP180 Table 6.1)
                oos.reset();
                oos.writeObject(packet);
                oos.flush();
            } catch (IOException e) {
                active = false;
                closeQuietly();
            }
        }
    }

    public void disconnect() {
        active = false;
        closeQuietly();
    }

    @Override
    public void run() {
        try {
            // CMP180 Ch. 5.3.4: disable Nagle algorithm for immediate small move packets
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(90_000);

            // Always create and flush ObjectOutputStream BEFORE ObjectInputStream to prevent header deadlock
            oos = new ObjectOutputStream(new BufferedOutputStream(socket.getOutputStream()));
            oos.flush();
            ois = new ObjectInputStream(new BufferedInputStream(socket.getInputStream()));

            while (active && !socket.isClosed()) {
                try {
                    Object obj = ois.readObject();
                    if (obj instanceof GamePacket packet) {
                        dispatch(packet);
                    }
                } catch (SocketTimeoutException timeout) {
                    // Send keepalive ping; if broken, send() closes socket
                    send(new GamePacket(PacketType.PING));
                }
            }
        } catch (EOFException ignored) {
            // Normal client disconnect
        } catch (Exception e) {
            if (active) {
                System.out.println("[Server] Client disconnected (" + username + "): " + e.getMessage());
            }
        } finally {
            active = false;
            roomManager.unregisterClient(this);
            closeQuietly();
        }
    }

    private void dispatch(GamePacket packet) {
        PacketType type = packet.getType();
        if (type == PacketType.PING) {
            send(new GamePacket(PacketType.PONG));
            return;
        }
        if (type == PacketType.PONG) {
            return;
        }
        if (type == PacketType.LOGIN) {
            String requestedName = packet.payloadAs(String.class);
            if (roomManager.registerClient(this, requestedName)) {
                send(new GamePacket(PacketType.LOGIN_OK, username));
                send(new GamePacket(PacketType.ROOM_LIST, roomManager.getRoomListSnapshot()));
            } else {
                send(new GamePacket(PacketType.ERROR, "Tên người chơi không hợp lệ hoặc đang được sử dụng."));
            }
            return;
        }
        if (username == null) {
            send(new GamePacket(PacketType.ERROR, "Vui lòng đăng nhập trước."));
            return;
        }

        switch (type) {
            case LIST_ROOMS -> send(new GamePacket(PacketType.ROOM_LIST, roomManager.getRoomListSnapshot()));
            case CREATE_ROOM -> {
                Integer mins = packet.payloadAs(Integer.class);
                roomManager.createRoom(this, mins != null ? mins : 10);
            }
            case JOIN_ROOM -> {
                String roomId = packet.payloadAs(String.class);
                if (!roomManager.joinRoom(this, roomId)) {
                    send(new GamePacket(PacketType.ERROR, "Không thể vào phòng " + roomId + " (phòng đã đầy hoặc không tồn tại)."));
                }
            }
            case QUICK_MATCH -> {
                Integer mins = packet.payloadAs(Integer.class);
                roomManager.quickMatch(this, mins != null ? mins : 10);
            }
            case LEAVE_ROOM -> roomManager.leaveCurrentRoomIfAny(this);
            case MOVE_REQUEST -> {
                GameRoom room = currentRoom;
                Move move = packet.payloadAs(Move.class);
                if (room != null && move != null) {
                    room.handleMove(this, move);
                }
            }
            case CHAT -> {
                GameRoom room = currentRoom;
                String msg = packet.payloadAs(String.class);
                if (room != null && msg != null) {
                    room.handleChat(this, msg);
                }
            }
            case OFFER_DRAW -> {
                GameRoom room = currentRoom;
                if (room != null) room.handleOfferDraw(this);
            }
            case DRAW_RESPONSE -> {
                GameRoom room = currentRoom;
                Boolean accepted = packet.payloadAs(Boolean.class);
                if (room != null && accepted != null) {
                    room.handleDrawResponse(this, accepted);
                }
            }
            case RESIGN -> {
                GameRoom room = currentRoom;
                if (room != null) room.handleResign(this);
            }
            default -> send(new GamePacket(PacketType.ERROR, "Lệnh không được hỗ trợ: " + type));
        }
    }

    private void closeQuietly() {
        try { if (ois != null) ois.close(); } catch (IOException ignored) {}
        try { if (oos != null) oos.close(); } catch (IOException ignored) {}
        try { if (socket != null && !socket.isClosed()) socket.close(); } catch (IOException ignored) {}
    }
}
