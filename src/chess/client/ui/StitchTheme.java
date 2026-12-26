package chess.client.ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.border.Border;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * 3D Tournament Arena Design System & Animated 60 FPS Swing Controls.
 * Combines deep obsidian-emerald surfaces, 3D beveled controls, specular rim lighting,
 * and smooth hover/press/pulse micro-animations.
 */
public final class StitchTheme {
    // === 3D Arena Surface Hierarchy (Deep Obsidian-Emerald & Brushed Gold) ===
    public static final Color SURFACE = new Color(0x101714);
    public static final Color SURFACE_LOW = new Color(0x16201C);
    public static final Color SURFACE_LOWEST = new Color(0x1C2823);
    public static final Color SURFACE_CONTAINER = new Color(0x23322B);
    public static final Color SURFACE_HIGH = new Color(0x2B3D35);
    public static final Color SURFACE_VARIANT = new Color(0x254838);

    // === Brand & Semantic Accents ===
    public static final Color PRIMARY = new Color(0x1D8F5A);
    public static final Color PRIMARY_TOP = new Color(0x2BB875);
    public static final Color PRIMARY_BEVEL = new Color(0x0E5233);
    public static final Color PRIMARY_HOVER = new Color(0x28A76B);
    public static final Color ON_PRIMARY = new Color(0xFFFFFF);

    public static final Color SECONDARY = new Color(0xD4882A);
    public static final Color SECONDARY_TOP = new Color(0xEEAA48);
    public static final Color SECONDARY_BEVEL = new Color(0x87500E);
    public static final Color SECONDARY_HOVER = new Color(0xE39838);
    public static final Color SECONDARY_CONTAINER = new Color(0x3A2A16);
    public static final Color ON_SECONDARY_CONTAINER = new Color(0xFFD9A0);

    public static final Color GOLD_ACCENT = new Color(0xE5B85B);
    public static final Color SUCCESS = new Color(0x34D399);
    public static final Color SUCCESS_CONTAINER = new Color(0x143829);
    public static final Color WARNING = new Color(0xF59E0B);
    public static final Color ERROR = new Color(0xDC3838);
    public static final Color ERROR_TOP = new Color(0xF05252);
    public static final Color ERROR_BEVEL = new Color(0x881B1B);
    public static final Color ERROR_HOVER = new Color(0xEB4646);
    public static final Color ERROR_CONTAINER = new Color(0x3B181A);
    public static final Color ON_ERROR_CONTAINER = new Color(0xFECACA);

    // === Text & Borders ===
    public static final Color ON_SURFACE = new Color(0xF3EFE6);
    public static final Color ON_SURFACE_VARIANT = new Color(0xA7B8AE);
    public static final Color OUTLINE = new Color(0x526B5D);
    public static final Color OUTLINE_VARIANT = new Color(0x2F4238);

    // === 3D Chessboard Tokens (Maple Ivory & Emerald-Slate + Mahogany Frame) ===
    public static final Color BOARD_LIGHT = new Color(0xEFE3CE);
    public static final Color BOARD_LIGHT_SHADE = new Color(0xE1D1B5);
    public static final Color BOARD_DARK = new Color(0x4E7D63);
    public static final Color BOARD_DARK_SHADE = new Color(0x3E6851);
    public static final Color BOARD_LAST_MOVE = new Color(0xE5C453);
    public static final Color BOARD_CHECK = new Color(0xE53935);
    public static final Color BOARD_SELECTED = new Color(0x48C78E);

    public static final Color WOOD_LIGHT = new Color(0x5C3A21);
    public static final Color WOOD_MID = new Color(0x3D2514);
    public static final Color WOOD_DARK = new Color(0x23140A);
    public static final Color BRASS_TRIM = new Color(0xCFA14A);

    // === Typography ===
    private static final Set<String> AVAILABLE_FONTS = new HashSet<>(
            Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));

    private static final String SERIF_FAMILY = pickFont("Cambria", "Georgia", "Noto Serif", Font.SERIF);
    private static final String SANS_FAMILY = pickFont("Segoe UI", "Be Vietnam Pro", "Tahoma", Font.SANS_SERIF);
    private static final String MONO_FAMILY = pickFont("Consolas", "Fragment Mono", "Courier New", Font.MONOSPACED);

    public static final Font HEADLINE_LG = new Font(SERIF_FAMILY, Font.BOLD, 22);
    public static final Font HEADLINE_MD = new Font(SANS_FAMILY, Font.BOLD, 16);
    public static final Font TITLE_MD = new Font(SANS_FAMILY, Font.BOLD, 14);
    public static final Font BODY_MD = new Font(SANS_FAMILY, Font.PLAIN, 13);
    public static final Font BODY_SM = new Font(SANS_FAMILY, Font.PLAIN, 12);
    public static final Font LABEL_LG = new Font(SANS_FAMILY, Font.BOLD, 13);
    public static final Font LABEL_SM = new Font(SANS_FAMILY, Font.BOLD, 11);
    public static final Font MONO_CLOCK = new Font(MONO_FAMILY, Font.BOLD, 23);
    public static final Font MONO_MD = new Font(MONO_FAMILY, Font.PLAIN, 13);
    public static final Font MONO_SM = new Font(MONO_FAMILY, Font.PLAIN, 12);

    private StitchTheme() {}

    private static String pickFont(String... candidates) {
        for (String name : candidates) {
            if (AVAILABLE_FONTS.contains(name)) return name;
        }
        return Font.SANS_SERIF;
    }

    public static Border hairlineBorder(int padTop, int padLeft, int padBottom, int padRight) {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(OUTLINE_VARIANT, 1),
                BorderFactory.createEmptyBorder(padTop, padLeft, padBottom, padRight)
        );
    }

    /**
     * Creates a 3D elevated panel with soft outer shadow, gradient body, and top specular rim highlight.
     */
    public static JPanel createCard(Color bg, int pad) {
        return new ElevatedCardPanel(bg, pad);
    }

    public static JTextField createTextField(String initial, int columns) {
        JTextField tf = new JTextField(initial, columns);
        tf.setFont(BODY_MD);
        tf.setForeground(ON_SURFACE);
        tf.setBackground(new Color(0x131C18));
        tf.setCaretColor(SUCCESS);
        tf.setSelectionColor(PRIMARY);
        tf.setSelectedTextColor(ON_PRIMARY);
        Border normalBorder = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(OUTLINE_VARIANT, 1),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)
        );
        Border focusBorder = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(PRIMARY_TOP, 1),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)
        );
        tf.setBorder(normalBorder);
        tf.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { tf.setBorder(focusBorder); }
            @Override public void focusLost(FocusEvent e) { tf.setBorder(normalBorder); }
        });
        return tf;
    }

    public static void styleComboBox(JComboBox<?> combo) {
        combo.setFont(BODY_MD);
        combo.setBackground(SURFACE_CONTAINER);
        combo.setForeground(ON_SURFACE);
    }

    public static void styleTable(JTable table) {
        table.setFont(BODY_MD);
        table.setForeground(ON_SURFACE);
        table.setBackground(SURFACE_LOW);
        table.setRowHeight(34);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(OUTLINE_VARIANT);
        table.setSelectionBackground(SURFACE_VARIANT);
        table.setSelectionForeground( Color.WHITE );
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);

        JTableHeader header = table.getTableHeader();
        header.setFont(LABEL_SM);
        header.setForeground(GOLD_ACCENT);
        header.setBackground(SURFACE_CONTAINER);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 34));
        header.setReorderingAllowed(false);
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, OUTLINE));
        header.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, column);
                lbl.setFont(LABEL_SM);
                lbl.setForeground(GOLD_ACCENT);
                lbl.setBackground(SURFACE_CONTAINER);
                lbl.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, OUTLINE),
                        BorderFactory.createEmptyBorder(0, 10, 0, 10)
                ));
                return lbl;
            }
        });

        DefaultTableCellRenderer cellRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(tbl, value, isSelected, false, row, column);
                if (isSelected) {
                    c.setBackground(SURFACE_VARIANT);
                    c.setForeground(Color.WHITE);
                } else {
                    c.setBackground(row % 2 == 0 ? SURFACE_LOW : SURFACE_LOWEST);
                    c.setForeground(ON_SURFACE);
                }
                if (c instanceof JComponent jc) {
                    jc.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
                }
                return c;
            }
        };
        table.setDefaultRenderer(Object.class, cellRenderer);
    }

    public static JScrollPane wrapScroll(Component view) {
        JScrollPane sp = new JScrollPane(view);
        sp.setBorder(BorderFactory.createLineBorder(OUTLINE_VARIANT, 1));
        sp.getViewport().setBackground(SURFACE_LOW);
        sp.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        sp.getHorizontalScrollBar().setUI(new ModernScrollBarUI());
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(8, 0));
        sp.getHorizontalScrollBar().setPreferredSize(new Dimension(0, 8));
        return sp;
    }

    public static Color blend(Color a, Color b, float t) {
        float clamped = Math.max(0f, Math.min(1f, t));
        int r = Math.round(a.getRed() + (b.getRed() - a.getRed()) * clamped);
        int g = Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * clamped);
        int bl = Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * clamped);
        int al = Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * clamped);
        return new Color(r, g, bl, al);
    }

    /**
     * 3D Elevated Card with ambient drop shadow, subtle gradient surface, and specular top rim.
     */
    public static class ElevatedCardPanel extends JPanel {
        private final Color baseColor;

        public ElevatedCardPanel(Color baseColor, int pad) {
            this.baseColor = baseColor;
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(pad + 2, pad + 2, pad + 4, pad + 3));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            int arc = 14;

            // Layered 3D ambient shadow
            g2.setColor(new Color(0, 0, 0, 90));
            g2.fillRoundRect(2, 4, w - 4, h - 5, arc, arc);
            g2.setColor(new Color(0, 0, 0, 45));
            g2.fillRoundRect(1, 2, w - 2, h - 3, arc + 2, arc + 2);

            // Tonal 3D gradient surface
            Color topCol = blend(baseColor, Color.WHITE, 0.05f);
            Color botCol = blend(baseColor, Color.BLACK, 0.14f);
            g2.setPaint(new GradientPaint(0, 0, topCol, 0, h - 4, botCol));
            g2.fillRoundRect(1, 1, w - 4, h - 5, arc, arc);

            // Top specular highlight rim (3D light from above)
            g2.setColor(new Color(255, 255, 255, 26));
            g2.drawRoundRect(2, 2, w - 6, h - 7, arc - 1, arc - 1);

            // Crisp outer border
            g2.setColor(OUTLINE_VARIANT);
            g2.drawRoundRect(1, 1, w - 4, h - 5, arc, arc);

            g2.dispose();
        }
    }

    public enum ButtonVariant { PRIMARY, SECONDARY, DANGER, OUTLINED }

    /**
     * 3D Physical Tactile Button with 60 FPS hover glow, raised bottom bevel, press depression, and click ripple.
     */
    public static final class RoundedButton extends JButton {
        private final ButtonVariant variant;
        private boolean hovered = false;
        private boolean pressed = false;
        private float hoverAnim = 0f;
        private float rippleProgress = 1f;
        private int rippleX = 0;
        private int rippleY = 0;
        private final Timer animTimer;

        public RoundedButton(String text, ButtonVariant variant) {
            super(text);
            this.variant = variant;
            setFont(LABEL_LG);
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(9, 16, 11, 16));

            animTimer = new Timer(16, e -> {
                boolean active = false;
                float target = (hovered && isEnabled()) ? 1f : 0f;
                if (Math.abs(hoverAnim - target) > 0.02f) {
                    hoverAnim += (target - hoverAnim) * 0.25f;
                    active = true;
                } else {
                    hoverAnim = target;
                }
                if (rippleProgress < 1f) {
                    rippleProgress = Math.min(1f, rippleProgress + 0.07f);
                    active = true;
                }
                repaint();
                if (!active) ((Timer) e.getSource()).stop();
            });

            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    if (!animTimer.isRunning()) animTimer.start();
                }
                @Override public void mouseExited(MouseEvent e) {
                    hovered = false;
                    pressed = false;
                    if (!animTimer.isRunning()) animTimer.start();
                }
                @Override public void mousePressed(MouseEvent e) {
                    if (!isEnabled()) return;
                    pressed = true;
                    rippleX = e.getX();
                    rippleY = e.getY();
                    rippleProgress = 0f;
                    if (!animTimer.isRunning()) animTimer.start();
                    repaint();
                }
                @Override public void mouseReleased(MouseEvent e) {
                    pressed = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            int arc = 9;
            int bevelH = 3;
            int yOffset = (pressed && isEnabled()) ? 2 : 0;

            Color topColor;
            Color botColor;
            Color bevelColor;
            Color fg;
            Color glowColor = null;

            if (!isEnabled()) {
                topColor = new Color(0x222D28);
                botColor = new Color(0x1B2420);
                bevelColor = new Color(0x111714);
                fg = new Color(0x5F7067);
            } else {
                switch (variant) {
                    case PRIMARY -> {
                        topColor = blend(PRIMARY_TOP, new Color(0x45D490), hoverAnim * 0.45f);
                        botColor = blend(PRIMARY, PRIMARY_HOVER, hoverAnim);
                        bevelColor = PRIMARY_BEVEL;
                        fg = ON_PRIMARY;
                        glowColor = new Color(0x2BB875);
                    }
                    case SECONDARY -> {
                        topColor = blend(SECONDARY_TOP, new Color(0xFFC168), hoverAnim * 0.45f);
                        botColor = blend(SECONDARY, SECONDARY_HOVER, hoverAnim);
                        bevelColor = SECONDARY_BEVEL;
                        fg = ON_PRIMARY;
                        glowColor = new Color(0xEEAA48);
                    }
                    case DANGER -> {
                        topColor = blend(ERROR_TOP, new Color(0xFF7070), hoverAnim * 0.4f);
                        botColor = blend(StitchTheme.ERROR, ERROR_HOVER, hoverAnim);
                        bevelColor = ERROR_BEVEL;
                        fg = ON_PRIMARY;
                        glowColor = new Color(0xF05252);
                    }
                    default -> {
                        topColor = blend(SURFACE_CONTAINER, SURFACE_HIGH, hoverAnim);
                        botColor = blend(SURFACE_LOWEST, SURFACE_CONTAINER, hoverAnim);
                        bevelColor = new Color(0x0E1411);
                        fg = blend(ON_SURFACE, Color.WHITE, hoverAnim);
                        glowColor = GOLD_ACCENT;
                    }
                }
            }

            // Soft hover aura
            if (glowColor != null && hoverAnim > 0.02f && isEnabled()) {
                g2.setColor(new Color(glowColor.getRed(), glowColor.getGreen(), glowColor.getBlue(),
                        Math.round(52 * hoverAnim)));
                g2.fillRoundRect(0, yOffset, w, h - yOffset, arc + 4, arc + 4);
            }

            // 3D Physical bottom bevel
            g2.setColor(bevelColor);
            g2.fillRoundRect(1, 1 + bevelH, w - 2, h - 2 - bevelH, arc, arc);

            // Main 3D glossy cap
            int capH = h - 2 - bevelH;
            g2.setPaint(new GradientPaint(0, 1 + yOffset, topColor, 0, 1 + yOffset + capH, botColor));
            g2.fillRoundRect(1, 1 + yOffset, w - 2, capH, arc, arc);

            // Expanding click ripple clipped inside button cap
            if (rippleProgress < 1f) {
                Shape oldClip = g2.getClip();
                g2.clipRect(1, 1 + yOffset, w - 2, capH);
                float maxR = Math.max(w, h) * 1.15f;
                int r = Math.round(maxR * rippleProgress);
                int alpha = Math.round(75 * (1f - rippleProgress));
                g2.setColor(new Color(255, 255, 255, alpha));
                g2.fillOval(rippleX - r, rippleY - r, r * 2, r * 2);
                g2.setClip(oldClip);
            }

            // Top specular highlight edge
            g2.setColor(new Color(255, 255, 255, isEnabled() ? 45 : 12));
            g2.drawRoundRect(2, 2 + yOffset, w - 4, capH - 2, arc - 1, arc - 1);

            if (variant == ButtonVariant.OUTLINED) {
                g2.setColor(blend(OUTLINE_VARIANT, OUTLINE, hoverAnim));
                g2.drawRoundRect(1, 1 + yOffset, w - 2, capH, arc, arc);
            }

            g2.translate(0, yOffset - 1);
            setForeground(fg);
            super.paintComponent(g2);
            g2.dispose();
        }
    }

    /**
     * Animated Status Pill with glowing live radar pulse dot.
     */
    public static final class StatusPill extends JLabel {
        private Color pillBg;
        private Color pillFg;
        private Color dotColor;
        private float phase = 0f;

        public StatusPill(String text, Color bg, Color fg, Color dot) {
            super(text, SwingConstants.CENTER);
            this.pillBg = bg;
            this.pillFg = fg;
            this.dotColor = dot;
            setFont(LABEL_SM);
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(6, 24, 6, 14));

            Timer pulseTimer = new Timer(50, e -> {
                if (!isShowing()) return;
                phase += 0.16f;
                if (phase > Math.PI * 2) phase -= (float) (Math.PI * 2);
                repaint();
            });
            pulseTimer.start();
        }

        public void updateStatus(String text, Color bg, Color fg, Color dot) {
            setText(text);
            this.pillBg = bg;
            this.pillFg = fg;
            this.dotColor = dot;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            int arc = h;

            g2.setColor(pillBg);
            g2.fillRoundRect(0, 0, w - 1, h - 1, arc, arc);
            g2.setColor(new Color(255, 255, 255, 25));
            g2.drawRoundRect(0, 0, w - 1, h - 1, arc, arc);

            // Pulsing halo ring around status dot
            float pulse = (float) (0.5 + 0.5 * Math.sin(phase));
            int cx = 13;
            int cy = h / 2;
            int haloR = Math.round(4 + 4 * pulse);
            g2.setColor(new Color(dotColor.getRed(), dotColor.getGreen(), dotColor.getBlue(),
                    Math.round(95 * (1f - pulse * 0.6f))));
            g2.fillOval(cx - haloR, cy - haloR, haloR * 2, haloR * 2);

            g2.setColor(dotColor);
            g2.fillOval(cx - 4, cy - 4, 8, 8);
            g2.setColor(new Color(255, 255, 255, 160));
            g2.fillOval(cx - 2, cy - 2, 3, 3);

            g2.dispose();
            setForeground(pillFg);
            super.paintComponent(g);
        }
    }

    private static final class ModernScrollBarUI extends BasicScrollBarUI {
        @Override
        protected void configureScrollBarColors() {
            this.thumbColor = OUTLINE;
            this.trackColor = SURFACE_LOW;
        }

        @Override
        protected JButton createDecreaseButton(int orientation) { return zeroButton(); }
        @Override
        protected JButton createIncreaseButton(int orientation) { return zeroButton(); }

        private static JButton zeroButton() {
            JButton b = new JButton();
            b.setPreferredSize(new Dimension(0, 0));
            return b;
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(OUTLINE);
            g2.fillRoundRect(r.x + 1, r.y + 1, Math.max(4, r.width - 2), Math.max(4, r.height - 2), 6, 6);
            g2.dispose();
        }
    }
}
