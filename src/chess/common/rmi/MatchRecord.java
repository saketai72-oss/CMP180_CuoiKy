package chess.common.rmi;

import chess.common.chess.GameResult;

import java.io.Serializable;

public final class MatchRecord implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String matchId;
    private final String whitePlayer;
    private final String blackPlayer;
    private final GameResult result;
    private final int moveCount;
    private final String playedAt;
    private final String pgn;

    public MatchRecord(String matchId, String whitePlayer, String blackPlayer,
                       GameResult result, int moveCount, String playedAt, String pgn) {
        this.matchId = matchId;
        this.whitePlayer = whitePlayer;
        this.blackPlayer = blackPlayer;
        this.result = result;
        this.moveCount = moveCount;
        this.playedAt = playedAt;
        this.pgn = pgn;
    }

    public String getMatchId() { return matchId; }
    public String getWhitePlayer() { return whitePlayer; }
    public String getBlackPlayer() { return blackPlayer; }
    public GameResult getResult() { return result; }
    public int getMoveCount() { return moveCount; }
    public String getPlayedAt() { return playedAt; }
    public String getPgn() { return pgn; }
}
