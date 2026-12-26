package chess.common.rmi;

import java.io.Serializable;

public final class PlayerStats implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String username;
    private final int elo;
    private final int wins;
    private final int draws;
    private final int losses;

    public PlayerStats(String username, int elo, int wins, int draws, int losses) {
        this.username = username;
        this.elo = elo;
        this.wins = wins;
        this.draws = draws;
        this.losses = losses;
    }

    public String getUsername() { return username; }
    public int getElo() { return elo; }
    public int getWins() { return wins; }
    public int getDraws() { return draws; }
    public int getLosses() { return losses; }
    public int getTotalGames() { return wins + draws + losses; }

    public double getWinRatePercent() {
        int total = getTotalGames();
        return total == 0 ? 0.0 : (wins * 100.0) / total;
    }
}
