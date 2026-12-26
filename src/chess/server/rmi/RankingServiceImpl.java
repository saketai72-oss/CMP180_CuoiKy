package chess.server.rmi;

import chess.common.rmi.MatchRecord;
import chess.common.rmi.PlayerStats;
import chess.common.rmi.RankingService;
import chess.server.storage.MatchStorage;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.List;

/**
 * Java RMI remote object implementation serving leaderboard & match history (CMP180 Ch. 9).
 */
public class RankingServiceImpl extends UnicastRemoteObject implements RankingService {
    private static final long serialVersionUID = 1L;

    private final transient MatchStorage storage;

    public RankingServiceImpl(MatchStorage storage) throws RemoteException {
        super();
        this.storage = storage;
    }

    @Override
    public List<PlayerStats> getLeaderboard() throws RemoteException {
        return storage.getLeaderboard();
    }

    @Override
    public List<MatchRecord> getRecentMatches(String usernameFilter) throws RemoteException {
        return storage.getRecentMatches(usernameFilter);
    }

    @Override
    public PlayerStats getPlayerStats(String username) throws RemoteException {
        return storage.getPlayerStats(username);
    }
}
