package chess.client.ui;

import chess.client.net.DiscoveredServer;
import chess.common.protocol.RoomInfo;
import chess.common.util.NetworkUtils;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Lobby & Connection screen (1280x800) matching Stitch Screen 1 ("Sảnh Chờ & Kết Nối"):
 * Left column: LAN UDP Multicast servers + Manual TCP connection.
 * Right column: Open Rooms table + Create / Join / Quick Match / Refresh.
 */
public class LobbyPanel extends JPanel {
    public interface ConnectHandler {
        void onConnect(String host, int tcpPort, int rmiPort);
    }

    private final DefaultTableModel lanModel;
    private final JTable lanTable;
    private List<DiscoveredServer> lanServers = new ArrayList<>();

    private final JTextField txtHost = StitchTheme.createTextField("127.0.0.1", 12);
    private final JTextField txtTcpPort = StitchTheme.createTextField(String.valueOf(NetworkUtils.DEFAULT_TCP_PORT), 6);
    private final JTextField txtRmiPort = StitchTheme.createTextField(String.valueOf(NetworkUtils.DEFAULT_RMI_PORT), 6);
    private final StitchTheme.RoundedButton btnConnect = new StitchTheme.RoundedButton("Kết nối", StitchTheme.ButtonVariant.PRIMARY);
    private final StitchTheme.RoundedButton btnDisconnect = new StitchTheme.RoundedButton("Ngắt kết nối", StitchTheme.ButtonVariant.OUTLINED);

    private final DefaultTableModel roomsModel;
    private final JTable roomsTable;
    private List<RoomInfo> openRooms = new ArrayList<>();

    private final JComboBox<String> cmbMinutes = new JComboBox<>(new String[]{"5 phút", "10 phút", "15 phút", "30 phút"});
    private final StitchTheme.RoundedButton btnCreateRoom = new StitchTheme.RoundedButton("Tạo phòng mới", StitchTheme.ButtonVariant.PRIMARY);
    private final StitchTheme.RoundedButton btnJoinRoom = new StitchTheme.RoundedButton("Vào phòng", StitchTheme.ButtonVariant.PRIMARY);
    private final StitchTheme.RoundedButton btnQuickMatch = new StitchTheme.RoundedButton("Ghép trận nhanh", StitchTheme.ButtonVariant.SECONDARY);
    private final StitchTheme.RoundedButton btnRefreshRooms = new StitchTheme.RoundedButton("Làm mới", StitchTheme.ButtonVariant.OUTLINED);

    private final JPanel waitingBanner;
    private final JLabel lblWaitingText = new JLabel("Đang chờ đối thủ...");

    public LobbyPanel(ConnectHandler onConnect, Runnable onDisconnect,
                      Consumer<Integer> onCreateRoom, Consumer<String> onJoinRoom,
                      Consumer<Integer> onQuickMatch, Runnable onRefreshRooms,
                      Runnable onCancelWaitingRoom) {
        setBackground(StitchTheme.SURFACE);
        setLayout(new BorderLayout(18, 0));
        setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));

        // === LEFT COLUMN (430px): LAN Multicast + Manual TCP ===
        JPanel leftCol = new JPanel(new BorderLayout(0, 14));
        leftCol.setOpaque(false);
        leftCol.setPreferredSize(new Dimension(430, 0));

        // Multicast LAN Servers card
        JPanel lanCard = StitchTheme.createCard(StitchTheme.SURFACE_LOWEST, 14);
        lanCard.setLayout(new BorderLayout(0, 10));

        JPanel lanHead = new JPanel();
        lanHead.setOpaque(false);
        lanHead.setLayout(new BoxLayout(lanHead, BoxLayout.Y_AXIS));
        JLabel lanTitle = new JLabel("Máy chủ LAN — UDP Multicast");
        lanTitle.setFont(StitchTheme.HEADLINE_MD);
        lanTitle.setForeground(StitchTheme.ON_SURFACE);
        JLabel lanSub = new JLabel("Nhóm Multicast " + NetworkUtils.MULTICAST_GROUP + ":" + NetworkUtils.MULTICAST_PORT);
        lanSub.setFont(StitchTheme.MONO_SM);
        lanSub.setForeground(StitchTheme.ON_SURFACE_VARIANT);
        lanHead.add(lanTitle);
        lanHead.add(Box.createVerticalStrut(3));
        lanHead.add(lanSub);

        lanModel = new DefaultTableModel(new Object[]{"Máy chủ", "IP:TCP", "Phòng", "Online"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        lanTable = new JTable(lanModel);
        StitchTheme.styleTable(lanTable);
        lanTable.getColumnModel().getColumn(0).setPreferredWidth(145);
        lanTable.getColumnModel().getColumn(1).setPreferredWidth(135);
        lanTable.getColumnModel().getColumn(2).setPreferredWidth(54);
        lanTable.getColumnModel().getColumn(3).setPreferredWidth(54);

        StitchTheme.RoundedButton btnConnectLan = new StitchTheme.RoundedButton("Kết nối máy chủ LAN đã chọn", StitchTheme.ButtonVariant.PRIMARY);
        Runnable connectSelectedLan = () -> {
            if (lanServers.isEmpty()) return;
            int row = lanTable.getSelectedRow();
            if (row < 0 || row >= lanServers.size()) row = 0;
            DiscoveredServer ds = lanServers.get(row);
            txtHost.setText(ds.getIpAddress());
            txtTcpPort.setText(String.valueOf(ds.getTcpPort()));
            txtRmiPort.setText(String.valueOf(ds.getRmiPort()));
            onConnect.onConnect(ds.getIpAddress(), ds.getTcpPort(), ds.getRmiPort());
        };
        btnConnectLan.addActionListener(e -> connectSelectedLan.run());

        lanTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && txtHost.isEnabled()) {
                int row = lanTable.getSelectedRow();
                if (row >= 0 && row < lanServers.size()) {
                    DiscoveredServer ds = lanServers.get(row);
                    txtHost.setText(ds.getIpAddress());
                    txtTcpPort.setText(String.valueOf(ds.getTcpPort()));
                    txtRmiPort.setText(String.valueOf(ds.getRmiPort()));
                }
            }
        });
        lanTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && btnConnect.isEnabled()) {
                    connectSelectedLan.run();
                }
            }
        });

        lanCard.add(lanHead, BorderLayout.NORTH);
        lanCard.add(StitchTheme.wrapScroll(lanTable), BorderLayout.CENTER);
        lanCard.add(btnConnectLan, BorderLayout.SOUTH);

        // Manual TCP Connection card
        JPanel manualCard = StitchTheme.createCard(StitchTheme.SURFACE_LOW, 14);
        manualCard.setLayout(new BorderLayout(0, 10));
        JLabel manTitle = new JLabel("Kết nối thủ công (TCP / RMI)");
        manTitle.setFont(StitchTheme.TITLE_MD);
        manTitle.setForeground(StitchTheme.ON_SURFACE);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(4, 0, 4, 8);
        gc.fill = GridBagConstraints.HORIZONTAL;

        addFormRow(form, gc, 0, "IP / Hostname:", txtHost);
        addFormRow(form, gc, 1, "Cổng TCP:", txtTcpPort);
        addFormRow(form, gc, 2, "Cổng RMI:", txtRmiPort);

        JPanel connBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        connBtns.setOpaque(false);
        btnConnect.addActionListener(e -> {
            String host = txtHost.getText().trim();
            int tcp = parsePort(txtTcpPort.getText().trim(), NetworkUtils.DEFAULT_TCP_PORT);
            int rmi = parsePort(txtRmiPort.getText().trim(), NetworkUtils.DEFAULT_RMI_PORT);
            onConnect.onConnect(host, tcp, rmi);
        });
        btnDisconnect.addActionListener(e -> onDisconnect.run());
        btnDisconnect.setEnabled(false);
        connBtns.add(btnDisconnect);
        connBtns.add(btnConnect);

        manualCard.add(manTitle, BorderLayout.NORTH);
        manualCard.add(form, BorderLayout.CENTER);
        manualCard.add(connBtns, BorderLayout.SOUTH);

        leftCol.add(lanCard, BorderLayout.CENTER);
        leftCol.add(manualCard, BorderLayout.SOUTH);
        add(leftCol, BorderLayout.WEST);

        // === RIGHT MAIN AREA: Open Chess Rooms ===
        JPanel rightCard = StitchTheme.createCard(StitchTheme.SURFACE_LOWEST, 16);
        rightCard.setLayout(new BorderLayout(0, 12));

        JPanel rightHeader = new JPanel(new BorderLayout(10, 0));
        rightHeader.setOpaque(false);
        JLabel roomsTitle = new JLabel("Phòng Chờ Đang Mở");
        roomsTitle.setFont(StitchTheme.HEADLINE_MD);
        roomsTitle.setForeground(StitchTheme.ON_SURFACE);

        JPanel rightTools = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightTools.setOpaque(false);
        JLabel lblTime = new JLabel("Thời gian:");
        lblTime.setFont(StitchTheme.BODY_SM);
        lblTime.setForeground(StitchTheme.ON_SURFACE_VARIANT);
        cmbMinutes.setFont(StitchTheme.BODY_MD);
        cmbMinutes.setSelectedIndex(1); // 10 minutes default
        btnRefreshRooms.addActionListener(e -> onRefreshRooms.run());
        rightTools.add(lblTime);
        rightTools.add(cmbMinutes);
        rightTools.add(btnRefreshRooms);

        rightHeader.add(roomsTitle, BorderLayout.WEST);
        rightHeader.add(rightTools, BorderLayout.EAST);

        // Waiting room banner (shown only when user is hosting a waiting room)
        waitingBanner = new JPanel(new BorderLayout(10, 0));
        waitingBanner.setBackground(StitchTheme.SECONDARY_CONTAINER);
        waitingBanner.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StitchTheme.SECONDARY, 1),
                BorderFactory.createEmptyBorder(10, 14, 10, 14)
        ));
        lblWaitingText.setFont(StitchTheme.LABEL_LG);
        lblWaitingText.setForeground(StitchTheme.ON_SECONDARY_CONTAINER);
        StitchTheme.RoundedButton btnCancelWait = new StitchTheme.RoundedButton("Hủy phòng", StitchTheme.ButtonVariant.OUTLINED);
        btnCancelWait.addActionListener(e -> onCancelWaitingRoom.run());
        waitingBanner.add(lblWaitingText, BorderLayout.CENTER);
        waitingBanner.add(btnCancelWait, BorderLayout.EAST);
        waitingBanner.setVisible(false);

        JPanel topWrapper = new JPanel(new BorderLayout(0, 10));
        topWrapper.setOpaque(false);
        topWrapper.add(rightHeader, BorderLayout.NORTH);
        topWrapper.add(waitingBanner, BorderLayout.SOUTH);

        roomsModel = new DefaultTableModel(new Object[]{"Mã phòng", "Chủ phòng", "Thời gian", "Trạng thái"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        roomsTable = new JTable(roomsModel);
        StitchTheme.styleTable(roomsTable);

        JPanel actionBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actionBar.setOpaque(false);
        btnCreateRoom.addActionListener(e -> onCreateRoom.accept(selectedMinutes()));
        btnJoinRoom.addActionListener(e -> {
            int row = roomsTable.getSelectedRow();
            if (row >= 0 && row < openRooms.size()) {
                onJoinRoom.accept(openRooms.get(row).getRoomId());
            }
        });
        btnQuickMatch.addActionListener(e -> onQuickMatch.accept(selectedMinutes()));
        actionBar.add(btnQuickMatch);
        actionBar.add(btnJoinRoom);
        actionBar.add(btnCreateRoom);

        rightCard.add(topWrapper, BorderLayout.NORTH);
        rightCard.add(StitchTheme.wrapScroll(roomsTable), BorderLayout.CENTER);
        rightCard.add(actionBar, BorderLayout.SOUTH);

        add(rightCard, BorderLayout.CENTER);

        setConnectedState(false);
    }

    private void addFormRow(JPanel form, GridBagConstraints gc, int row, String labelText, JTextField field) {
        gc.gridy = row;
        gc.gridx = 0;
        gc.weightx = 0.0;
        JLabel lbl = new JLabel(labelText);
        lbl.setFont(StitchTheme.BODY_SM);
        lbl.setForeground(StitchTheme.ON_SURFACE_VARIANT);
        form.add(lbl, gc);

        gc.gridx = 1;
        gc.weightx = 1.0;
        form.add(field, gc);
    }

    private int selectedMinutes() {
        return switch (cmbMinutes.getSelectedIndex()) {
            case 0 -> 5;
            case 2 -> 15;
            case 3 -> 30;
            default -> 10;
        };
    }

    private static int parsePort(String s, int fallback) {
        try {
            int p = Integer.parseInt(s);
            return (p > 0 && p <= 65535) ? p : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public String getManualHost() { return txtHost.getText().trim(); }
    public int getManualRmiPort() { return parsePort(txtRmiPort.getText().trim(), NetworkUtils.DEFAULT_RMI_PORT); }

    public void setConnectedState(boolean connected) {
        btnConnect.setEnabled(!connected);
        btnDisconnect.setEnabled(connected);
        txtHost.setEnabled(!connected);
        txtTcpPort.setEnabled(!connected);
        txtRmiPort.setEnabled(!connected);
        btnCreateRoom.setEnabled(connected);
        btnJoinRoom.setEnabled(connected);
        btnQuickMatch.setEnabled(connected);
        btnRefreshRooms.setEnabled(connected);
        if (!connected) {
            setWaitingRoom(null);
            updateRooms(List.of());
        }
    }

    public void setWaitingRoom(RoomInfo room) {
        if (room == null) {
            waitingBanner.setVisible(false);
        } else {
            lblWaitingText.setText("Đang chờ đối thủ vào phòng " + room.getRoomId()
                    + " (" + room.getMinutesPerSide() + " phút/bên)...");
            waitingBanner.setVisible(true);
        }
        revalidate();
        repaint();
    }

    public void updateLanServers(List<DiscoveredServer> list) {
        String selectedKey = null;
        int prevRow = lanTable.getSelectedRow();
        if (prevRow >= 0 && prevRow < lanServers.size()) {
            selectedKey = lanServers.get(prevRow).getKey();
        }

        lanServers = new ArrayList<>(list);
        lanModel.setRowCount(0);
        int restoreRow = -1;
        for (int i = 0; i < lanServers.size(); i++) {
            DiscoveredServer ds = lanServers.get(i);
            lanModel.addRow(new Object[]{
                    ds.getServerName(),
                    ds.getIpAddress() + ":" + ds.getTcpPort(),
                    ds.getWaitingRooms(),
                    ds.getOnlinePlayers()
            });
            if (selectedKey != null && selectedKey.equals(ds.getKey())) {
                restoreRow = i;
            }
        }
        if (restoreRow >= 0) {
            lanTable.setRowSelectionInterval(restoreRow, restoreRow);
        } else if (!lanServers.isEmpty()) {
            lanTable.setRowSelectionInterval(0, 0);
            if (txtHost.isEnabled() && "127.0.0.1".equals(txtHost.getText().trim())) {
                DiscoveredServer first = lanServers.get(0);
                txtHost.setText(first.getIpAddress());
                txtTcpPort.setText(String.valueOf(first.getTcpPort()));
                txtRmiPort.setText(String.valueOf(first.getRmiPort()));
            }
        }
    }

    public void updateRooms(List<RoomInfo> list) {
        String selectedRoomId = null;
        int prevRow = roomsTable.getSelectedRow();
        if (prevRow >= 0 && prevRow < openRooms.size()) {
            selectedRoomId = openRooms.get(prevRow).getRoomId();
        }

        openRooms = new ArrayList<>(list);
        roomsModel.setRowCount(0);
        int restoreRow = -1;
        for (int i = 0; i < openRooms.size(); i++) {
            RoomInfo r = openRooms.get(i);
            String statusText = r.isWaiting() ? "Đang chờ (1/2)" : "Đang đấu (2/2)";
            roomsModel.addRow(new Object[]{
                    r.getRoomId(),
                    r.getHostName(),
                    r.getMinutesPerSide() + " phút",
                    statusText
            });
            if (selectedRoomId != null && selectedRoomId.equals(r.getRoomId())) {
                restoreRow = i;
            }
        }
        if (restoreRow >= 0) {
            roomsTable.setRowSelectionInterval(restoreRow, restoreRow);
        }
    }
}
