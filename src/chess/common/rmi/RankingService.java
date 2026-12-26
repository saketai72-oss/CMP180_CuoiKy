package chess.common.rmi;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

/**
 * Remote RMI service interface for leaderboard and match history queries (CMP180 Ch. 9).
 */
public interface RankingService extends Remote {
    String SERVICE_NAME = "RankingService";

    List<PlayerStats> getLeaderboard() throws RemoteException;

    List<MatchRecord> getRecentMatches(String usernameFilter) throws RemoteException;

    PlayerStats getPlayerStats(String username) throws RemoteException;
}
