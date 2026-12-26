package chess.common.chess;

public enum GameResult {
    ONGOING(false, false, null, "Đang diễn ra", "*"),
    WHITE_WIN_CHECKMATE(true, false, PieceColor.WHITE, "Trắng thắng — Chiếu bí", "1-0"),
    BLACK_WIN_CHECKMATE(true, false, PieceColor.BLACK, "Đen thắng — Chiếu bí", "0-1"),
    WHITE_WIN_TIMEOUT(true, false, PieceColor.WHITE, "Trắng thắng — Đen hết giờ", "1-0"),
    BLACK_WIN_TIMEOUT(true, false, PieceColor.BLACK, "Đen thắng — Trắng hết giờ", "0-1"),
    WHITE_WIN_RESIGN(true, false, PieceColor.WHITE, "Trắng thắng — Đen đầu hàng", "1-0"),
    BLACK_WIN_RESIGN(true, false, PieceColor.BLACK, "Đen thắng — Trắng đầu hàng", "0-1"),
    WHITE_WIN_DISCONNECT(true, false, PieceColor.WHITE, "Trắng thắng — Đen ngắt kết nối", "1-0"),
    BLACK_WIN_DISCONNECT(true, false, PieceColor.BLACK, "Đen thắng — Trắng ngắt kết nối", "0-1"),
    DRAW_STALEMATE(true, true, null, "Hòa — Hết nước đi (Pat)", "1/2-1/2"),
    DRAW_AGREED(true, true, null, "Hòa — Hai bên thỏa thuận", "1/2-1/2"),
    DRAW_FIFTY_MOVE(true, true, null, "Hòa — Luật 50 nước", "1/2-1/2"),
    DRAW_REPETITION(true, true, null, "Hòa — Lặp thế cờ 3 lần", "1/2-1/2"),
    DRAW_INSUFFICIENT_MATERIAL(true, true, null, "Hòa — Không đủ quân chiếu bí", "1/2-1/2");

    private final boolean gameOver;
    private final boolean draw;
    private final PieceColor winner;
    private final String description;
    private final String pgnResult;

    GameResult(boolean gameOver, boolean draw, PieceColor winner, String description, String pgnResult) {
        this.gameOver = gameOver;
        this.draw = draw;
        this.winner = winner;
        this.description = description;
        this.pgnResult = pgnResult;
    }

    public boolean isGameOver() { return gameOver; }
    public boolean isDraw() { return draw; }
    public PieceColor getWinner() { return winner; }
    public String getDescription() { return description; }
    public String getPgnResult() { return pgnResult; }
}
