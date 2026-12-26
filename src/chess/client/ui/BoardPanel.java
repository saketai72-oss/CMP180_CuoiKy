package chess.client.ui;

import chess.common.chess.ChessEngine;
import chess.common.chess.GameStateSnapshot;
import chess.common.chess.Move;
import chess.common.chess.Piece;
import chess.common.chess.PieceColor;
import chess.common.chess.PieceType;

import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Interactive 3D-framed 8x8 Java 2D chessboard with a 60 FPS motion engine:
 * - Mahogany & brass beveled 3D wood frame
 * - Smooth parabolic piece glide & lift animations
 * - Hover square highlight & glowing legal move targets
 * - Pulsing king-in-check alarm & capture particle bursts
 */
public class BoardPanel extends JPanel {
    private static final int BOARD_MARGIN = 30;
    private static final float GLIDE_DURATION_SEC = 0.24f;
    private static final Random RNG = new Random();

    private GameStateSnapshot snapshot;
    private ChessEngine localEngine = new ChessEngine();
    private PieceColor myColor = PieceColor.WHITE;

    private int selectedRow = -1;
    private int selectedCol = -1;
    private int hoverRow = -1;
    private int hoverCol = -1;
    private List<Move> legalMovesForSelection = new ArrayList<>();
    private Consumer<Move> onMoveSelected;

    // 60 FPS motion state
    private final Timer animTimer;
    private long lastFrameNs = System.nanoTime();
    private float pulsePhase = 0f;
    private float selectLift = 0f;

    // Active piece glide animation
    private Piece glidingPiece = null;
    private int glideFromRow, glideFromCol, glideToRow, glideToCol;
    private float glideProgress = 1f;

    // Capture spark/dust particles
    private static final class Particle {
        float x, y;       // normalized board coordinates [0..8]
        float vx, vy;
        float life;       // remaining [0..1]
        float size;
        Color color;
    }
    private final List<Particle> particles = new ArrayList<>();

    public BoardPanel() {
        setOpaque(false);
        setPreferredSize(new Dimension(560, 560));
        setMinimumSize(new Dimension(420, 420));

        animTimer = new Timer(16, e -> tickAnimation());
        animTimer.start();

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                handleClick(e.getX(), e.getY());
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoverRow = -1;
                hoverCol = -1;
            }
        });

        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                updateHover(e.getX(), e.getY());
            }
        });
    }

    public void setOnMoveSelected(Consumer<Move> onMoveSelected) {
        this.onMoveSelected = onMoveSelected;
    }

    public void updateState(GameStateSnapshot snap, PieceColor assignedColor) {
        GameStateSnapshot prev = this.snapshot;
        this.snapshot = snap;
        this.myColor = assignedColor != null ? assignedColor : PieceColor.WHITE;
        this.localEngine = snap != null ? ChessEngine.fromSnapshot(snap) : new ChessEngine();
        clearSelection();

        // Trigger smooth glide + optional capture burst when a new move arrives
        if (prev != null && snap != null && snap.getLastMove() != null) {
            Move lm = snap.getLastMove();
            if (prev.getLastMove() == null || !lm.sameCoordinates(prev.getLastMove())
                    || snap.getMoveNotations().size() != prev.getMoveNotations().size()) {
                Piece moved = snap.getPiece(lm.getToRow(), lm.getToCol());
                if (moved != null) {
                    glidingPiece = moved;
                    glideFromRow = lm.getFromRow();
                    glideFromCol = lm.getFromCol();
                    glideToRow = lm.getToRow();
                    glideToCol = lm.getToCol();
                    glideProgress = 0f;
                }
                if (lm.isCapture() || lm.isEnPassant()) {
                    spawnCaptureBurst(lm.getToRow(), lm.getToCol());
                }
            }
        }
        repaint();
    }

    public void clearSelection() {
        selectedRow = -1;
        selectedCol = -1;
        selectLift = 0f;
        legalMovesForSelection = new ArrayList<>();
    }

    private void tickAnimation() {
        long now = System.nanoTime();
        float dt = Math.min(0.05f, (now - lastFrameNs) / 1_000_000_000f);
        lastFrameNs = now;

        pulsePhase += dt * 3.8f;
        if (pulsePhase > Math.PI * 2) pulsePhase -= (float) (Math.PI * 2);

        boolean needsRepaint = false;

        if (selectedRow != -1 && selectLift < 1f) {
            selectLift = Math.min(1f, selectLift + dt * 7.5f);
            needsRepaint = true;
        }
        if (glidingPiece != null) {
            glideProgress = Math.min(1f, glideProgress + dt / GLIDE_DURATION_SEC);
            if (glideProgress >= 1f) {
                glidingPiece = null;
            }
            needsRepaint = true;
        }
        if (!particles.isEmpty()) {
            Iterator<Particle> it = particles.iterator();
            while (it.hasNext()) {
                Particle p = it.next();
                p.x += p.vx * dt;
                p.y += p.vy * dt;
                p.vx *= 0.94f;
                p.vy *= 0.94f;
                p.life -= dt * 2.1f;
                if (p.life <= 0f) it.remove();
            }
            needsRepaint = true;
        }
        if (snapshot != null && snapshot.isInCheck()) {
            needsRepaint = true;
        }
        if (selectedRow != -1 || hoverRow != -1) {
            needsRepaint = true;
        }
        if (needsRepaint && isShowing()) {
            repaint();
        }
    }

    private void spawnCaptureBurst(int boardRow, int boardCol) {
        float cx = boardCol + 0.5f;
        float cy = boardRow + 0.5f;
        for (int i = 0; i < 16; i++) {
            Particle p = new Particle();
            double angle = RNG.nextDouble() * Math.PI * 2.0;
            float speed = 0.9f + RNG.nextFloat() * 1.9f;
            p.x = cx;
            p.y = cy;
            p.vx = (float) Math.cos(angle) * speed;
            p.vy = (float) Math.sin(angle) * speed;
            p.life = 0.7f + RNG.nextFloat() * 0.3f;
            p.size = 3.5f + RNG.nextFloat() * 4.5f;
            p.color = (i % 3 == 0) ? StitchTheme.GOLD_ACCENT
                    : (i % 2 == 0) ? new Color(0xF5D27D) : new Color(0xE8F5E9);
            particles.add(p);
        }
    }

    private Rectangle getBoardBounds() {
        int size = Math.min(getWidth(), getHeight()) - 2 * BOARD_MARGIN;
        size = Math.max(240, (size / 8) * 8);
        int x = (getWidth() - size) / 2;
        int y = (getHeight() - size) / 2;
        return new Rectangle(x, y, size, size);
    }

    private int[] screenToBoard(int mx, int my) {
        Rectangle bounds = getBoardBounds();
        if (!bounds.contains(mx, my)) return null;
        int sqSize = bounds.width / 8;
        int viewCol = (mx - bounds.x) / sqSize;
        int viewRow = (my - bounds.y) / sqSize;
        int boardRow = myColor == PieceColor.WHITE ? viewRow : 7 - viewRow;
        int boardCol = myColor == PieceColor.WHITE ? viewCol : 7 - viewCol;
        if (!ChessEngine.inBounds(boardRow, boardCol)) return null;
        return new int[]{boardRow, boardCol};
    }

    private void updateHover(int mx, int my) {
        int[] cell = screenToBoard(mx, my);
        if (cell == null) {
            hoverRow = -1;
            hoverCol = -1;
        } else {
            hoverRow = cell[0];
            hoverCol = cell[1];
        }
    }

    private void handleClick(int mx, int my) {
        if (snapshot == null || snapshot.getResult().isGameOver()) return;
        if (snapshot.getCurrentTurn() != myColor) return;

        int[] cell = screenToBoard(mx, my);
        if (cell == null) return;
        int boardRow = cell[0];
        int boardCol = cell[1];

        // Check if clicking one of the legal target squares for current selection
        if (selectedRow != -1) {
            List<Move> matchingTargets = new ArrayList<>();
            for (Move m : legalMovesForSelection) {
                if (m.getToRow() == boardRow && m.getToCol() == boardCol) {
                    matchingTargets.add(m);
                }
            }
            if (!matchingTargets.isEmpty()) {
                Move chosen = matchingTargets.get(0);
                if (matchingTargets.size() > 1) {
                    PieceType promo = askPromotionChoice();
                    if (promo == null) {
                        clearSelection();
                        repaint();
                        return;
                    }
                    chosen = new Move(selectedRow, selectedCol, boardRow, boardCol, promo);
                }
                clearSelection();
                repaint();
                if (onMoveSelected != null) {
                    onMoveSelected.accept(chosen);
                }
                return;
            }
        }

        // Otherwise try selecting a friendly piece
        Piece clicked = snapshot.getPiece(boardRow, boardCol);
        if (clicked != null && clicked.getColor() == myColor) {
            if (selectedRow == boardRow && selectedCol == boardCol) {
                clearSelection();
            } else {
                selectedRow = boardRow;
                selectedCol = boardCol;
                selectLift = 0.05f;
                legalMovesForSelection = localEngine.getLegalMovesFrom(boardRow, boardCol);
            }
        } else {
            clearSelection();
        }
        repaint();
    }

    private PieceType askPromotionChoice() {
        String[] options = {"Hậu (Q)", "Xe (R)", "Tượng (B)", "Mã (N)"};
        int choice = JOptionPane.showOptionDialog(
                this,
                "Chọn quân phong cấp cho Tốt:",
                "Phong cấp",
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE,
                null,
                options,
                options[0]
        );
        return switch (choice) {
            case 0 -> PieceType.QUEEN;
            case 1 -> PieceType.ROOK;
            case 2 -> PieceType.BISHOP;
            case 3 -> PieceType.KNIGHT;
            default -> null;
        };
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        Rectangle bounds = getBoardBounds();
        int sqSize = bounds.width / 8;
        int framePad = 14;
        float pulse = (float) (0.5 + 0.5 * Math.sin(pulsePhase));

        // 1. 3D Elevated Mahogany Wood Frame & Ambient Drop Shadow
        int fx = bounds.x - framePad;
        int fy = bounds.y - framePad;
        int fw = bounds.width + framePad * 2;
        int fh = bounds.height + framePad * 2;

        // Deep layered table shadow
        g2.setColor(new Color(0, 0, 0, 130));
        g2.fill(new RoundRectangle2D.Double(fx + 2, fy + 10, fw, fh, 16, 16));
        g2.setColor(new Color(0, 0, 0, 70));
        g2.fill(new RoundRectangle2D.Double(fx + 4, fy + 16, fw - 4, fh, 18, 18));

        // Physical front wood thickness lip (3D bevel)
        g2.setColor(StitchTheme.WOOD_DARK);
        g2.fill(new RoundRectangle2D.Double(fx, fy + 6, fw, fh - 1, 14, 14));

        // Top beveled mahogany frame
        g2.setPaint(new GradientPaint(fx, fy, StitchTheme.WOOD_LIGHT, fx + fw, fy + fh, StitchTheme.WOOD_MID));
        g2.fill(new RoundRectangle2D.Double(fx, fy, fw, fh, 14, 14));

        // Specular top bevel highlight on wood frame
        g2.setColor(new Color(255, 232, 195, 58));
        g2.setStroke(new BasicStroke(1.5f));
        g2.draw(new RoundRectangle2D.Double(fx + 1, fy + 1, fw - 2, fh - 2, 13, 13));

        // Brushed brass inner inlay trim around the 8x8 playing field
        g2.setColor(StitchTheme.BRASS_TRIM);
        g2.setStroke(new BasicStroke(2.2f));
        g2.drawRect(bounds.x - 2, bounds.y - 2, bounds.width + 3, bounds.height + 3);

        Move lastMove = snapshot != null ? snapshot.getLastMove() : null;

        // 2. Render 8x8 3D beveled squares
        for (int viewRow = 0; viewRow < 8; viewRow++) {
            for (int viewCol = 0; viewCol < 8; viewCol++) {
                int r = myColor == PieceColor.WHITE ? viewRow : 7 - viewRow;
                int c = myColor == PieceColor.WHITE ? viewCol : 7 - viewCol;
                int x = bounds.x + viewCol * sqSize;
                int y = bounds.y + viewRow * sqSize;

                boolean isLight = (r + c) % 2 == 0;
                Color cTop = isLight ? StitchTheme.BOARD_LIGHT : StitchTheme.BOARD_DARK;
                Color cBot = isLight ? StitchTheme.BOARD_LIGHT_SHADE : StitchTheme.BOARD_DARK_SHADE;

                if (lastMove != null && ((lastMove.getFromRow() == r && lastMove.getFromCol() == c)
                        || (lastMove.getToRow() == r && lastMove.getToCol() == c))) {
                    cTop = StitchTheme.blend(cTop, StitchTheme.BOARD_LAST_MOVE, 0.70f);
                    cBot = StitchTheme.blend(cBot, StitchTheme.BOARD_LAST_MOVE, 0.78f);
                }
                if (r == selectedRow && c == selectedCol) {
                    cTop = StitchTheme.blend(cTop, StitchTheme.BOARD_SELECTED, 0.65f);
                    cBot = StitchTheme.blend(cBot, StitchTheme.BOARD_SELECTED, 0.75f);
                }

                g2.setPaint(new GradientPaint(x, y, cTop, x + sqSize, y + sqSize, cBot));
                g2.fillRect(x, y, sqSize, sqSize);

                // Subtle 3D square bevel edge
                g2.setColor(new Color(255, 255, 255, isLight ? 45 : 22));
                g2.drawLine(x, y, x + sqSize - 1, y);
                g2.drawLine(x, y, x, y + sqSize - 1);

                // Hover tile highlight
                if (r == hoverRow && c == hoverCol && snapshot != null && !snapshot.getResult().isGameOver()) {
                    g2.setColor(new Color(255, 255, 255, 55));
                    g2.setStroke(new BasicStroke(2f));
                    g2.drawRect(x + 1, y + 1, sqSize - 3, sqSize - 3);
                }

                // Pulsing King-in-Check glow alarm
                if (snapshot != null && snapshot.isInCheck()
                        && snapshot.getCheckedKingRow() == r && snapshot.getCheckedKingCol() == c) {
                    float cx = x + sqSize / 2f;
                    float cy = y + sqSize / 2f;
                    RadialGradientPaint checkGlow = new RadialGradientPaint(
                            new Point2D.Double(cx, cy), sqSize * 0.68f,
                            new float[]{0f, 0.65f, 1f},
                            new Color[]{
                                    new Color(0xFF, 0x2A, 0x2A, Math.round(180 + 60 * pulse)),
                                    new Color(0xBA, 0x1A, 0x1A, Math.round(120 + 50 * pulse)),
                                    new Color(0xBA, 0x1A, 0x1A, 0)
                            }
                    );
                    g2.setPaint(checkGlow);
                    g2.fillRect(x, y, sqSize, sqSize);
                    g2.setColor(new Color(0xFF, 0x6B, 0x6B, Math.round(180 + 75 * pulse)));
                    g2.setStroke(new BasicStroke(3f));
                    g2.drawRect(x + 2, y + 2, sqSize - 4, sqSize - 4);
                }

                // Glowing legal move markers
                for (Move lm : legalMovesForSelection) {
                    if (lm.getToRow() == r && lm.getToCol() == c) {
                        boolean isCap = lm.isCapture() || (snapshot != null && snapshot.getPiece(r, c) != null);
                        if (isCap) {
                            g2.setColor(new Color(0xE5, 0xB8, 0x5B, Math.round(165 + 75 * pulse)));
                            g2.setStroke(new BasicStroke(Math.max(3f, sqSize * 0.075f)));
                            int pad = (int) (sqSize * 0.08);
                            g2.drawOval(x + pad, y + pad, sqSize - 2 * pad, sqSize - 2 * pad);
                        } else {
                            int d = Math.round(sqSize * (0.27f + 0.04f * pulse));
                            g2.setColor(new Color(0x00, 0x46, 0x26, 170));
                            g2.fillOval(x + (sqSize - d) / 2, y + (sqSize - d) / 2, d, d);
                            g2.setColor(new Color(0x48, 0xC7, 0x8E, 180));
                            int innerD = Math.max(4, d - 6);
                            g2.fillOval(x + (sqSize - innerD) / 2, y + (sqSize - innerD) / 2, innerD, innerD);
                        }
                        break;
                    }
                }

                // Coordinates
                g2.setFont(StitchTheme.MONO_SM.deriveFont(Font.BOLD, Math.max(10f, sqSize * 0.18f)));
                Color coordColor = isLight ? StitchTheme.BOARD_DARK_SHADE : StitchTheme.BOARD_LIGHT;
                g2.setColor(coordColor);
                if (viewCol == 0) {
                    g2.drawString(String.valueOf(8 - r), x + 4, y + Math.max(12, (int) (sqSize * 0.22)));
                }
                if (viewRow == 7) {
                    String fileChar = String.valueOf((char) ('a' + c));
                    int sw = g2.getFontMetrics().stringWidth(fileChar);
                    g2.drawString(fileChar, x + sqSize - sw - 4, y + sqSize - 4);
                }
            }
        }

        // 3. Soft static pieces pass (skipping selected & gliding pieces so they render on top)
        for (int viewRow = 0; viewRow < 8; viewRow++) {
            for (int viewCol = 0; viewCol < 8; viewCol++) {
                int r = myColor == PieceColor.WHITE ? viewRow : 7 - viewRow;
                int c = myColor == PieceColor.WHITE ? viewCol : 7 - viewCol;
                if (r == selectedRow && c == selectedCol) continue;
                if (glidingPiece != null && r == glideToRow && c == glideToCol) continue;

                Piece piece = snapshot != null ? snapshot.getPiece(r, c) : localEngine.getPiece(r, c);
                if (piece != null) {
                    int x = bounds.x + viewCol * sqSize;
                    int y = bounds.y + viewRow * sqSize;
                    ChessPieceRenderer.drawPiece(g2, piece, x, y, sqSize, 0f);
                }
            }
        }

        // 4. Lifted selected piece rendered above neighbors
        if (selectedRow != -1 && selectedCol != -1) {
            Piece sel = snapshot != null ? snapshot.getPiece(selectedRow, selectedCol) : localEngine.getPiece(selectedRow, selectedCol);
            if (sel != null) {
                int vRow = myColor == PieceColor.WHITE ? selectedRow : 7 - selectedRow;
                int vCol = myColor == PieceColor.WHITE ? selectedCol : 7 - selectedCol;
                int x = bounds.x + vCol * sqSize;
                int y = bounds.y + vRow * sqSize;
                ChessPieceRenderer.drawPiece(g2, sel, x, y, sqSize, selectLift);
            }
        }

        // 5. Smooth parabolic gliding piece with glow trail
        if (glidingPiece != null) {
            float t = easeOutCubic(glideProgress);
            int vfRow = myColor == PieceColor.WHITE ? glideFromRow : 7 - glideFromRow;
            int vfCol = myColor == PieceColor.WHITE ? glideFromCol : 7 - glideFromCol;
            int vtRow = myColor == PieceColor.WHITE ? glideToRow : 7 - glideToRow;
            int vtCol = myColor == PieceColor.WHITE ? glideToCol : 7 - glideToCol;

            double fxP = bounds.x + vfCol * sqSize;
            double fyP = bounds.y + vfRow * sqSize;
            double txP = bounds.x + vtCol * sqSize;
            double tyP = bounds.y + vtRow * sqSize;

            double curX = fxP + (txP - fxP) * t;
            double curY = fyP + (tyP - fyP) * t;
            float arcLift = (float) Math.sin(glideProgress * Math.PI) * 0.95f;

            // Golden motion trail from origin to current position
            g2.setColor(new Color(0xE5, 0xB8, 0x5B, Math.round(130 * (1f - glideProgress))));
            g2.setStroke(new BasicStroke(Math.max(3f, sqSize * 0.08f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine((int) (fxP + sqSize / 2.0), (int) (fyP + sqSize / 2.0),
                    (int) (curX + sqSize / 2.0), (int) (curY + sqSize / 2.0));

            ChessPieceRenderer.drawPiece(g2, glidingPiece, curX, curY, sqSize, arcLift);
        }

        // 6. Capture spark particles
        for (Particle p : particles) {
            float vx = myColor == PieceColor.WHITE ? p.x : (8f - p.x);
            float vy = myColor == PieceColor.WHITE ? p.y : (8f - p.y);
            int px = Math.round(bounds.x + vx * sqSize);
            int py = Math.round(bounds.y + vy * sqSize);
            int sz = Math.max(2, Math.round(p.size * p.life));
            int alpha = Math.max(0, Math.min(255, Math.round(255 * p.life)));
            g2.setColor(new Color(p.color.getRed(), p.color.getGreen(), p.color.getBlue(), alpha));
            g2.fillOval(px - sz / 2, py - sz / 2, sz, sz);
        }

        g2.dispose();
    }

    private static float easeOutCubic(float t) {
        float inv = 1f - t;
        return 1f - inv * inv * inv;
    }
}
