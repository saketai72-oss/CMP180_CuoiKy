package chess.common.chess;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class GameStateSnapshot implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String roomId;
    private final String whitePlayer;
    private final String blackPlayer;
    private final Piece[][] board;
    private final PieceColor currentTurn;
    private final boolean inCheck;
    private final int checkedKingRow;
    private final int checkedKingCol;
    private final Move lastMove;
    private final List<String> moveNotations;
    private final List<Piece> capturedByWhite;
    private final List<Piece> capturedByBlack;
    private final long whiteTimeMs;
    private final long blackTimeMs;
    private final GameResult result;
    private final boolean whiteKingSideCastle;
    private final boolean whiteQueenSideCastle;
    private final boolean blackKingSideCastle;
    private final boolean blackQueenSideCastle;
    private final int enPassantRow;
    private final int enPassantCol;
    private final int halfMoveClock;
    private final int fullMoveNumber;

    public GameStateSnapshot(
            String roomId, String whitePlayer, String blackPlayer,
            Piece[][] board, PieceColor currentTurn,
            boolean inCheck, int checkedKingRow, int checkedKingCol,
            Move lastMove, List<String> moveNotations,
            List<Piece> capturedByWhite, List<Piece> capturedByBlack,
            long whiteTimeMs, long blackTimeMs, GameResult result,
            boolean whiteKingSideCastle, boolean whiteQueenSideCastle,
            boolean blackKingSideCastle, boolean blackQueenSideCastle,
            int enPassantRow, int enPassantCol,
            int halfMoveClock, int fullMoveNumber) {
        this.roomId = roomId;
        this.whitePlayer = whitePlayer;
        this.blackPlayer = blackPlayer;
        this.board = copyBoard(board);
        this.currentTurn = currentTurn;
        this.inCheck = inCheck;
        this.checkedKingRow = checkedKingRow;
        this.checkedKingCol = checkedKingCol;
        this.lastMove = lastMove;
        this.moveNotations = Collections.unmodifiableList(new ArrayList<>(moveNotations));
        this.capturedByWhite = Collections.unmodifiableList(new ArrayList<>(capturedByWhite));
        this.capturedByBlack = Collections.unmodifiableList(new ArrayList<>(capturedByBlack));
        this.whiteTimeMs = whiteTimeMs;
        this.blackTimeMs = blackTimeMs;
        this.result = result;
        this.whiteKingSideCastle = whiteKingSideCastle;
        this.whiteQueenSideCastle = whiteQueenSideCastle;
        this.blackKingSideCastle = blackKingSideCastle;
        this.blackQueenSideCastle = blackQueenSideCastle;
        this.enPassantRow = enPassantRow;
        this.enPassantCol = enPassantCol;
        this.halfMoveClock = halfMoveClock;
        this.fullMoveNumber = fullMoveNumber;
    }

    private static Piece[][] copyBoard(Piece[][] src) {
        Piece[][] copy = new Piece[8][8];
        for (int r = 0; r < 8; r++) {
            System.arraycopy(src[r], 0, copy[r], 0, 8);
        }
        return copy;
    }

    public String getRoomId() { return roomId; }
    public String getWhitePlayer() { return whitePlayer; }
    public String getBlackPlayer() { return blackPlayer; }
    public Piece[][] getBoardCopy() { return copyBoard(board); }
    public Piece getPiece(int row, int col) { return board[row][col]; }
    public PieceColor getCurrentTurn() { return currentTurn; }
    public boolean isInCheck() { return inCheck; }
    public int getCheckedKingRow() { return checkedKingRow; }
    public int getCheckedKingCol() { return checkedKingCol; }
    public Move getLastMove() { return lastMove; }
    public List<String> getMoveNotations() { return moveNotations; }
    public List<Piece> getCapturedByWhite() { return capturedByWhite; }
    public List<Piece> getCapturedByBlack() { return capturedByBlack; }
    public long getWhiteTimeMs() { return whiteTimeMs; }
    public long getBlackTimeMs() { return blackTimeMs; }
    public GameResult getResult() { return result; }
    public boolean isWhiteKingSideCastle() { return whiteKingSideCastle; }
    public boolean isWhiteQueenSideCastle() { return whiteQueenSideCastle; }
    public boolean isBlackKingSideCastle() { return blackKingSideCastle; }
    public boolean isBlackQueenSideCastle() { return blackQueenSideCastle; }
    public int getEnPassantRow() { return enPassantRow; }
    public int getEnPassantCol() { return enPassantCol; }
    public int getHalfMoveClock() { return halfMoveClock; }
    public int getFullMoveNumber() { return fullMoveNumber; }
}
