package chess.client.ui;

import chess.client.net.RmiRankingClient;
import chess.common.rmi.MatchRecord;
import chess.common.rmi.PlayerStats;
import chess.common.rmi.RankingService;

import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;

/**
 * Leaderboard & Match History modal (960x640) matching Stitch Screen 3, powered by Java RMI (CMP180 Ch. 9).
 */
public class RankingDialog extends JDialog {
    private final String host;
    private final int rmiPort;

    private final StitchTheme.StatusPill statusPill;
    private final DefaultTableModel leaderboardModel;
    private final DefaultTableModel historyModel;
    private final JTable historyTable;
    private List<MatchRecord> loadedMatches = new ArrayList<>();

    public RankingDialog(JFrame owner, String host, int rmiPort) {
        super(owner, "Bảng Xếp Hạng & Lịch Sử Trận Đấu (Java RMI)", true);
        this.host = host;
        this.rmiPort = rmiPort;

        setSize(960, 640);
        setLocationRelativeTo(owner);
        getContentPane().setBackground(StitchTheme.SURFACE);
        setLayout(new BorderLayout(0, 0));

        // Header bar
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setBackground(StitchTheme.SURFACE_LOWEST);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, StitchTheme.OUTLINE_VARIANT),
                BorderFactory.createEmptyBorder(14, 20, 14, 20)
        ));
        JLabel title = new JLabel("Bảng Xếp Hạng & Lịch Sử Trận Đấu");
        title.setFont(StitchTheme.HEADLINE_LG);
        title.setForeground(StitchTheme.ON_SURFACE);

        statusPill = new StitchTheme.StatusPill(
                "Đang kết nối RMI...",
                StitchTheme.SECONDARY_CONTAINER,
                StitchTheme.ON_SECONDARY_CONTAINER,
                StitchTheme.WARNING
        );
        header.add(title, BorderLayout.WEST);
        header.add(statusPill, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        // Main split content: Top Leaderboard + Bottom Recent Matches
        JPanel topCard = StitchTheme.createCard(StitchTheme.SURFACE_LOWEST, 14);
        topCard.setLayout(new BorderLayout(0, 8));
        JLabel lbTitle = new JLabel("Bảng Xếp Hạng Kỳ Thủ (Elo)");
        lbTitle.setFont(StitchTheme.HEADLINE_MD);
        lbTitle.setForeground(StitchTheme.ON_SURFACE);
        topCard.add(lbTitle, BorderLayout.NORTH);

        leaderboardModel = new DefaultTableModel(
                new Object[]{"Hạng", "Người chơi", "Elo", "Thắng", "Hòa", "Thua", "Tỷ lệ thắng"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable leaderboardTable = new JTable(leaderboardModel);
        StitchTheme.styleTable(leaderboardTable);
        topCard.add(StitchTheme.wrapScroll(leaderboardTable), BorderLayout.CENTER);

        JPanel bottomCard = StitchTheme.createCard(StitchTheme.SURFACE_LOWEST, 14);
        bottomCard.setLayout(new BorderLayout(0, 8));
        JPanel histHeader = new JPanel(new BorderLayout());
        histHeader.setOpaque(false);
        JLabel histTitle = new JLabel("Lịch Sử Trận Đấu Gần Đây");
        histTitle.setFont(StitchTheme.HEADLINE_MD);
        histTitle.setForeground(StitchTheme.ON_SURFACE);
        StitchTheme.RoundedButton btnViewPgn = new StitchTheme.RoundedButton("Xem biên bản PGN", StitchTheme.ButtonVariant.OUTLINED);
        btnViewPgn.addActionListener(e -> showSelectedPgn());
        histHeader.add(histTitle, BorderLayout.WEST);
        histHeader.add(btnViewPgn, BorderLayout.EAST);
        bottomCard.add(histHeader, BorderLayout.NORTH);

        historyModel = new DefaultTableModel(
                new Object[]{"Trắng vs Đen", "Kết quả", "Lý do kết thúc", "Số nước", "Thời gian"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        historyTable = new JTable(historyModel);
        StitchTheme.styleTable(historyTable);
        bottomCard.add(StitchTheme.wrapScroll(historyTable), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, topCard, bottomCard);
        split.setResizeWeight(0.50);
        split.setDividerSize(12);
        split.setBorder(BorderFactory.createEmptyBorder(16, 20, 12, 20));
        split.setBackground(StitchTheme.SURFACE);
        add(split, BorderLayout.CENTER);

        // Footer
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(StitchTheme.SURFACE_LOW);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, StitchTheme.OUTLINE_VARIANT),
                BorderFactory.createEmptyBorder(10, 20, 10, 20)
        ));
        JLabel rmiEndpoint = new JLabel("Endpoint: rmi://" + host + ":" + rmiPort + "/" + RankingService.SERVICE_NAME);
        rmiEndpoint.setFont(StitchTheme.MONO_SM);
        rmiEndpoint.setForeground(StitchTheme.ON_SURFACE_VARIANT);

        JPanel btnGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btnGroup.setOpaque(false);
        StitchTheme.RoundedButton btnRefresh = new StitchTheme.RoundedButton("Làm mới", StitchTheme.ButtonVariant.PRIMARY);
        btnRefresh.addActionListener(e -> fetchDataAsync());
        StitchTheme.RoundedButton btnClose = new StitchTheme.RoundedButton("Đóng", StitchTheme.ButtonVariant.OUTLINED);
        btnClose.addActionListener(e -> dispose());
        btnGroup.add(btnRefresh);
        btnGroup.add(btnClose);

        footer.add(rmiEndpoint, BorderLayout.WEST);
        footer.add(btnGroup, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);

        fetchDataAsync();
    }

    private void fetchDataAsync() {
        statusPill.updateStatus("Đang truy vấn RMI...",
                StitchTheme.SECONDARY_CONTAINER, StitchTheme.ON_SECONDARY_CONTAINER, StitchTheme.WARNING);
        new Thread(() -> {
            try {
                RmiRankingClient client = new RmiRankingClient(host, rmiPort);
                List<PlayerStats> stats = client.fetchLeaderboard();
                List<MatchRecord> matches = client.fetchRecentMatches("");
                SwingUtilities.invokeLater(() -> {
                    populate(stats, matches);
                    statusPill.updateStatus("RMI Trực tuyến (" + host + ":" + rmiPort + ")",
                            StitchTheme.SUCCESS_CONTAINER, StitchTheme.PRIMARY, StitchTheme.SUCCESS);
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    statusPill.updateStatus("Lỗi RMI: Không kết nối được",
                            StitchTheme.ERROR_CONTAINER, StitchTheme.ON_ERROR_CONTAINER, StitchTheme.ERROR);
                    JOptionPane.showMessageDialog(this,
                            "Không thể gọi dịch vụ Java RMI tại " + host + ":" + rmiPort + "\n" + ex.getMessage(),
                            "Lỗi Java RMI", JOptionPane.WARNING_MESSAGE);
                });
            }
        }, "RmiRankingFetch").start();
    }

    private void populate(List<PlayerStats> stats, List<MatchRecord> matches) {
        leaderboardModel.setRowCount(0);
        int rank = 1;
        for (PlayerStats p : stats) {
            leaderboardModel.addRow(new Object[]{
                    "#" + rank++,
                    p.getUsername(),
                    p.getElo(),
                    p.getWins(),
                    p.getDraws(),
                    p.getLosses(),
                    String.format("%.1f%%", p.getWinRatePercent())
            });
        }

        loadedMatches = matches;
        historyModel.setRowCount(0);
        for (MatchRecord m : matches) {
            historyModel.addRow(new Object[]{
                    m.getWhitePlayer() + " vs " + m.getBlackPlayer(),
                    m.getResult().getPgnResult(),
                    m.getResult().getDescription(),
                    m.getMoveCount(),
                    m.getPlayedAt()
            });
        }
    }

    private void showSelectedPgn() {
        int row = historyTable.getSelectedRow();
        if (row < 0 || row >= loadedMatches.size()) {
            JOptionPane.showMessageDialog(this, "Vui lòng chọn một trận đấu để xem biên bản PGN.");
            return;
        }
        MatchRecord rec = loadedMatches.get(row);
        JTextArea area = new JTextArea(rec.getPgn() == null || rec.getPgn().isBlank() ? "(Không có biên bản)" : rec.getPgn());
        area.setFont(StitchTheme.MONO_MD);
        area.setEditable(false);
        JScrollPane sp = new JScrollPane(area);
        sp.setPreferredSize(new Dimension(520, 320));
        JOptionPane.showMessageDialog(this, sp, "Biên bản PGN — " + rec.getWhitePlayer() + " vs " + rec.getBlackPlayer(),
                JOptionPane.PLAIN_MESSAGE);
    }
}
