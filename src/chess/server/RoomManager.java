package chess.server;

import chess.common.protocol.GamePacket;
import chess.common.protocol.PacketType;
import chess.common.protocol.RoomInfo;
import chess.server.storage.MatchStorage;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread-safe manager for connected clients, game rooms, and quick-match pairing (CMP180 Ch. 3 & 6).
 */
public class RoomManager {
    private final MatchStorage storage;
    private final Map<String, GameRoom> rooms = new LinkedHashMap<>();
    private final Set<ClientHandler> onlineClients = new LinkedHashSet<>();
    private final AtomicInteger roomCounter = new AtomicInteger(100);

    public RoomManager(MatchStorage storage) {
        this.storage = storage;
    }

    public synchronized boolean registerClient(ClientHandler client, String username) {
        String clean = username == null ? "" : username.trim();
        if (clean.isEmpty() || clean.length() > 24) {
            return false;
        }
        for (ClientHandler existing : onlineClients) {
            if (existing != client && clean.equalsIgnoreCase(existing.getUsername())) {
                return false;
            }
        }
        client.setUsername(clean);
        onlineClients.add(client);
        storage.ensurePlayer(clean);
        return true;
    }

    public synchronized void unregisterClient(ClientHandler client) {
        onlineClients.remove(client);
        GameRoom room = client.getCurrentRoom();
        if (room != null) {
            room.handleLeaveOrDisconnect(client, true);
        }
        broadcastRoomList();
    }

    public synchronized GameRoom createRoom(ClientHandler host, int minutesPerSide) {
        leaveCurrentRoomIfAny(host);
        String roomId = "P-" + roomCounter.incrementAndGet();
        GameRoom room = new GameRoom(roomId, host, minutesPerSide, storage, this);
        rooms.put(roomId, room);
        host.setCurrentRoom(room);
        host.send(new GamePacket(PacketType.ROOM_CREATED, room.toRoomInfo()));
        broadcastRoomList();
        return room;
    }

    public synchronized boolean joinRoom(ClientHandler guest, String roomId) {
        GameRoom room = rooms.get(roomId);
        if (room == null || room.getStatus() != GameRoom.Status.WAITING) {
            return false;
        }
        leaveCurrentRoomIfAny(guest);
        boolean joined = room.join(guest);
        if (joined) {
            broadcastRoomList();
        }
        return joined;
    }

    public synchronized void quickMatch(ClientHandler player, int defaultMinutes) {
        leaveCurrentRoomIfAny(player);
        for (GameRoom room : rooms.values()) {
            if (room.getStatus() == GameRoom.Status.WAITING) {
                if (room.join(player)) {
                    broadcastRoomList();
                    return;
                }
            }
        }
        createRoom(player, defaultMinutes);
    }

    public synchronized void leaveCurrentRoomIfAny(ClientHandler player) {
        GameRoom current = player.getCurrentRoom();
        if (current != null) {
            current.handleLeaveOrDisconnect(player, false);
            broadcastRoomList();
        }
    }

    public synchronized void removeRoom(String roomId) {
        if (rooms.remove(roomId) != null) {
            broadcastRoomList();
        }
    }

    public synchronized List<RoomInfo> getRoomListSnapshot() {
        List<RoomInfo> list = new ArrayList<>();
        for (GameRoom room : rooms.values()) {
            if (room.getStatus() != GameRoom.Status.FINISHED) {
                list.add(room.toRoomInfo());
            }
        }
        return list;
    }

    public synchronized int getWaitingRoomCount() {
        int count = 0;
        for (GameRoom room : rooms.values()) {
            if (room.getStatus() == GameRoom.Status.WAITING) count++;
        }
        return count;
    }

    public synchronized int getOnlinePlayerCount() {
        return onlineClients.size();
    }

    public synchronized void broadcastRoomList() {
        List<RoomInfo> snapshot = getRoomListSnapshot();
        GamePacket packet = new GamePacket(PacketType.ROOM_LIST, snapshot);
        for (ClientHandler ch : onlineClients) {
            if (ch.getCurrentRoom() == null || ch.getCurrentRoom().getStatus() == GameRoom.Status.WAITING) {
                ch.send(packet);
            }
        }
    }
}
