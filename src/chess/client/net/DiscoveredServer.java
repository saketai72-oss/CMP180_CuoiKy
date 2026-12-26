package chess.client.net;

public final class DiscoveredServer {
    private final String serverName;
    private final String ipAddress;
    private final int tcpPort;
    private final int rmiPort;
    private final int waitingRooms;
    private final int onlinePlayers;
    private final long lastSeenMs;

    public DiscoveredServer(String serverName, String ipAddress, int tcpPort, int rmiPort,
                            int waitingRooms, int onlinePlayers, long lastSeenMs) {
        this.serverName = serverName;
        this.ipAddress = ipAddress;
        this.tcpPort = tcpPort;
        this.rmiPort = rmiPort;
        this.waitingRooms = waitingRooms;
        this.onlinePlayers = onlinePlayers;
        this.lastSeenMs = lastSeenMs;
    }

    public String getKey() { return ipAddress + ":" + tcpPort; }
    public String getServerName() { return serverName; }
    public String getIpAddress() { return ipAddress; }
    public int getTcpPort() { return tcpPort; }
    public int getRmiPort() { return rmiPort; }
    public int getWaitingRooms() { return waitingRooms; }
    public int getOnlinePlayers() { return onlinePlayers; }
    public long getLastSeenMs() { return lastSeenMs; }
}
