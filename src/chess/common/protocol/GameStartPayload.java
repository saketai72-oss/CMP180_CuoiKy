package chess.common.protocol;

import chess.common.chess.GameStateSnapshot;
import chess.common.chess.PieceColor;

import java.io.Serializable;

public final class GameStartPayload implements Serializable {
    private static final long serialVersionUID = 1L;

    private final PieceColor assignedColor;
    private final GameStateSnapshot initialState;

    public GameStartPayload(PieceColor assignedColor, GameStateSnapshot initialState) {
        this.assignedColor = assignedColor;
        this.initialState = initialState;
    }

    public PieceColor getAssignedColor() { return assignedColor; }
    public GameStateSnapshot getInitialState() { return initialState; }
}
