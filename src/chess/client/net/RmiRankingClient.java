package chess.client.net;

import chess.common.rmi.MatchRecord;
import chess.common.rmi.PlayerStats;
import chess.common.rmi.RankingService;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.List;

/**
 * Client-side Java RMI proxy caller for leaderboard & match history (CMP180 Ch. 9).
 */
public class RmiRankingClient {
    private final String host;
    private final int rmiPort;

    public RmiRankingClient(String host, int rmiPort) {
        this.host = host;
        this.rmiPort = rmiPort;
    }

    private RankingService lookup() throws Exception {
        Registry registry = LocateRegistry.getRegistry(host, rmiPort);
        return (RankingService) registry.lookup(RankingService.SERVICE_NAME);
    }

    public List<PlayerStats> fetchLeaderboard() throws Exception {
        return lookup().getLeaderboard();
    }

    public List<MatchRecord> fetchRecentMatches(String usernameFilter) throws Exception {
        return lookup().getRecentMatches(usernameFilter);
    }

    public PlayerStats fetchPlayerStats(String username) throws Exception {
        return lookup().getPlayerStats(username);
    }
}
