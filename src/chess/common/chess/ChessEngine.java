package chess.common.chess;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Full FIDE chess rules engine shared by Server (authoritative) and Client (UI legal move hints).
 * Coordinates: row 0 = rank 8 (Black back rank), row 7 = rank 1 (White back rank), col 0 = 'a'..col 7 = 'h'.
 */
public class ChessEngine {
    private final Piece[][] board = new Piece[8][8];
    private PieceColor currentTurn = PieceColor.WHITE;
    private boolean whiteKingSideCastle = true;
    private boolean whiteQueenSideCastle = true;
    private boolean blackKingSideCastle = true;
    private boolean blackQueenSideCastle = true;
    private int enPassantRow = -1;
    private int enPassantCol = -1;
    private int halfMoveClock = 0;
    private int fullMoveNumber = 1;
    private Move lastMove = null;
    private GameResult result = GameResult.ONGOING;

    private final List<String> moveNotations = new ArrayList<>();
    private final List<Piece> capturedByWhite = new ArrayList<>();
    private final List<Piece> capturedByBlack = new ArrayList<>();
    private final Map<String, Integer> positionCounts = new HashMap<>();

    public ChessEngine() {
        reset();
    }

    public final void reset() {
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                board[r][c] = null;
            }
        }
        setupBackRank(0, PieceColor.BLACK);
        for (int c = 0; c < 8; c++) {
            board[1][c] = new Piece(PieceColor.BLACK, PieceType.PAWN);
            board[6][c] = new Piece(PieceColor.WHITE, PieceType.PAWN);
        }
        setupBackRank(7, PieceColor.WHITE);

        currentTurn = PieceColor.WHITE;
        whiteKingSideCastle = true;
        whiteQueenSideCastle = true;
        blackKingSideCastle = true;
        blackQueenSideCastle = true;
        enPassantRow = -1;
        enPassantCol = -1;
        halfMoveClock = 0;
        fullMoveNumber = 1;
        lastMove = null;
        result = GameResult.ONGOING;
        moveNotations.clear();
        capturedByWhite.clear();
        capturedByBlack.clear();
        positionCounts.clear();
        recordCurrentPosition();
    }

    private void setupBackRank(int row, PieceColor color) {
        PieceType[] order = {
                PieceType.ROOK, PieceType.KNIGHT, PieceType.BISHOP, PieceType.QUEEN,
                PieceType.KING, PieceType.BISHOP, PieceType.KNIGHT, PieceType.ROOK
        };
        for (int c = 0; c < 8; c++) {
            board[row][c] = new Piece(color, order[c]);
        }
    }

    public static ChessEngine fromSnapshot(GameStateSnapshot snap) {
        ChessEngine engine = new ChessEngine();
        Piece[][] copy = snap.getBoardCopy();
        for (int r = 0; r < 8; r++) {
            System.arraycopy(copy[r], 0, engine.board[r], 0, 8);
        }
        engine.currentTurn = snap.getCurrentTurn();
        engine.whiteKingSideCastle = snap.isWhiteKingSideCastle();
        engine.whiteQueenSideCastle = snap.isWhiteQueenSideCastle();
        engine.blackKingSideCastle = snap.isBlackKingSideCastle();
        engine.blackQueenSideCastle = snap.isBlackQueenSideCastle();
        engine.enPassantRow = snap.getEnPassantRow();
        engine.enPassantCol = snap.getEnPassantCol();
        engine.halfMoveClock = snap.getHalfMoveClock();
        engine.fullMoveNumber = snap.getFullMoveNumber();
        engine.lastMove = snap.getLastMove();
        engine.result = snap.getResult();
        engine.moveNotations.clear();
        engine.moveNotations.addAll(snap.getMoveNotations());
        engine.capturedByWhite.clear();
        engine.capturedByWhite.addAll(snap.getCapturedByWhite());
        engine.capturedByBlack.clear();
        engine.capturedByBlack.addAll(snap.getCapturedByBlack());
        return engine;
    }

    public Piece getPiece(int row, int col) {
        if (!inBounds(row, col)) return null;
        return board[row][col];
    }

    public PieceColor getCurrentTurn() { return currentTurn; }
    public GameResult getResult() { return result; }
    public Move getLastMove() { return lastMove; }
    public List<String> getMoveNotations() { return List.copyOf(moveNotations); }

    public void setResult(GameResult forcedResult) {
        if (this.result == GameResult.ONGOING && forcedResult != null) {
            this.result = forcedResult;
        }
    }

    public boolean isInCheck(PieceColor color) {
        int[] kingPos = findKing(board, color);
        return kingPos != null && isSquareAttacked(board, kingPos[0], kingPos[1], color.opposite());
    }

    public List<Move> getLegalMovesFrom(int row, int col) {
        if (result.isGameOver() || !inBounds(row, col)) return List.of();
        Piece piece = board[row][col];
        if (piece == null || piece.getColor() != currentTurn) return List.of();

        List<Move> pseudo = generatePseudoLegalMoves(row, col, piece);
        List<Move> legal = new ArrayList<>();
        for (Move candidate : pseudo) {
            if (!leavesKingInCheck(candidate, currentTurn)) {
                legal.add(candidate);
            }
        }
        return legal;
    }

    public List<Move> getAllLegalMoves(PieceColor color) {
        List<Move> all = new ArrayList<>();
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                Piece p = board[r][c];
                if (p != null && p.getColor() == color) {
                    for (Move m : generatePseudoLegalMoves(r, c, p)) {
                        if (!leavesKingInCheck(m, color)) {
                            all.add(m);
                        }
                    }
                }
            }
        }
        return all;
    }

    /**
     * Validates and applies a requested move. Returns the executed Move (with SAN notation) or null if illegal.
     */
    public Move tryMove(Move requested) {
        if (requested == null || result.isGameOver()) return null;
        if (!inBounds(requested.getFromRow(), requested.getFromCol())
                || !inBounds(requested.getToRow(), requested.getToCol())) {
            return null;
        }
        Piece moving = board[requested.getFromRow()][requested.getFromCol()];
        if (moving == null || moving.getColor() != currentTurn) return null;

        List<Move> legalMoves = getLegalMovesFrom(requested.getFromRow(), requested.getFromCol());
        PieceType wantedPromo = requested.getPromotionType();
        if (wantedPromo == PieceType.KING || wantedPromo == PieceType.PAWN) {
            wantedPromo = PieceType.QUEEN;
        }

        Move matched = null;
        for (Move lm : legalMoves) {
            if (lm.getToRow() == requested.getToRow() && lm.getToCol() == requested.getToCol()) {
                if (lm.getPromotionType() == null) {
                    matched = lm;
                    break;
                }
                PieceType targetPromo = wantedPromo != null ? wantedPromo : PieceType.QUEEN;
                if (lm.getPromotionType() == targetPromo) {
                    matched = lm;
                    break;
                }
            }
        }
        if (matched == null) return null;

        // Compute SAN prefix before mutating board
        String sanBase = buildSanPrefix(moving, matched);

        // Execute move on board
        int fr = matched.getFromRow(), fc = matched.getFromCol();
        int tr = matched.getToRow(), tc = matched.getToCol();
        Piece captured = board[tr][tc];
        if (matched.isEnPassant()) {
            captured = board[fr][tc];
            board[fr][tc] = null;
        }

        board[fr][fc] = null;
        Piece placed = matched.getPromotionType() != null
                ? new Piece(currentTurn, matched.getPromotionType())
                : moving;
        board[tr][tc] = placed;

        if (matched.isCastle()) {
            if (tc == 6) { // King-side
                board[tr][5] = board[tr][7];
                board[tr][7] = null;
            } else if (tc == 2) { // Queen-side
                board[tr][3] = board[tr][0];
                board[tr][0] = null;
            }
        }

        if (captured != null) {
            if (currentTurn == PieceColor.WHITE) capturedByWhite.add(captured);
            else capturedByBlack.add(captured);
        }

        updateCastlingRights(moving, fr, fc, tr, tc);

        // Update en passant square
        if (moving.getType() == PieceType.PAWN && Math.abs(tr - fr) == 2) {
            enPassantRow = (fr + tr) / 2;
            enPassantCol = fc;
        } else {
            enPassantRow = -1;
            enPassantCol = -1;
        }

        if (moving.getType() == PieceType.PAWN || captured != null) {
            halfMoveClock = 0;
        } else {
            halfMoveClock++;
        }

        if (currentTurn == PieceColor.BLACK) {
            fullMoveNumber++;
        }

        PieceColor moverColor = currentTurn;
        currentTurn = currentTurn.opposite();
        recordCurrentPosition();

        // Evaluate game end & check suffix
        boolean opponentInCheck = isInCheck(currentTurn);
        List<Move> opponentMoves = getAllLegalMoves(currentTurn);
        String suffix = "";
        if (opponentMoves.isEmpty()) {
            if (opponentInCheck) {
                result = moverColor == PieceColor.WHITE
                        ? GameResult.WHITE_WIN_CHECKMATE
                        : GameResult.BLACK_WIN_CHECKMATE;
                suffix = "#";
            } else {
                result = GameResult.DRAW_STALEMATE;
            }
        } else {
            if (opponentInCheck) suffix = "+";
            if (halfMoveClock >= 100) {
                result = GameResult.DRAW_FIFTY_MOVE;
            } else if (positionCounts.getOrDefault(positionKey(), 0) >= 3) {
                result = GameResult.DRAW_REPETITION;
            } else if (isInsufficientMaterial()) {
                result = GameResult.DRAW_INSUFFICIENT_MATERIAL;
            }
        }

        String finalSan = sanBase + suffix;
        Move executed = new Move(fr, fc, tr, tc, matched.getPromotionType(), finalSan,
                captured != null, matched.isCastle(), matched.isEnPassant());
        lastMove = executed;
        moveNotations.add(finalSan);
        return executed;
    }

    public GameStateSnapshot createSnapshot(String roomId, String whitePlayer, String blackPlayer,
                                            long whiteTimeMs, long blackTimeMs) {
        boolean check = !result.isGameOver() && isInCheck(currentTurn);
        int kRow = -1, kCol = -1;
        if (check || result == GameResult.WHITE_WIN_CHECKMATE || result == GameResult.BLACK_WIN_CHECKMATE) {
            PieceColor checkedSide = (result == GameResult.WHITE_WIN_CHECKMATE) ? PieceColor.BLACK
                    : (result == GameResult.BLACK_WIN_CHECKMATE) ? PieceColor.WHITE : currentTurn;
            int[] kp = findKing(board, checkedSide);
            if (kp != null) {
                kRow = kp[0];
                kCol = kp[1];
                check = true;
            }
        }
        return new GameStateSnapshot(
                roomId, whitePlayer, blackPlayer, board, currentTurn,
                check, kRow, kCol, lastMove, moveNotations,
                capturedByWhite, capturedByBlack, whiteTimeMs, blackTimeMs, result,
                whiteKingSideCastle, whiteQueenSideCastle, blackKingSideCastle, blackQueenSideCastle,
                enPassantRow, enPassantCol, halfMoveClock, fullMoveNumber
        );
    }

    public String toPgn(String whiteName, String blackName) {
        StringBuilder sb = new StringBuilder();
        sb.append("[Event \"CMP180 Network Chess\"]\n");
        sb.append("[Date \"").append(LocalDate.now()).append("\"]\n");
        sb.append("[White \"").append(whiteName != null ? whiteName : "White").append("\"]\n");
        sb.append("[Black \"").append(blackName != null ? blackName : "Black").append("\"]\n");
        sb.append("[Result \"").append(result.getPgnResult()).append("\"]\n\n");
        for (int i = 0; i < moveNotations.size(); i++) {
            if (i % 2 == 0) {
                sb.append((i / 2) + 1).append(". ");
            }
            sb.append(moveNotations.get(i)).append(' ');
            if (i % 12 == 11) sb.append('\n');
        }
        sb.append(result.getPgnResult()).append('\n');
        return sb.toString();
    }

    private String buildSanPrefix(Piece moving, Move move) {
        if (move.isCastle()) {
            return move.getToCol() == 6 ? "O-O" : "O-O-O";
        }
        StringBuilder sb = new StringBuilder();
        boolean isCapture = move.isCapture() || board[move.getToRow()][move.getToCol()] != null;
        if (moving.getType() == PieceType.PAWN) {
            if (isCapture) {
                sb.append((char) ('a' + move.getFromCol())).append('x');
            }
        } else {
            sb.append(moving.getType().getSanLetter());
            // Disambiguate if another same-type friendly piece can legally move to the same square
            boolean sameFile = false, sameRank = false, ambiguous = false;
            for (int r = 0; r < 8; r++) {
                for (int c = 0; c < 8; c++) {
                    if (r == move.getFromRow() && c == move.getFromCol()) continue;
                    Piece other = board[r][c];
                    if (other != null && other.equals(moving)) {
                        for (Move om : getLegalMovesFrom(r, c)) {
                            if (om.getToRow() == move.getToRow() && om.getToCol() == move.getToCol()) {
                                ambiguous = true;
                                if (c == move.getFromCol()) sameFile = true;
                                if (r == move.getFromRow()) sameRank = true;
                            }
                        }
                    }
                }
            }
            if (ambiguous) {
                if (!sameFile) sb.append((char) ('a' + move.getFromCol()));
                else if (!sameRank) sb.append(8 - move.getFromRow());
                else sb.append(Move.squareName(move.getFromRow(), move.getFromCol()));
            }
            if (isCapture) sb.append('x');
        }
        sb.append(Move.squareName(move.getToRow(), move.getToCol()));
        if (move.getPromotionType() != null) {
            sb.append('=').append(move.getPromotionType().getSanLetter());
        }
        return sb.toString();
    }

    private void updateCastlingRights(Piece moving, int fr, int fc, int tr, int tc) {
        if (moving.getType() == PieceType.KING) {
            if (moving.getColor() == PieceColor.WHITE) {
                whiteKingSideCastle = false;
                whiteQueenSideCastle = false;
            } else {
                blackKingSideCastle = false;
                blackQueenSideCastle = false;
            }
        }
        if ((fr == 7 && fc == 0) || (tr == 7 && tc == 0)) whiteQueenSideCastle = false;
        if ((fr == 7 && fc == 7) || (tr == 7 && tc == 7)) whiteKingSideCastle = false;
        if ((fr == 0 && fc == 0) || (tr == 0 && tc == 0)) blackQueenSideCastle = false;
        if ((fr == 0 && fc == 7) || (tr == 0 && tc == 7)) blackKingSideCastle = false;
    }

    private List<Move> generatePseudoLegalMoves(int r, int c, Piece piece) {
        List<Move> moves = new ArrayList<>();
        PieceColor color = piece.getColor();
        switch (piece.getType()) {
            case PAWN -> generatePawnMoves(r, c, color, moves);
            case KNIGHT -> generateStepMoves(r, c, color, new int[][]{
                    {-2, -1}, {-2, 1}, {-1, -2}, {-1, 2}, {1, -2}, {1, 2}, {2, -1}, {2, 1}
            }, moves);
            case BISHOP -> generateSlideMoves(r, c, color, new int[][]{{-1, -1}, {-1, 1}, {1, -1}, {1, 1}}, moves);
            case ROOK -> generateSlideMoves(r, c, color, new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}, moves);
            case QUEEN -> generateSlideMoves(r, c, color, new int[][]{
                    {-1, -1}, {-1, 1}, {1, -1}, {1, 1}, {-1, 0}, {1, 0}, {0, -1}, {0, 1}
            }, moves);
            case KING -> {
                generateStepMoves(r, c, color, new int[][]{
                        {-1, -1}, {-1, 0}, {-1, 1}, {0, -1}, {0, 1}, {1, -1}, {1, 0}, {1, 1}
                }, moves);
                generateCastlingMoves(r, c, color, moves);
            }
        }
        return moves;
    }

    private void generatePawnMoves(int r, int c, PieceColor color, List<Move> moves) {
        int dir = color == PieceColor.WHITE ? -1 : 1;
        int startRow = color == PieceColor.WHITE ? 6 : 1;
        int promoRow = color == PieceColor.WHITE ? 0 : 7;

        int oneStep = r + dir;
        if (inBounds(oneStep, c) && board[oneStep][c] == null) {
            addPawnMoveOrPromotions(r, c, oneStep, c, promoRow, false, false, moves);
            int twoStep = r + 2 * dir;
            if (r == startRow && board[twoStep][c] == null) {
                moves.add(new Move(r, c, twoStep, c));
            }
        }

        for (int dc : new int[]{-1, 1}) {
            int tc = c + dc;
            if (!inBounds(oneStep, tc)) continue;
            Piece target = board[oneStep][tc];
            if (target != null && target.getColor() != color) {
                addPawnMoveOrPromotions(r, c, oneStep, tc, promoRow, true, false, moves);
            } else if (oneStep == enPassantRow && tc == enPassantCol) {
                moves.add(new Move(r, c, oneStep, tc, null, null, true, false, true));
            }
        }
    }

    private void addPawnMoveOrPromotions(int fr, int fc, int tr, int tc, int promoRow,
                                         boolean capture, boolean enPassant, List<Move> moves) {
        if (tr == promoRow) {
            for (PieceType pt : new PieceType[]{PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT}) {
                moves.add(new Move(fr, fc, tr, tc, pt, null, capture, false, enPassant));
            }
        } else {
            moves.add(new Move(fr, fc, tr, tc, null, null, capture, false, enPassant));
        }
    }

    private void generateStepMoves(int r, int c, PieceColor color, int[][] deltas, List<Move> moves) {
        for (int[] d : deltas) {
            int nr = r + d[0], nc = c + d[1];
            if (!inBounds(nr, nc)) continue;
            Piece target = board[nr][nc];
            if (target == null) {
                moves.add(new Move(r, c, nr, nc));
            } else if (target.getColor() != color) {
                moves.add(new Move(r, c, nr, nc, null, null, true, false, false));
            }
        }
    }

    private void generateSlideMoves(int r, int c, PieceColor color, int[][] dirs, List<Move> moves) {
        for (int[] d : dirs) {
            int nr = r + d[0], nc = c + d[1];
            while (inBounds(nr, nc)) {
                Piece target = board[nr][nc];
                if (target == null) {
                    moves.add(new Move(r, c, nr, nc));
                } else {
                    if (target.getColor() != color) {
                        moves.add(new Move(r, c, nr, nc, null, null, true, false, false));
                    }
                    break;
                }
                nr += d[0];
                nc += d[1];
            }
        }
    }

    private void generateCastlingMoves(int r, int c, PieceColor color, List<Move> moves) {
        int homeRow = color == PieceColor.WHITE ? 7 : 0;
        if (r != homeRow || c != 4) return;
        PieceColor enemy = color.opposite();
        if (isSquareAttacked(board, homeRow, 4, enemy)) return;

        boolean canKingSide = color == PieceColor.WHITE ? whiteKingSideCastle : blackKingSideCastle;
        if (canKingSide && board[homeRow][5] == null && board[homeRow][6] == null
                && board[homeRow][7] != null && board[homeRow][7].getType() == PieceType.ROOK
                && board[homeRow][7].getColor() == color
                && !isSquareAttacked(board, homeRow, 5, enemy)
                && !isSquareAttacked(board, homeRow, 6, enemy)) {
            moves.add(new Move(homeRow, 4, homeRow, 6, null, null, false, true, false));
        }

        boolean canQueenSide = color == PieceColor.WHITE ? whiteQueenSideCastle : blackQueenSideCastle;
        if (canQueenSide && board[homeRow][1] == null && board[homeRow][2] == null && board[homeRow][3] == null
                && board[homeRow][0] != null && board[homeRow][0].getType() == PieceType.ROOK
                && board[homeRow][0].getColor() == color
                && !isSquareAttacked(board, homeRow, 3, enemy)
                && !isSquareAttacked(board, homeRow, 2, enemy)) {
            moves.add(new Move(homeRow, 4, homeRow, 2, null, null, false, true, false));
        }
    }

    private boolean leavesKingInCheck(Move move, PieceColor moverColor) {
        Piece[][] sim = new Piece[8][8];
        for (int r = 0; r < 8; r++) {
            System.arraycopy(board[r], 0, sim[r], 0, 8);
        }
        Piece moving = sim[move.getFromRow()][move.getFromCol()];
        sim[move.getFromRow()][move.getFromCol()] = null;
        if (move.isEnPassant()) {
            sim[move.getFromRow()][move.getToCol()] = null;
        }
        sim[move.getToRow()][move.getToCol()] = move.getPromotionType() != null
                ? new Piece(moverColor, move.getPromotionType())
                : moving;
        if (move.isCastle()) {
            int row = move.getToRow();
            if (move.getToCol() == 6) {
                sim[row][5] = sim[row][7];
                sim[row][7] = null;
            } else if (move.getToCol() == 2) {
                sim[row][3] = sim[row][0];
                sim[row][0] = null;
            }
        }
        int[] kingPos = findKing(sim, moverColor);
        return kingPos == null || isSquareAttacked(sim, kingPos[0], kingPos[1], moverColor.opposite());
    }

    private static int[] findKing(Piece[][] b, PieceColor color) {
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                Piece p = b[r][c];
                if (p != null && p.getColor() == color && p.getType() == PieceType.KING) {
                    return new int[]{r, c};
                }
            }
        }
        return null;
    }

    private static boolean isSquareAttacked(Piece[][] b, int targetRow, int targetCol, PieceColor byColor) {
        // Pawn attacks
        int pawnSrcRow = byColor == PieceColor.WHITE ? targetRow + 1 : targetRow - 1;
        for (int dc : new int[]{-1, 1}) {
            int pc = targetCol + dc;
            if (inBounds(pawnSrcRow, pc)) {
                Piece p = b[pawnSrcRow][pc];
                if (p != null && p.getColor() == byColor && p.getType() == PieceType.PAWN) return true;
            }
        }
        // Knight attacks
        int[][] knightDeltas = {{-2, -1}, {-2, 1}, {-1, -2}, {-1, 2}, {1, -2}, {1, 2}, {2, -1}, {2, 1}};
        for (int[] d : knightDeltas) {
            int nr = targetRow + d[0], nc = targetCol + d[1];
            if (inBounds(nr, nc)) {
                Piece p = b[nr][nc];
                if (p != null && p.getColor() == byColor && p.getType() == PieceType.KNIGHT) return true;
            }
        }
        // King attacks
        for (int dr = -1; dr <= 1; dr++) {
            for (int dc = -1; dc <= 1; dc++) {
                if (dr == 0 && dc == 0) continue;
                int nr = targetRow + dr, nc = targetCol + dc;
                if (inBounds(nr, nc)) {
                    Piece p = b[nr][nc];
                    if (p != null && p.getColor() == byColor && p.getType() == PieceType.KING) return true;
                }
            }
        }
        // Diagonal sliders (Bishop / Queen)
        int[][] diagDirs = {{-1, -1}, {-1, 1}, {1, -1}, {1, 1}};
        for (int[] d : diagDirs) {
            int nr = targetRow + d[0], nc = targetCol + d[1];
            while (inBounds(nr, nc)) {
                Piece p = b[nr][nc];
                if (p != null) {
                    if (p.getColor() == byColor && (p.getType() == PieceType.BISHOP || p.getType() == PieceType.QUEEN)) {
                        return true;
                    }
                    break;
                }
                nr += d[0];
                nc += d[1];
            }
        }
        // Orthogonal sliders (Rook / Queen)
        int[][] orthoDirs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        for (int[] d : orthoDirs) {
            int nr = targetRow + d[0], nc = targetCol + d[1];
            while (inBounds(nr, nc)) {
                Piece p = b[nr][nc];
                if (p != null) {
                    if (p.getColor() == byColor && (p.getType() == PieceType.ROOK || p.getType() == PieceType.QUEEN)) {
                        return true;
                    }
                    break;
                }
                nr += d[0];
                nc += d[1];
            }
        }
        return false;
    }

    private boolean isInsufficientMaterial() {
        List<Piece> minors = new ArrayList<>();
        List<Integer> bishopSquareColors = new ArrayList<>();
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                Piece p = board[r][c];
                if (p == null || p.getType() == PieceType.KING) continue;
                if (p.getType() == PieceType.PAWN || p.getType() == PieceType.ROOK || p.getType() == PieceType.QUEEN) {
                    return false;
                }
                minors.add(p);
                if (p.getType() == PieceType.BISHOP) {
                    bishopSquareColors.add((r + c) % 2);
                }
            }
        }
        if (minors.size() <= 1) return true; // K vs K, K+N vs K, K+B vs K
        if (minors.size() == 2 && bishopSquareColors.size() == 2) {
            return minors.get(0).getColor() != minors.get(1).getColor()
                    && bishopSquareColors.get(0).equals(bishopSquareColors.get(1));
        }
        return false;
    }

    private void recordCurrentPosition() {
        String key = positionKey();
        positionCounts.put(key, positionCounts.getOrDefault(key, 0) + 1);
    }

    private String positionKey() {
        StringBuilder sb = new StringBuilder(80);
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                Piece p = board[r][c];
                sb.append(p == null ? '.' : (p.getColor() == PieceColor.WHITE ? p.getType().name().charAt(0)
                        : Character.toLowerCase(p.getType().name().charAt(0))));
            }
        }
        sb.append('|').append(currentTurn.name().charAt(0))
                .append('|').append(whiteKingSideCastle ? 'K' : '-')
                .append(whiteQueenSideCastle ? 'Q' : '-')
                .append(blackKingSideCastle ? 'k' : '-')
                .append(blackQueenSideCastle ? 'q' : '-')
                .append('|').append(enPassantRow).append(',').append(enPassantCol);
        return sb.toString();
    }

    public static boolean inBounds(int row, int col) {
        return row >= 0 && row < 8 && col >= 0 && col < 8;
    }
}
