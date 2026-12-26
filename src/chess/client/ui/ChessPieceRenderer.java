package chess.client.ui;

import chess.common.chess.Piece;
import chess.common.chess.PieceColor;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.Paint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;

/**
 * 3D Volumetric Staunton Chess Piece Renderer using Java 2D cylindrical & spherical gradients,
 * specular highlights, 3D pedestal rings, and dynamic elevation/cast shadows.
 */
public final class ChessPieceRenderer {
    // 3D Polished Ivory / Alabaster palette for White pieces
    private static final float[] CYL_FRACTIONS = {0.0f, 0.28f, 0.68f, 0.88f, 1.0f};
    private static final Color[] WHITE_CYL_COLORS = {
            new Color(0xE8DEC8),
            new Color(0xFFFDF9), // Left-center specular highlight
            new Color(0xE5D9C3), // Warm midtone
            new Color(0xB8A689), // Right core shadow
            new Color(0xD8CCB6)  // Rim bounce light
    };
    private static final Color WHITE_STROKE = new Color(0x2A251E);
    private static final Color WHITE_COLLAR = new Color(0xA38F6F);
    private static final Color WHITE_SPECULAR = new Color(255, 255, 255, 185);

    // 3D Polished Obsidian / Ebony + Gold Accent palette for Black pieces
    private static final Color[] BLACK_CYL_COLORS = {
            new Color(0x2C3430),
            new Color(0x637069), // Polished specular ridge
            new Color(0x242A27), // Deep obsidian midtone
            new Color(0x0D100F), // Core shadow
            new Color(0x37413C)  // Rim bounce light
    };
    private static final Color BLACK_STROKE = new Color(0x070908);
    private static final Color BLACK_COLLAR = new Color(0xDFB560); // Brushed championship gold trim
    private static final Color BLACK_SPECULAR = new Color(255, 255, 255, 105);

    private ChessPieceRenderer() {}

    public static void drawPiece(Graphics2D g2, Piece piece, int x, int y, int sqSize) {
        drawPiece(g2, piece, (double) x, (double) y, sqSize, 0f);
    }

    /**
     * Draws a 3D shaded chess piece at fractional coordinates (x, y) with vertical 3D lift [0..1].
     */
    public static void drawPiece(Graphics2D g2, Piece piece, double x, double y, int sqSize, float lift) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        float clampedLift = Math.max(0f, Math.min(1.2f, lift));
        double scaleBoost = 1.0 + 0.08 * clampedLift;
        double baseScale = (sqSize / 100.0);

        // 1. Grounded 3D elliptical cast shadow (stays on board surface while piece lifts up!)
        Graphics2D gs = (Graphics2D) g.create();
        gs.translate(x, y);
        gs.scale(baseScale, baseScale);
        double shadowShiftX = 3.0 + 8.5 * clampedLift;
        double shadowShiftY = 4.0 + 11.0 * clampedLift;
        float shadowAlpha = Math.max(0.16f, 0.44f - 0.16f * clampedLift);
        double rx = 31.0 + 4.0 * clampedLift;
        double ry = 10.5 + 2.5 * clampedLift;
        Point2D center = new Point2D.Double(50 + shadowShiftX, 85 + shadowShiftY * 0.45);
        RadialGradientPaint shadowPaint = new RadialGradientPaint(
                center, (float) rx,
                new float[]{0f, 0.65f, 1f},
                new Color[]{
                        new Color(0, 0, 0, Math.round(255 * shadowAlpha)),
                        new Color(0, 0, 0, Math.round(120 * shadowAlpha)),
                        new Color(0, 0, 0, 0)
                }
        );
        gs.setPaint(shadowPaint);
        gs.fill(new Ellipse2D.Double(center.getX() - rx, center.getY() - ry, rx * 2, ry * 2));
        gs.dispose();

        // 2. Transform for lifted/scaled 3D piece body
        double liftPixels = -sqSize * 0.13 * clampedLift;
        double offsetCenter = (sqSize * (1.0 - scaleBoost)) / 2.0;
        g.translate(x + offsetCenter, y + offsetCenter + liftPixels);
        g.scale(baseScale * scaleBoost, baseScale * scaleBoost);

        boolean isWhite = piece.getColor() == PieceColor.WHITE;
        Paint bodyPaint = new LinearGradientPaint(
                18f, 0f, 82f, 0f,
                CYL_FRACTIONS,
                isWhite ? WHITE_CYL_COLORS : BLACK_CYL_COLORS
        );
        Color stroke = isWhite ? WHITE_STROKE : BLACK_STROKE;
        Color collar = isWhite ? WHITE_COLLAR : BLACK_COLLAR;
        Color specular = isWhite ? WHITE_SPECULAR : BLACK_SPECULAR;

        switch (piece.getType()) {
            case PAWN -> drawPawn(g, bodyPaint, stroke, collar, specular, isWhite);
            case ROOK -> drawRook(g, bodyPaint, stroke, collar, specular, isWhite);
            case KNIGHT -> drawKnight(g, bodyPaint, stroke, collar, specular, isWhite);
            case BISHOP -> drawBishop(g, bodyPaint, stroke, collar, specular, isWhite);
            case QUEEN -> drawQueen(g, bodyPaint, stroke, collar, specular, isWhite);
            case KING -> drawKing(g, bodyPaint, stroke, collar, specular, isWhite);
        }

        // 3D Elliptical felt pedestal base cushion
        drawBasePedestal(g, isWhite, stroke, collar);
        g.dispose();
    }

    private static void paint3DShape(Graphics2D g, Shape shape, Paint fillPaint, Color stroke) {
        g.setPaint(fillPaint);
        g.fill(shape);
        g.setColor(stroke);
        g.setStroke(new BasicStroke(2.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(shape);
    }

    private static void drawBasePedestal(Graphics2D g, boolean isWhite, Color stroke, Color collar) {
        Shape rim = new RoundRectangle2D.Double(22, 81.5, 56, 7.5, 7, 7);
        Paint rimPaint = new LinearGradientPaint(
                22f, 0f, 78f, 0f,
                CYL_FRACTIONS,
                isWhite ? WHITE_CYL_COLORS : BLACK_CYL_COLORS
        );
        g.setPaint(rimPaint);
        g.fill(rim);
        g.setColor(stroke);
        g.setStroke(new BasicStroke(2.5f));
        g.draw(rim);

        // Specular gleam along top edge of pedestal
        g.setColor(collar);
        g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(27, 82, 73, 82);
    }

    private static void drawSphereHighlight(Graphics2D g, double cx, double cy, double r, Color spec) {
        RadialGradientPaint rg = new RadialGradientPaint(
                new Point2D.Double(cx, cy), (float) r,
                new float[]{0f, 1f},
                new Color[]{spec, new Color(255, 255, 255, 0)}
        );
        g.setPaint(rg);
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
    }

    private static void drawCollarRing(Graphics2D g, Color collar, double x1, double y, double x2) {
        g.setColor(collar);
        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine((int) Math.round(x1), (int) Math.round(y), (int) Math.round(x2), (int) Math.round(y));
    }

    private static void drawPawn(Graphics2D g, Paint fill, Color stroke, Color collar, Color spec, boolean isWhite) {
        Path2D body = new Path2D.Double();
        body.moveTo(26, 83);
        body.lineTo(74, 83);
        body.quadTo(60, 74, 56, 51);
        body.lineTo(63, 46);
        body.lineTo(37, 46);
        body.lineTo(44, 51);
        body.quadTo(40, 74, 26, 83);
        body.closePath();

        Shape head = new Ellipse2D.Double(36.5, 20, 27, 27);
        paint3DShape(g, body, fill, stroke);
        paint3DShape(g, head, fill, stroke);
        drawSphereHighlight(g, 45, 28, 8.5, spec);
        drawCollarRing(g, collar, 39, 46.5, 61);
        drawCollarRing(g, collar, 31, 76.5, 69);
    }

    private static void drawRook(Graphics2D g, Paint fill, Color stroke, Color collar, Color spec, boolean isWhite) {
        Path2D p = new Path2D.Double();
        p.moveTo(25, 20);
        p.lineTo(35, 20); p.lineTo(35, 29);
        p.lineTo(44, 29); p.lineTo(44, 20);
        p.lineTo(56, 20); p.lineTo(56, 29);
        p.lineTo(65, 29); p.lineTo(65, 20);
        p.lineTo(75, 20);
        p.lineTo(75, 36);
        p.lineTo(67, 43);
        p.lineTo(68, 73);
        p.lineTo(75, 82);
        p.lineTo(25, 82);
        p.lineTo(32, 73);
        p.lineTo(33, 43);
        p.lineTo(25, 36);
        p.closePath();

        paint3DShape(g, p, fill, stroke);
        // Vertical 3D specular highlight strip on tower cylinder
        g.setColor(new Color(255, 255, 255, isWhite ? 95 : 42));
        g.fill(new RoundRectangle2D.Double(38, 45, 6, 25, 3, 3));

        drawCollarRing(g, collar, 34, 43, 66);
        drawCollarRing(g, collar, 33, 73, 67);
    }

    private static void drawKnight(Graphics2D g, Paint fill, Color stroke, Color collar, Color spec, boolean isWhite) {
        Path2D p = new Path2D.Double();
        p.moveTo(25, 83);
        p.lineTo(75, 83);
        p.curveTo(76, 54, 73, 30, 56, 21);
        p.lineTo(51, 13);
        p.lineTo(45, 21);
        p.curveTo(34, 25, 26, 36, 21, 48);
        p.lineTo(28, 54);
        p.curveTo(36, 51, 41, 47, 45, 44);
        p.curveTo(43, 56, 32, 65, 25, 83);
        p.closePath();

        paint3DShape(g, p, fill, stroke);
        drawSphereHighlight(g, 46, 33, 11, spec);

        // Sculpted eye & mane ridge
        g.setColor(collar);
        g.fill(new Ellipse2D.Double(35.5, 31.5, 5.2, 5.2));
        Path2D mane = new Path2D.Double();
        mane.moveTo(57, 27);
        mane.quadTo(67, 44, 64, 69);
        g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(mane);
        drawCollarRing(g, collar, 29, 76.5, 71);
    }

    private static void drawBishop(Graphics2D g, Paint fill, Color stroke, Color collar, Color spec, boolean isWhite) {
        Path2D body = new Path2D.Double();
        body.moveTo(25, 83);
        body.lineTo(75, 83);
        body.quadTo(60, 73, 58, 59);
        body.curveTo(70, 51, 68, 33, 50, 23);
        body.curveTo(32, 33, 30, 51, 42, 59);
        body.quadTo(40, 73, 25, 83);
        body.closePath();

        Shape finial = new Ellipse2D.Double(44.5, 12, 11, 11);
        paint3DShape(g, body, fill, stroke);
        paint3DShape(g, finial, fill, stroke);
        drawSphereHighlight(g, 44, 38, 10, spec);

        // Mitre cross
        g.setColor(collar);
        g.setStroke(new BasicStroke(2.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(50, 33, 50, 47);
        g.drawLine(43, 40, 57, 40);
        drawCollarRing(g, collar, 40, 59.5, 60);
        drawCollarRing(g, collar, 30, 76.5, 70);
    }

    private static void drawQueen(Graphics2D g, Paint fill, Color stroke, Color collar, Color spec, boolean isWhite) {
        Path2D p = new Path2D.Double();
        p.moveTo(24, 83);
        p.lineTo(76, 83);
        p.lineTo(68, 64);
        p.lineTo(83, 33);
        p.lineTo(63, 51);
        p.lineTo(65, 25);
        p.lineTo(50, 47);
        p.lineTo(35, 25);
        p.lineTo(37, 51);
        p.lineTo(17, 33);
        p.lineTo(32, 64);
        p.closePath();

        paint3DShape(g, p, fill, stroke);
        drawSphereHighlight(g, 44, 56, 11, spec);

        double[][] pearls = {{16, 28}, {34, 20}, {50, 18}, {66, 20}, {84, 28}};
        for (double[] c : pearls) {
            Shape orb = new Ellipse2D.Double(c[0] - 4.0, c[1] - 4.0, 8.0, 8.0);
            paint3DShape(g, orb, fill, stroke);
            drawSphereHighlight(g, c[0] - 1.2, c[1] - 1.2, 2.8, spec);
        }
        drawCollarRing(g, collar, 33, 65, 67);
        drawCollarRing(g, collar, 29, 76.5, 71);
    }

    private static void drawKing(Graphics2D g, Paint fill, Color stroke, Color collar, Color spec, boolean isWhite) {
        // Golden/Sculpted 3D Imperial Cross
        Shape vCross = new RoundRectangle2D.Double(46.5, 9.5, 7, 19.5, 2.5, 2.5);
        Shape hCross = new RoundRectangle2D.Double(40.5, 14.5, 19, 6.8, 2.5, 2.5);
        paint3DShape(g, vCross, isWhite ? fill : new Color(0xE5B85B), stroke);
        paint3DShape(g, hCross, isWhite ? fill : new Color(0xE5B85B), stroke);

        Path2D body = new Path2D.Double();
        body.moveTo(24, 83);
        body.lineTo(76, 83);
        body.lineTo(68, 66);
        body.curveTo(81, 52, 81, 33, 65, 31);
        body.curveTo(57, 30, 53, 35, 50, 40);
        body.curveTo(47, 35, 43, 30, 35, 31);
        body.curveTo(19, 33, 19, 52, 32, 66);
        body.closePath();

        paint3DShape(g, body, fill, stroke);
        drawSphereHighlight(g, 41, 46, 12, spec);

        g.setColor(collar);
        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(50, 40, 50, 64);
        drawCollarRing(g, collar, 33, 66.5, 67);
        drawCollarRing(g, collar, 29, 76.5, 71);
    }
}
