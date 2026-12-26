package chess.common.chess;

import java.io.Serializable;
import java.util.Objects;

public final class Move implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int fromRow;
    private final int fromCol;
    private final int toRow;
    private final int toCol;
    private final PieceType promotionType;
    private final String notation;
    private final boolean capture;
    private final boolean castle;
    private final boolean enPassant;

    public Move(int fromRow, int fromCol, int toRow, int toCol) {
        this(fromRow, fromCol, toRow, toCol, null, null, false, false, false);
    }

    public Move(int fromRow, int fromCol, int toRow, int toCol, PieceType promotionType) {
        this(fromRow, fromCol, toRow, toCol, promotionType, null, false, false, false);
    }

    public Move(int fromRow, int fromCol, int toRow, int toCol, PieceType promotionType,
                String notation, boolean capture, boolean castle, boolean enPassant) {
        this.fromRow = fromRow;
        this.fromCol = fromCol;
        this.toRow = toRow;
        this.toCol = toCol;
        this.promotionType = promotionType;
        this.notation = notation;
        this.capture = capture;
        this.castle = castle;
        this.enPassant = enPassant;
    }

    public int getFromRow() { return fromRow; }
    public int getFromCol() { return fromCol; }
    public int getToRow() { return toRow; }
    public int getToCol() { return toCol; }
    public PieceType getPromotionType() { return promotionType; }
    public String getNotation() { return notation; }
    public boolean isCapture() { return capture; }
    public boolean isCastle() { return castle; }
    public boolean isEnPassant() { return enPassant; }

    public static String squareName(int row, int col) {
        return "" + (char) ('a' + col) + (8 - row);
    }

    public String toCoordinateString() {
        String base = squareName(fromRow, fromCol) + squareName(toRow, toCol);
        return promotionType != null ? base + promotionType.getSanLetter().toLowerCase() : base;
    }

    public boolean sameCoordinates(Move other) {
        if (other == null) return false;
        return fromRow == other.fromRow && fromCol == other.fromCol
                && toRow == other.toRow && toCol == other.toCol
                && promotionType == other.promotionType;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Move other)) return false;
        return sameCoordinates(other);
    }

    @Override
    public int hashCode() {
        return Objects.hash(fromRow, fromCol, toRow, toCol, promotionType);
    }

    @Override
    public String toString() {
        return notation != null ? notation : toCoordinateString();
    }
}
