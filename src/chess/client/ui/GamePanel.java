package chess.client.ui;

import chess.common.chess.ChessEngine;
import chess.common.chess.GameStateSnapshot;
import chess.common.chess.Move;
import chess.common.chess.Piece;
import chess.common.chess.PieceColor;
import chess.common.protocol.ChatMessage;
import chess.common.util.NetworkUtils;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Consumer;

/**
 * Active Game screen (1280x800) matching Stitch Screen 2 ("Bàn Cờ Trực Tuyến"):
 * chessboard + player strips & digital clocks + move history (PGN export) + live chat + match controls.
 */
public class GamePanel extends JPanel {
    private final BoardPanel boardPanel = new BoardPanel();

    private final JLabel lblOppName = new JLabel("Đối thủ");
    private final JLabel lblOppBadge = new JLabel("Quân Đen");
    private final JLabel lblOppCaptured = new JLabel(" ");
    private final JLabel lblOppClock = new JLabel("10:00", SwingConstants.CENTER);
    private final JPanel oppClockBox = new JPanel(new BorderLayout());

    private final JLabel lblSelfName = new JLabel("Bạn");
    private final JLabel lblSelfBadge = new JLabel("Quân Trắng");
    private final JLabel lblSelfCaptured = new JLabel(" ");
    private final JLabel lblSelfClock = new JLabel("10:00", SwingConstants.CENTER);
    private final JPanel selfClockBox = new JPanel(new BorderLayout());

    private final JLabel lblTurnBanner = new JLabel("Đang chờ bắt đầu...");
    private final DefaultTableModel moveTableModel;
    private final JTable moveTable;
    private final JTextArea chatArea = new JTextArea();
    private final JTextField txtChatInput = StitchTheme.createTextField("", 16);

    private final StitchTheme.RoundedButton btnOfferDraw = new StitchTheme.RoundedButton("Xin hòa", StitchTheme.ButtonVariant.OUTLINED);
    private final StitchTheme.RoundedButton btnResign = new StitchTheme.RoundedButton("Đầu hàng", StitchTheme.ButtonVariant.DANGER);
    private final StitchTheme.RoundedButton btnLeave = new StitchTheme.RoundedButton("Rời phòng", StitchTheme.ButtonVariant.OUTLINED);

    private PieceColor myColor = PieceColor.WHITE;
    private GameStateSnapshot currentSnapshot;

    public GamePanel(Consumer<Move> onMove, Consumer<String> onChat,
                     Runnable onOfferDraw, Runnable onResign, Runnable onLeave) {
        setBackground(StitchTheme.SURFACE);
        setLayout(new BorderLayout(18, 0));
        setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));

        boardPanel.setOnMoveSelected(onMove);

        // Left/Center focal area: Opponent strip + Board + Self strip
        JPanel boardColumn = new JPanel(new BorderLayout(0, 10));
        boardColumn.setOpaque(false);

        JPanel oppStrip = buildPlayerStrip(lblOppName, lblOppBadge, lblOppCaptured, oppClockBox, lblOppClock);
        JPanel selfStrip = buildPlayerStrip(lblSelfName, lblSelfBadge, lblSelfCaptured, selfClockBox, lblSelfClock);

        JPanel boardCard = StitchTheme.createCard(StitchTheme.SURFACE_LOWEST, 10);
        boardCard.setLayout(new BorderLayout());
        boardCard.add(boardPanel, BorderLayout.CENTER);

        boardColumn.add(oppStrip, BorderLayout.NORTH);
        boardColumn.add(boardCard, BorderLayout.CENTER);
        boardColumn.add(selfStrip, BorderLayout.SOUTH);

        add(boardColumn, BorderLayout.CENTER);

        // Right sidebar (360px): Status + Move History + Live Chat + Match Controls
        JPanel sidebar = new JPanel(new BorderLayout(0, 12));
        sidebar.setOpaque(false);
        sidebar.setPreferredSize(new Dimension(360, 0));

        // Turn & status card
        JPanel statusCard = StitchTheme.createCard(StitchTheme.SURFACE_LOWEST, 12);
        statusCard.setLayout(new BorderLayout());
        lblTurnBanner.setFont(StitchTheme.TITLE_MD);
        lblTurnBanner.setForeground(StitchTheme.PRIMARY);
        statusCard.add(lblTurnBanner, BorderLayout.CENTER);
        sidebar.add(statusCard, BorderLayout.NORTH);

        // Middle vertical split: Move History + Chat
        JPanel midStack = new JPanel(new GridLayout(2, 1, 0, 12));
        midStack.setOpaque(false);

        // Move History Card
        JPanel historyCard = StitchTheme.createCard(StitchTheme.SURFACE_LOWEST, 12);
        historyCard.setLayout(new BorderLayout(0, 8));
        JPanel histTop = new JPanel(new BorderLayout());
        histTop.setOpaque(false);
        JLabel histLabel = new JLabel("Lịch Sử Nước Đi");
        histLabel.setFont(StitchTheme.TITLE_MD);
        histLabel.setForeground(StitchTheme.ON_SURFACE);
        StitchTheme.RoundedButton btnSavePgn = new StitchTheme.RoundedButton("Lưu biên bản (.pgn)", StitchTheme.ButtonVariant.OUTLINED);
        btnSavePgn.setFont(StitchTheme.LABEL_SM);
        btnSavePgn.addActionListener(e -> exportPgnToFile());
        histTop.add(histLabel, BorderLayout.WEST);
        histTop.add(btnSavePgn, BorderLayout.EAST);

        moveTableModel = new DefaultTableModel(new Object[]{"#", "Trắng", "Đen"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        moveTable = new JTable(moveTableModel);
        StitchTheme.styleTable(moveTable);
        moveTable.setFont(StitchTheme.MONO_MD);
        moveTable.setRowHeight(26);
        moveTable.getColumnModel().getColumn(0).setMaxWidth(44);

        historyCard.add(histTop, BorderLayout.NORTH);
        historyCard.add(StitchTheme.wrapScroll(moveTable), BorderLayout.CENTER);

        // Live Chat Card
        JPanel chatCard = StitchTheme.createCard(StitchTheme.SURFACE_LOWEST, 12);
        chatCard.setLayout(new BorderLayout(0, 8));
        JLabel chatLabel = new JLabel("Trò Chuyện Trong Trận");
        chatLabel.setFont(StitchTheme.TITLE_MD);
        chatLabel.setForeground(StitchTheme.ON_SURFACE);

        chatArea.setEditable(false);
        chatArea.setLineWrap(true);
        chatArea.setWrapStyleWord(true);
        chatArea.setFont(StitchTheme.BODY_MD);
        chatArea.setBackground(StitchTheme.SURFACE);
        chatArea.setForeground(StitchTheme.ON_SURFACE);
        chatArea.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanel chatInputRow = new JPanel(new BorderLayout(8, 0));
        chatInputRow.setOpaque(false);
        StitchTheme.RoundedButton btnSend = new StitchTheme.RoundedButton("Gửi", StitchTheme.ButtonVariant.PRIMARY);
        Runnable sendAction = () -> {
            String msg = txtChatInput.getText().trim();
            if (!msg.isEmpty()) {
                onChat.accept(msg);
                txtChatInput.setText("");
            }
        };
        btnSend.addActionListener(e -> sendAction.run());
        txtChatInput.addActionListener(e -> sendAction.run());
        chatInputRow.add(txtChatInput, BorderLayout.CENTER);
        chatInputRow.add(btnSend, BorderLayout.EAST);

        chatCard.add(chatLabel, BorderLayout.NORTH);
        chatCard.add(StitchTheme.wrapScroll(chatArea), BorderLayout.CENTER);
        chatCard.add(chatInputRow, BorderLayout.SOUTH);

        midStack.add(historyCard);
        midStack.add(chatCard);
        sidebar.add(midStack, BorderLayout.CENTER);

        // Match Controls Bar
        JPanel controlsCard = StitchTheme.createCard(StitchTheme.SURFACE_LOW, 10);
        controlsCard.setLayout(new GridLayout(1, 3, 8, 0));
        btnOfferDraw.addActionListener(e -> onOfferDraw.run());
        btnResign.addActionListener(e -> {
            int ok = JOptionPane.showConfirmDialog(this, "Bạn chắc chắn muốn đầu hàng ván này?",
                    "Xác nhận đầu hàng", JOptionPane.YES_NO_OPTION);
            if (ok == JOptionPane.YES_OPTION) onResign.run();
        });
        btnLeave.addActionListener(e -> onLeave.run());
        controlsCard.add(btnOfferDraw);
        controlsCard.add(btnResign);
        controlsCard.add(btnLeave);
        sidebar.add(controlsCard, BorderLayout.SOUTH);

        add(sidebar, BorderLayout.EAST);
    }

    private JPanel buildPlayerStrip(JLabel nameLbl, JLabel badgeLbl, JLabel capturedLbl,
                                    JPanel clockBox, JLabel clockLbl) {
        JPanel strip = StitchTheme.createCard(StitchTheme.SURFACE_LOWEST, 10);
        strip.setLayout(new BorderLayout(12, 0));

        JPanel info = new JPanel();
        info.setOpaque(false);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));

        JPanel topRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        topRow.setOpaque(false);
        nameLbl.setFont(StitchTheme.HEADLINE_MD);
        nameLbl.setForeground(StitchTheme.ON_SURFACE);
        badgeLbl.setFont(StitchTheme.LABEL_SM);
        badgeLbl.setOpaque(true);
        badgeLbl.setBackground(StitchTheme.SURFACE_CONTAINER);
        badgeLbl.setForeground(StitchTheme.ON_SURFACE_VARIANT);
        badgeLbl.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        topRow.add(nameLbl);
        topRow.add(badgeLbl);

        capturedLbl.setFont(new Font("Segoe UI Symbol", Font.PLAIN, 15));
        capturedLbl.setForeground(StitchTheme.ON_SURFACE_VARIANT);
        capturedLbl.setBorder(BorderFactory.createEmptyBorder(2, 8, 0, 0));

        info.add(topRow);
        info.add(Box.createVerticalStrut(2));
        info.add(capturedLbl);

        clockLbl.setFont(StitchTheme.MONO_CLOCK);
        clockLbl.setForeground(StitchTheme.ON_SURFACE);
        clockBox.setPreferredSize(new Dimension(112, 42));
        clockBox.setBackground(StitchTheme.SURFACE_LOW);
        clockBox.setBorder(BorderFactory.createLineBorder(StitchTheme.OUTLINE_VARIANT, 1));
        clockBox.add(clockLbl, BorderLayout.CENTER);

        strip.add(info, BorderLayout.CENTER);
        strip.add(clockBox, BorderLayout.EAST);
        return strip;
    }

    public void startNewMatch(PieceColor assignedColor, GameStateSnapshot initial) {
        this.myColor = assignedColor;
        chatArea.setText("");
        appendSystemMessage("Trận đấu bắt đầu! Bạn cầm " + assignedColor.vietnameseName() + ".");
        btnOfferDraw.setEnabled(true);
        btnResign.setEnabled(true);
        updateGameState(initial);
    }

    public void updateGameState(GameStateSnapshot snap) {
        this.currentSnapshot = snap;
        boardPanel.updateState(snap, myColor);

        boolean iAmWhite = (myColor == PieceColor.WHITE);
        lblSelfName.setText(iAmWhite ? snap.getWhitePlayer() : snap.getBlackPlayer());
        lblOppName.setText(iAmWhite ? snap.getBlackPlayer() : snap.getWhitePlayer());
        lblSelfBadge.setText(iAmWhite ? "Quân Trắng (Bạn)" : "Quân Đen (Bạn)");
        lblOppBadge.setText(iAmWhite ? "Quân Đen" : "Quân Trắng");

        lblSelfCaptured.setText(formatCaptured(iAmWhite ? snap.getCapturedByWhite() : snap.getCapturedByBlack()));
        lblOppCaptured.setText(formatCaptured(iAmWhite ? snap.getCapturedByBlack() : snap.getCapturedByWhite()));

        updateClocks(snap.getWhiteTimeMs(), snap.getBlackTimeMs());
        updateMoveTable(snap.getMoveNotations());

        if (snap.getResult().isGameOver()) {
            lblTurnBanner.setText("Kết thúc: " + snap.getResult().getDescription());
            lblTurnBanner.setForeground(StitchTheme.SECONDARY);
            btnOfferDraw.setEnabled(false);
            btnResign.setEnabled(false);
            highlightActiveClock(null);
        } else {
            boolean myTurn = snap.getCurrentTurn() == myColor;
            String turnText = myTurn ? "Đến lượt của bạn (" + myColor.vietnameseName() + ")"
                    : "Đang chờ đối thủ (" + snap.getCurrentTurn().vietnameseName() + ")...";
            if (snap.isInCheck()) {
                turnText += " — CHIẾU TƯỚNG!";
                lblTurnBanner.setForeground(StitchTheme.ERROR);
            } else {
                lblTurnBanner.setForeground(myTurn ? StitchTheme.PRIMARY : StitchTheme.ON_SURFACE_VARIANT);
            }
            lblTurnBanner.setText(turnText);
            highlightActiveClock(snap.getCurrentTurn());
        }
    }

    public void updateClocks(long whiteMs, long blackMs) {
        boolean iAmWhite = (myColor == PieceColor.WHITE);
        lblSelfClock.setText(NetworkUtils.formatClock(iAmWhite ? whiteMs : blackMs));
        lblOppClock.setText(NetworkUtils.formatClock(iAmWhite ? blackMs : whiteMs));
    }

    private void highlightActiveClock(PieceColor activeTurn) {
        boolean selfActive = (activeTurn == myColor);
        boolean oppActive = (activeTurn != null && activeTurn != myColor);
        styleClockBox(selfClockBox, lblSelfClock, selfActive);
        styleClockBox(oppClockBox, lblOppClock, oppActive);
    }

    private void styleClockBox(JPanel box, JLabel label, boolean active) {
        if (active) {
            box.setBackground(StitchTheme.PRIMARY);
            box.setBorder(BorderFactory.createLineBorder(StitchTheme.PRIMARY, 2));
            label.setForeground(StitchTheme.ON_PRIMARY);
        } else {
            box.setBackground(StitchTheme.SURFACE_LOW);
            box.setBorder(BorderFactory.createLineBorder(StitchTheme.OUTLINE_VARIANT, 1));
            label.setForeground(StitchTheme.ON_SURFACE);
        }
    }

    private void updateMoveTable(List<String> notations) {
        moveTableModel.setRowCount(0);
        for (int i = 0; i < notations.size(); i += 2) {
            String whiteMove = notations.get(i);
            String blackMove = (i + 1 < notations.size()) ? notations.get(i + 1) : "";
            moveTableModel.addRow(new Object[]{(i / 2) + 1, whiteMove, blackMove});
        }
        if (moveTable.getRowCount() > 0) {
            moveTable.scrollRectToVisible(moveTable.getCellRect(moveTable.getRowCount() - 1, 0, true));
        }
    }

    public void appendChat(ChatMessage msg) {
        chatArea.append("[" + msg.getTimestamp() + "] " + msg.getSender() + ": " + msg.getText() + "\n");
        chatArea.setCaretPosition(chatArea.getDocument().getLength());
    }

    public void appendSystemMessage(String text) {
        chatArea.append("• " + text + "\n");
        chatArea.setCaretPosition(chatArea.getDocument().getLength());
    }

    private static String formatCaptured(List<Piece> pieces) {
        if (pieces == null || pieces.isEmpty()) return " ";
        StringBuilder sb = new StringBuilder();
        for (Piece p : pieces) {
            sb.append(p.getUnicodeSymbol()).append(' ');
        }
        return sb.toString();
    }

    /**
     * Exports current match notation to a local .pgn file using BufferedWriter (CMP180 Ch. 2).
     */
    private void exportPgnToFile() {
        if (currentSnapshot == null) return;
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("van_co_" + currentSnapshot.getRoomId() + ".pgn"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = chooser.getSelectedFile();
        ChessEngine engine = ChessEngine.fromSnapshot(currentSnapshot);
        String pgn = engine.toPgn(currentSnapshot.getWhitePlayer(), currentSnapshot.getBlackPlayer());
        try (BufferedWriter bw = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {
            bw.write(pgn);
            bw.flush();
            JOptionPane.showMessageDialog(this, "Đã lưu biên bản vào:\n" + file.getAbsolutePath(),
                    "Lưu biên bản thành công", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Không thể lưu file: " + ex.getMessage(),
                    "Lỗi ghi file", JOptionPane.ERROR_MESSAGE);
        }
    }
}
