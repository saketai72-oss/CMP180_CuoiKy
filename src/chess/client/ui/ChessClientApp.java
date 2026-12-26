package chess.client.ui;

import chess.client.net.MulticastDiscoveryClient;
import chess.client.net.TcpClient;
import chess.common.chess.GameStateSnapshot;
import chess.common.chess.Move;
import chess.common.protocol.ChatMessage;
import chess.common.protocol.ClockSyncPayload;
import chess.common.protocol.GamePacket;
import chess.common.protocol.GameStartPayload;
import chess.common.protocol.PacketType;
import chess.common.protocol.RoomInfo;
import chess.common.util.NetworkUtils;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;

/**
 * Main Swing desktop application entry point styled after Stitch DESIGN.md.
 * Separates network I/O threads from Swing EDT via SwingUtilities.invokeLater (CMP180 Ch. 3).
 */
public class ChessClientApp extends JFrame {
    private static final String CARD_LOBBY = "LOBBY";
    private static final String CARD_GAME = "GAME";

    private final TcpClient tcpClient = new TcpClient();
    private final MulticastDiscoveryClient discoveryClient;

    private final JTextField txtNickname;
    private final StitchTheme.StatusPill connectionPill;
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel mainCards = new JPanel(cardLayout);
    private final LobbyPanel lobbyPanel;
    private final GamePanel gamePanel;

    private String activeRmiHost = "127.0.0.1";
    private int activeRmiPort = NetworkUtils.DEFAULT_RMI_PORT;

    public ChessClientApp() {
        super("Cờ Vua Qua Mạng — CMP180");
        Rectangle usable = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(1280, usable.width), Math.min(800, usable.height));
        setMinimumSize(new Dimension(Math.min(1000, usable.width), Math.min(680, usable.height)));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        getContentPane().setBackground(StitchTheme.SURFACE);
        setLayout(new BorderLayout());

        // === TOP HEADER BAR (shared across Lobby & Game, matches Stitch DESIGN.md) ===
        JPanel topBar = new JPanel(new BorderLayout(16, 0));
        topBar.setBackground(StitchTheme.SURFACE_LOWEST);
        topBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, StitchTheme.OUTLINE_VARIANT),
                BorderFactory.createEmptyBorder(12, 20, 12, 20)
        ));

        JLabel appTitle = new JLabel("Cờ Vua Qua Mạng — CMP180  ");
        appTitle.setFont(StitchTheme.HEADLINE_LG);
        appTitle.setForeground(StitchTheme.PRIMARY);
        appTitle.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 8));

        JPanel rightTop = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        rightTop.setOpaque(false);

        JLabel lblNick = new JLabel("Tên kỳ thủ:");
        lblNick.setFont(StitchTheme.LABEL_SM);
        lblNick.setForeground(StitchTheme.ON_SURFACE_VARIANT);
        String defaultNick = "KyThu_" + (100 + (int) (Math.random() * 900));
        txtNickname = StitchTheme.createTextField(defaultNick, 12);

        connectionPill = new StitchTheme.StatusPill(
                "Chưa kết nối",
                StitchTheme.SURFACE_CONTAINER,
                StitchTheme.ON_SURFACE_VARIANT,
                StitchTheme.OUTLINE
        );

        StitchTheme.RoundedButton btnRanking = new StitchTheme.RoundedButton("Bảng xếp hạng (RMI)", StitchTheme.ButtonVariant.OUTLINED);
        btnRanking.addActionListener(e -> openRankingDialog());

        rightTop.add(lblNick);
        rightTop.add(txtNickname);
        rightTop.add(connectionPill);
        rightTop.add(btnRanking);

        topBar.add(appTitle, BorderLayout.WEST);
        topBar.add(rightTop, BorderLayout.EAST);
        add(topBar, BorderLayout.NORTH);

        // === MAIN SCREENS (Lobby & Active Game) ===
        lobbyPanel = new LobbyPanel(
                this::connectToServer,
                this::disconnectFromServer,
                mins -> tcpClient.send(new GamePacket(PacketType.CREATE_ROOM, mins)),
                roomId -> tcpClient.send(new GamePacket(PacketType.JOIN_ROOM, roomId)),
                mins -> tcpClient.send(new GamePacket(PacketType.QUICK_MATCH, mins)),
                () -> tcpClient.send(new GamePacket(PacketType.LIST_ROOMS)),
                this::cancelWaitingRoom
        );

        gamePanel = new GamePanel(
                this::sendMove,
                msg -> tcpClient.send(new GamePacket(PacketType.CHAT, msg)),
                this::offerDraw,
                () -> tcpClient.send(new GamePacket(PacketType.RESIGN)),
                this::leaveGameToLobby
        );

        mainCards.setBackground(StitchTheme.SURFACE);
        mainCards.add(lobbyPanel, CARD_LOBBY);
        mainCards.add(gamePanel, CARD_GAME);
        add(mainCards, BorderLayout.CENTER);

        // Wire TCP callbacks onto Swing EDT
        tcpClient.setListeners(
                packet -> SwingUtilities.invokeLater(() -> handlePacket(packet)),
                reason -> SwingUtilities.invokeLater(() -> handleDisconnected(reason))
        );

        // Start UDP Multicast LAN server discovery
        discoveryClient = new MulticastDiscoveryClient(
                NetworkUtils.MULTICAST_GROUP,
                NetworkUtils.MULTICAST_PORT,
                servers -> SwingUtilities.invokeLater(() -> lobbyPanel.updateLanServers(servers))
        );
        discoveryClient.start();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                discoveryClient.shutdown();
                tcpClient.disconnect();
            }
        });
    }

    private void connectToServer(String host, int tcpPort, int rmiPort) {
        String nick = txtNickname.getText().trim();
        if (nick.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Vui lòng nhập tên kỳ thủ trước khi kết nối.");
            return;
        }
        connectionPill.updateStatus("Đang kết nối...",
                StitchTheme.SECONDARY_CONTAINER, StitchTheme.ON_SECONDARY_CONTAINER, StitchTheme.WARNING);

        // Perform blocking Socket connect off the EDT
        new Thread(() -> {
            try {
                tcpClient.connect(host, tcpPort);
                activeRmiHost = host;
                activeRmiPort = rmiPort;
                tcpClient.send(new GamePacket(PacketType.LOGIN, nick));
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    connectionPill.updateStatus("Kết nối thất bại",
                            StitchTheme.ERROR_CONTAINER, StitchTheme.ON_ERROR_CONTAINER, StitchTheme.ERROR);
                    JOptionPane.showMessageDialog(this,
                            "Không thể kết nối tới " + host + ":" + tcpPort + "\n" + ex.getMessage(),
                            "Lỗi kết nối TCP", JOptionPane.ERROR_MESSAGE);
                });
            }
        }, "TcpConnectWorker").start();
    }

    private void disconnectFromServer() {
        tcpClient.disconnect();
        handleDisconnected("Đã ngắt kết nối.");
    }

    private void sendMove(Move move) {
        tcpClient.send(new GamePacket(PacketType.MOVE_REQUEST, move));
    }

    private void cancelWaitingRoom() {
        tcpClient.send(new GamePacket(PacketType.LEAVE_ROOM));
        lobbyPanel.setWaitingRoom(null);
    }

    private void offerDraw() {
        tcpClient.send(new GamePacket(PacketType.OFFER_DRAW));
        gamePanel.appendSystemMessage("Đã gửi lời đề nghị hòa tới đối thủ.");
    }

    private void leaveGameToLobby() {
        tcpClient.send(new GamePacket(PacketType.LEAVE_ROOM));
        lobbyPanel.setWaitingRoom(null);
        cardLayout.show(mainCards, CARD_LOBBY);
        tcpClient.send(new GamePacket(PacketType.LIST_ROOMS));
    }

    private void openRankingDialog() {
        String host = tcpClient.isConnected() ? activeRmiHost : lobbyPanel.getManualHost();
        int port = tcpClient.isConnected() ? activeRmiPort : lobbyPanel.getManualRmiPort();
        if (host.isBlank()) host = "127.0.0.1";
        new RankingDialog(this, host, port).setVisible(true);
    }

    @SuppressWarnings("unchecked")
    private void handlePacket(GamePacket packet) {
        switch (packet.getType()) {
            case LOGIN_OK -> {
                String acceptedName = packet.payloadAs(String.class);
                txtNickname.setText(acceptedName);
                txtNickname.setEnabled(false);
                lobbyPanel.setConnectedState(true);
                connectionPill.updateStatus(
                        "Trực tuyến • " + tcpClient.getConnectedHost() + ":" + tcpClient.getConnectedPort(),
                        StitchTheme.SUCCESS_CONTAINER, StitchTheme.PRIMARY, StitchTheme.SUCCESS
                );
            }
            case ROOM_LIST -> {
                List<RoomInfo> list = (List<RoomInfo>) packet.getPayload();
                if (list != null) lobbyPanel.updateRooms(list);
            }
            case ROOM_CREATED -> {
                RoomInfo info = packet.payloadAs(RoomInfo.class);
                lobbyPanel.setWaitingRoom(info);
            }
            case GAME_START -> {
                GameStartPayload payload = packet.payloadAs(GameStartPayload.class);
                if (payload != null) {
                    lobbyPanel.setWaitingRoom(null);
                    gamePanel.startNewMatch(payload.getAssignedColor(), payload.getInitialState());
                    cardLayout.show(mainCards, CARD_GAME);
                }
            }
            case GAME_STATE -> {
                GameStateSnapshot snap = packet.payloadAs(GameStateSnapshot.class);
                if (snap != null) gamePanel.updateGameState(snap);
            }
            case CLOCK_SYNC -> {
                ClockSyncPayload sync = packet.payloadAs(ClockSyncPayload.class);
                if (sync != null) gamePanel.updateClocks(sync.getWhiteTimeMs(), sync.getBlackTimeMs());
            }
            case CHAT -> {
                ChatMessage msg = packet.payloadAs(ChatMessage.class);
                if (msg != null) gamePanel.appendChat(msg);
            }
            case OFFER_DRAW -> {
                String from = packet.payloadAs(String.class);
                int ans = JOptionPane.showConfirmDialog(this,
                        from + " đề nghị hòa ván cờ này. Bạn có đồng ý không?",
                        "Đề nghị hòa", JOptionPane.YES_NO_OPTION);
                tcpClient.send(new GamePacket(PacketType.DRAW_RESPONSE, ans == JOptionPane.YES_OPTION));
            }
            case DRAW_RESPONSE -> {
                Boolean accepted = packet.payloadAs(Boolean.class);
                if (Boolean.FALSE.equals(accepted)) {
                    gamePanel.appendSystemMessage("Đối thủ đã từ chối đề nghị hòa.");
                }
            }
            case GAME_OVER -> {
                GameStateSnapshot snap = packet.payloadAs(GameStateSnapshot.class);
                if (snap != null) {
                    gamePanel.updateGameState(snap);
                    gamePanel.appendSystemMessage("Ván đấu kết thúc: " + snap.getResult().getDescription());
                    JOptionPane.showMessageDialog(this,
                            snap.getResult().getDescription() + "\n(Điểm Elo & biên bản đã được cập nhật lên bảng xếp hạng RMI)",
                            "Kết thúc ván đấu", JOptionPane.INFORMATION_MESSAGE);
                }
            }
            case ERROR -> {
                String err = packet.payloadAs(String.class);
                JOptionPane.showMessageDialog(this, err, "Thông báo máy chủ", JOptionPane.WARNING_MESSAGE);
            }
            default -> {}
        }
    }

    private void handleDisconnected(String reason) {
        txtNickname.setEnabled(true);
        lobbyPanel.setConnectedState(false);
        connectionPill.updateStatus("Chưa kết nối",
                StitchTheme.SURFACE_CONTAINER, StitchTheme.ON_SURFACE_VARIANT, StitchTheme.OUTLINE);
        cardLayout.show(mainCards, CARD_LOBBY);
        if (reason != null && !reason.equals("Đã ngắt kết nối.")) {
            JOptionPane.showMessageDialog(this, reason, "Ngắt kết nối", JOptionPane.WARNING_MESSAGE);
        }
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        SwingUtilities.invokeLater(() -> new ChessClientApp().setVisible(true));
    }
}
