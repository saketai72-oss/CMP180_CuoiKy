package chess.common.chess;

public enum PieceColor {
    WHITE,
    BLACK;

    public PieceColor opposite() {
        return this == WHITE ? BLACK : WHITE;
    }

    public String vietnameseName() {
        return this == WHITE ? "Trắng" : "Đen";
    }
}
