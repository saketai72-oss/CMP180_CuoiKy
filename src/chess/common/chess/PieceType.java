package chess.common.chess;

public enum PieceType {
    KING(0, "K", "\u2654", "\u265A", "Vua"),
    QUEEN(9, "Q", "\u2655", "\u265B", "Hậu"),
    ROOK(5, "R", "\u2656", "\u265C", "Xe"),
    BISHOP(3, "B", "\u2657", "\u265D", "Tượng"),
    KNIGHT(3, "N", "\u2658", "\u265E", "Mã"),
    PAWN(1, "", "\u2659", "\u265F", "Tốt");

    private final int materialValue;
    private final String sanLetter;
    private final String whiteSymbol;
    private final String blackSymbol;
    private final String vietnameseName;

    PieceType(int materialValue, String sanLetter, String whiteSymbol, String blackSymbol, String vietnameseName) {
        this.materialValue = materialValue;
        this.sanLetter = sanLetter;
        this.whiteSymbol = whiteSymbol;
        this.blackSymbol = blackSymbol;
        this.vietnameseName = vietnameseName;
    }

    public int getMaterialValue() {
        return materialValue;
    }

    public String getSanLetter() {
        return sanLetter;
    }

    public String getSymbol(PieceColor color) {
        return color == PieceColor.WHITE ? whiteSymbol : blackSymbol;
    }

    public String getVietnameseName() {
        return vietnameseName;
    }
}
