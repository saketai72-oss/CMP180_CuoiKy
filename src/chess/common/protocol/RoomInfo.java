package chess.common.protocol;

import java.io.Serializable;

public final class RoomInfo implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String roomId;
    private final String hostName;
    private final String guestName;
    private final int minutesPerSide;
    private final String status; // WAITING, PLAYING

    public RoomInfo(String roomId, String hostName, String guestName, int minutesPerSide, String status) {
        this.roomId = roomId;
        this.hostName = hostName;
        this.guestName = guestName;
        this.minutesPerSide = minutesPerSide;
        this.status = status;
    }

    public String getRoomId() { return roomId; }
    public String getHostName() { return hostName; }
    public String getGuestName() { return guestName; }
    public int getMinutesPerSide() { return minutesPerSide; }
    public String getStatus() { return status; }
    public boolean isWaiting() { return "WAITING".equals(status); }
}
