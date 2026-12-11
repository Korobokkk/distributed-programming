package client.ui;

import client.network.ClientTransport;
import protocol.Message;
import protocol.MessageFactory;
import protocol.MessageType;
import protocol.dto.GameSnapshot;
import protocol.dto.LobbyDto;
import protocol.dto.PlayerDto;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.util.UUID;

/** Swing user interface. Network callbacks are marshalled onto the Swing EDT. */
public final class ClientWindow {
    private final JFrame frame;
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final ClientTransport client;
    private final String defaultPort;

    private UUID playerId;
    private String playerName;
    private UUID lobbyId;
    private LobbyDto currentLobby;
    private GameSnapshot currentGame;
    private JLabel status = new JLabel("Not connected");
    private DefaultListModel<LobbyDto> lobbyModel;
    private JList<LobbyDto> lobbyList;
    private JButton connectButton;

    public ClientWindow(ClientTransport client, String transportName, String defaultPort) {
        this.client = java.util.Objects.requireNonNull(client, "Client transport cannot be null");
        this.defaultPort = java.util.Objects.requireNonNull(defaultPort, "Default port cannot be null");
        this.frame = new JFrame("Corridors — " + transportName + " Client");
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.setMinimumSize(new Dimension(700, 540));
        frame.setSize(1100, 800);
        frame.setLocationRelativeTo(null);
        frame.add(content);
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent event) {
                client.close();
                frame.dispose();
            }
        });
        content.add(createConnectionPanel(), "connect");
        showCard("connect");
    }

    public void show() { frame.setVisible(true); }

    private JPanel createConnectionPanel() {
        JPanel root = new JPanel(new GridBagLayout());
        root.setBorder(new EmptyBorder(30, 40, 30, 40));
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints c = constraints();
        JTextField host = new JTextField("127.0.0.1", 18);
        JTextField port = new JTextField(defaultPort, 18);
        JTextField name = new JTextField("Player", 18);
        addFormRow(form, c, 0, "Server host", host);
        addFormRow(form, c, 1, "Port", port);
        addFormRow(form, c, 2, "Player name", name);
        JButton connect = new JButton("Connect");
        connectButton = connect;
        connect.addActionListener(event -> {
            String player = name.getText().trim();
            if (player.isEmpty()) { showError("Enter player name"); return; }
            final int serverPort;
            try { serverPort = Integer.parseInt(port.getText().trim()); }
            catch (NumberFormatException ex) { showError("Port must be a number"); return; }
            if (serverPort < 1 || serverPort > 65535) { showError("Port must be between 1 and 65535"); return; }
            connect.setEnabled(false);
            status.setText("Connecting...");
            playerName = player;
            new SwingWorker<Void, Void>() {
                @Override protected Void doInBackground() throws Exception {
                    client.connect(host.getText().trim(), serverPort,
                            ClientWindow.this::onMessage, ClientWindow.this::onDisconnect);
                    client.send(MessageFactory.register(playerName));
                    return null;
                }
                @Override protected void done() {
                    try { get(); }
                    catch (Exception ex) {
                        connect.setEnabled(true);
                        status.setText("Connection failed");
                        showError(rootCause(ex).getMessage());
                    }
                }
            }.execute();
        });
        c.gridx = 0; c.gridy = 3; c.gridwidth = 2; c.anchor = GridBagConstraints.CENTER;
        c.insets = new Insets(18, 4, 8, 4);
        form.add(connect, c);
        JPanel box = new JPanel(new BorderLayout(10, 18));
        JLabel title = new JLabel("CORRIDORS", SwingConstants.CENTER);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 28f));
        box.add(title, BorderLayout.NORTH);
        box.add(form, BorderLayout.CENTER);
        box.add(status, BorderLayout.SOUTH);
        root.add(box);
        return root;
    }

    private JPanel createLobbyBrowser() {
        JPanel root = pagePanel();
        root.add(title("Available lobbies"), BorderLayout.NORTH);
        lobbyModel = new DefaultListModel<>();
        lobbyList = new JList<>(lobbyModel);
        lobbyList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        lobbyList.setCellRenderer((list, value, index, selected, focus) -> {
            String text = String.format("%s   |   %d/%d players   |   board %d × %d",
                    value.lobbyId(), value.players().size(), value.maxPlayers(), value.rows(), value.columns());
            JLabel label = new JLabel(text);
            label.setOpaque(true);
            label.setBorder(new EmptyBorder(9, 10, 9, 10));
            label.setBackground(selected ? list.getSelectionBackground() : list.getBackground());
            label.setForeground(selected ? list.getSelectionForeground() : list.getForeground());
            return label;
        });
        root.add(new JScrollPane(lobbyList), BorderLayout.CENTER);
        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> send(MessageFactory.simple(MessageType.LIST_LOBBIES)));
        JButton join = new JButton("Join selected");
        join.addActionListener(e -> {
            LobbyDto selected = lobbyList.getSelectedValue();
            if (selected == null) showError("Select a lobby first");
            else send(MessageFactory.joinLobby(selected.lobbyId()));
        });
        JButton create = new JButton("Create lobby");
        create.addActionListener(e -> showCreateLobbyDialog());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(refresh); actions.add(join); actions.add(create);
        root.add(actions, BorderLayout.SOUTH);
        return root;
    }

    private void showCreateLobbyDialog() {
        JSpinner players = new JSpinner(new SpinnerNumberModel(2, 2, 4, 1));
        JSpinner rows = new JSpinner(new SpinnerNumberModel(6, 3, 10, 1));
        JSpinner columns = new JSpinner(new SpinnerNumberModel(6, 3, 10, 1));
        JPanel panel = new JPanel(new GridLayout(3, 2, 8, 8));
        panel.add(new JLabel("Maximum players")); panel.add(players);
        panel.add(new JLabel("Rows")); panel.add(rows);
        panel.add(new JLabel("Columns")); panel.add(columns);
        int result = JOptionPane.showConfirmDialog(frame, panel, "Create lobby", JOptionPane.OK_CANCEL_OPTION);
        if (result == JOptionPane.OK_OPTION) {
            send(MessageFactory.createLobby((Integer) players.getValue(),
                    (Integer) rows.getValue(), (Integer) columns.getValue()));
        }
    }

    private void showLobby(LobbyDto lobby) {
        currentLobby = lobby;
        lobbyId = lobby.lobbyId();
        JPanel root = pagePanel();
        root.add(title("Lobby"), BorderLayout.NORTH);
        DefaultListModel<String> players = new DefaultListModel<>();
        for (PlayerDto player : lobby.players()) {
            players.addElement(player.name() + (player.id().equals(lobby.creatorId()) ? " (creator)" : ""));
        }
        JPanel center = new JPanel(new BorderLayout(8, 12));
        center.add(new JLabel("Lobby ID: " + lobby.lobbyId()), BorderLayout.NORTH);
        center.add(new JScrollPane(new JList<>(players)), BorderLayout.CENTER);
        center.add(new JLabel(String.format("Board: %d × %d     Maximum players: %d",
                lobby.rows(), lobby.columns(), lobby.maxPlayers())), BorderLayout.SOUTH);
        root.add(center, BorderLayout.CENTER);
        JButton start = new JButton("Start game");
        start.setEnabled(playerId != null && playerId.equals(lobby.creatorId()) && lobby.players().size() >= 2);
        start.addActionListener(e -> send(MessageFactory.simple(MessageType.START_GAME)));
        JButton leave = new JButton("Leave lobby");
        leave.addActionListener(e -> send(MessageFactory.simple(MessageType.LEAVE_LOBBY)));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(start); actions.add(leave);
        JPanel south = new JPanel(new BorderLayout());
        south.add(actions, BorderLayout.NORTH); south.add(status, BorderLayout.SOUTH);
        root.add(south, BorderLayout.SOUTH);
        content.add(root, "lobby");
        showCard("lobby");
    }

    private void showGame(GameSnapshot game) {
        currentGame = game;
        JPanel root = pagePanel();
        root.setBorder(new EmptyBorder(10, 14, 10, 14));
        root.add(title("Corridors"), BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(8, 6));
        PlayerDto active = game.players().stream()
                .filter(p -> p.id().equals(game.currentPlayerId())).findFirst().orElse(null);
        JLabel turn = new JLabel(active == null ? "Game" : "Current turn: " + active.name());
        turn.setFont(turn.getFont().deriveFont(Font.BOLD, 14f));
        center.add(turn, BorderLayout.NORTH);
        center.add(buildBoard(game), BorderLayout.CENTER);
        center.add(buildPlayerLegend(game), BorderLayout.SOUTH);
        root.add(center, BorderLayout.CENTER);

        JButton disconnect = new JButton("Disconnect");
        disconnect.addActionListener(e -> {
            client.close();
            playerId = null; lobbyId = null; currentLobby = null; currentGame = null;
            if (connectButton != null) connectButton.setEnabled(true);
            showCard("connect");
        });
        JPanel south = new JPanel(new BorderLayout(6, 4));
        south.add(disconnect, BorderLayout.WEST);
        south.add(status, BorderLayout.SOUTH);
        root.add(south, BorderLayout.SOUTH);

        content.add(root, "game");
        showCard("game");
    }

    /** Player colors are stable for the duration of a game and are shared by the legend and cells. */
    private Color playerColor(GameSnapshot game, UUID ownerId) {
        Color[] palette = {
                new Color(55, 126, 220),
                new Color(230, 126, 34),
                new Color(46, 160, 100),
                new Color(151, 91, 190)
        };
        for (int i = 0; i < game.players().size(); i++) {
            if (game.players().get(i).id().equals(ownerId)) return palette[i % palette.length];
        }
        return new Color(145, 150, 158);
    }

    private Color cellColor(Color playerColor) {
        // Keep the player's hue clearly visible while retaining a light cell background.
        final double playerWeight = 0.55;
        final double whiteWeight = 1.0 - playerWeight;
        return new Color(
                (int) Math.round(playerColor.getRed() * playerWeight + 255 * whiteWeight),
                (int) Math.round(playerColor.getGreen() * playerWeight + 255 * whiteWeight),
                (int) Math.round(playerColor.getBlue() * playerWeight + 255 * whiteWeight));
    }

    private JPanel buildPlayerLegend(GameSnapshot game) {
        JPanel legend = new JPanel(new FlowLayout(FlowLayout.CENTER, 22, 4));
        legend.setOpaque(false);
        for (PlayerDto player : game.players()) {
            Color color = playerColor(game, player.id());
            JPanel item = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            item.setOpaque(false);
            JPanel swatch = new JPanel();
            swatch.setBackground(color);
            swatch.setPreferredSize(new Dimension(14, 14));
            swatch.setBorder(BorderFactory.createLineBorder(color.darker()));
            JLabel label = new JLabel(player.name() + "  ·  " + player.score() + " pts");
            label.setFont(label.getFont().deriveFont(Font.PLAIN, 13f));
            item.add(swatch);
            item.add(label);
            legend.add(item);
        }
        return legend;
    }

    private JPanel buildBoard(GameSnapshot game) {
        int rows = game.rows(), columns = game.columns();
        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        grid.setPreferredSize(new Dimension(columns * 64 + 24, rows * 64 + 24));

        boolean myTurn = playerId != null && playerId.equals(game.currentPlayerId())
                && "IN_PROGRESS".equals(game.status());
        double[] columnWeights = new double[columns * 2 + 1];
        double[] rowWeights = new double[rows * 2 + 1];
        for (int c = 0; c < columnWeights.length; c++) columnWeights[c] = c % 2 == 0 ? 0.12 : 1.0;
        for (int r = 0; r < rowWeights.length; r++) rowWeights[r] = r % 2 == 0 ? 0.12 : 1.0;
        double totalColumnWeight = java.util.Arrays.stream(columnWeights).sum();
        double totalRowWeight = java.util.Arrays.stream(rowWeights).sum();

        for (int r = 0; r <= rows * 2; r++) {
            for (int c = 0; c <= columns * 2; c++) {
                JComponent component;
                if (r % 2 == 0 && c % 2 == 0) {
                    JLabel dot = new JLabel("●", SwingConstants.CENTER);
                    dot.setForeground(new Color(45, 55, 65));
                    dot.setFont(dot.getFont().deriveFont(Font.BOLD, 12f));
                    dot.setPreferredSize(new Dimension(10, 10));
                    component = dot;
                } else if (r % 2 == 0) {
                    int boardRow = r / 2, boardColumn = c / 2;
                    JButton edge = edgeButton(true, game.horizontalLines()[boardRow][boardColumn], myTurn);
                    edge.addActionListener(e -> send(MessageFactory.makeMove(true, boardRow, boardColumn)));
                    component = edge;
                } else if (c % 2 == 0) {
                    int boardRow = r / 2, boardColumn = c / 2;
                    JButton edge = edgeButton(false, game.verticalLines()[boardRow][boardColumn], myTurn);
                    edge.addActionListener(e -> send(MessageFactory.makeMove(false, boardRow, boardColumn)));
                    component = edge;
                } else {
                    int boardRow = r / 2, boardColumn = c / 2;
                    UUID owner = game.cellOwners()[boardRow][boardColumn];
                    JPanel cell = new JPanel();
                    cell.setOpaque(true);
                    cell.setBackground(owner == null ? Color.WHITE : cellColor(playerColor(game, owner)));
                    cell.setBorder(BorderFactory.createLineBorder(new Color(218, 222, 228)));
                    cell.setMinimumSize(new Dimension(16, 16));
                    component = cell;
                }

                GridBagConstraints constraints = new GridBagConstraints();
                constraints.gridx = c;
                constraints.gridy = r;
                constraints.weightx = columnWeights[c] / totalColumnWeight;
                constraints.weighty = rowWeights[r] / totalRowWeight;
                constraints.fill = GridBagConstraints.BOTH;
                constraints.insets = new Insets(0, 0, 0, 0);
                grid.add(component, constraints);
            }
        }

        // Keep the board's proportions while allowing it to grow and shrink with the window.
        JPanel responsiveBoard = new JPanel(null) {
            @Override public void doLayout() {
                double aspect = (double) columns / rows;
                int availableWidth = getWidth();
                int availableHeight = getHeight();
                int boardWidth = availableWidth;
                int boardHeight = (int) Math.round(boardWidth / aspect);
                if (boardHeight > availableHeight) {
                    boardHeight = availableHeight;
                    boardWidth = (int) Math.round(boardHeight * aspect);
                }
                grid.setBounds((availableWidth - boardWidth) / 2,
                        (availableHeight - boardHeight) / 2, boardWidth, boardHeight);
            }
        };
        responsiveBoard.setOpaque(false);
        responsiveBoard.add(grid);
        return responsiveBoard;
    }

    private JButton edgeButton(boolean horizontal, boolean occupied, boolean enabled) {
        // Three explicit visual states: played, available on this turn, and unavailable this turn.
        // Paint the fill ourselves because some Swing Look & Feel implementations darken disabled
        // buttons and ignore their configured background color.
        Color edgeColor = occupied
                ? new Color(48, 54, 61)       // played: dark charcoal
                : enabled
                ? new Color(235, 238, 242) // available: light grey
                : new Color(211, 217, 224); // other player's turn: medium-light grey
        Color borderColor = occupied ? new Color(48, 54, 61) : new Color(190, 198, 207);

        JButton button = new JButton() {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g2 = (Graphics2D) graphics.create();
                g2.setColor(edgeColor);
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
                super.paintComponent(graphics);
            }
        };
        button.setFocusable(false);
        button.setMargin(new Insets(0, 0, 0, 0));
        button.setBackground(edgeColor);
        button.setOpaque(false);
        button.setContentAreaFilled(false);
        button.setBorder(BorderFactory.createLineBorder(borderColor, 1));
        button.setPreferredSize(new Dimension(1, 1));
        button.setMinimumSize(new Dimension(1, 1));
        button.setEnabled(!occupied && enabled);
        return button;
    }

    private void onMessage(Message message) {
        SwingUtilities.invokeLater(() -> {
            try {
                switch (message.getType()) {
                    case CONNECTED -> status.setText("Connected to server. Registering...");
                    case REGISTERED -> {
                        playerId = UUID.fromString(message.text("playerId"));
                        playerName = message.text("name");
                        status.setText("Registered as " + playerName);
                        JPanel browser = createLobbyBrowser();
                        content.add(browser, "browser");
                        showCard("browser");
                        send(MessageFactory.simple(MessageType.LIST_LOBBIES));
                    }
                    case LOBBIES -> {
                        if (lobbyModel != null) {
                            lobbyModel.clear();
                            message.get("items").forEach(node -> lobbyModel.addElement(LobbyDto.fromJson(node)));
                        }
                    }
                    case LOBBY_CREATED, LOBBY_UPDATED -> showLobby(LobbyDto.fromJson(message.get("lobby")));
                    case GAME_STARTED, GAME_UPDATED -> showGame(GameSnapshot.fromJson(message.get("session")));
                    case PLAYER_LEFT -> status.setText("A player left the lobby");
                    case LEFT_LOBBY -> {
                        lobbyId = null; currentLobby = null;
                        showCard("browser"); send(MessageFactory.simple(MessageType.LIST_LOBBIES));
                    }
                    case LOBBY_CLOSED, GAME_ABORTED -> {
                        lobbyId = null; currentLobby = null; currentGame = null;
                        status.setText(message.text("message") == null ? message.getType().name() : message.text("message"));
                        showCard("browser"); send(MessageFactory.simple(MessageType.LIST_LOBBIES));
                    }
                    case GAME_FINISHED -> {
                        String text = message.text("message");
                        JOptionPane.showMessageDialog(frame, text == null ? "Game finished" : text,
                                "Game finished", JOptionPane.INFORMATION_MESSAGE);
                        lobbyId = null; currentLobby = null; currentGame = null;
                        showCard("browser"); send(MessageFactory.simple(MessageType.LIST_LOBBIES));
                    }
                    case ERROR -> {
                        if (playerId == null && connectButton != null) connectButton.setEnabled(true);
                        showError(message.text("message"));
                    }
                    case PONG -> status.setText("Server is alive");
                    case BYE -> status.setText("Server closed the connection");
                    default -> status.setText(message.getType().name());
                }
            } catch (Exception exception) {
                showError("Could not process server message: " + exception.getMessage());
            }
        });
    }

    private void onDisconnect(Throwable cause) {
        SwingUtilities.invokeLater(() -> {
            status.setText("Disconnected: " + cause.getMessage());
            if (frame.isDisplayable()) {
                JOptionPane.showMessageDialog(frame, status.getText(), "Connection closed", JOptionPane.WARNING_MESSAGE);
                if (connectButton != null) connectButton.setEnabled(true);
                showCard("connect");
            }
        });
    }

    private void send(Message message) {
        try { client.send(message); }
        catch (IOException exception) { showError(exception.getMessage()); }
    }

    private JPanel pagePanel() {
        JPanel panel = new JPanel(new BorderLayout(12, 16));
        panel.setBorder(new EmptyBorder(20, 24, 18, 24));
        return panel;
    }

    private JLabel title(String text) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 18f));
        return label;
    }

    private GridBagConstraints constraints() {
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 6, 6, 6);
        c.fill = GridBagConstraints.HORIZONTAL;
        return c;
    }

    private void addFormRow(JPanel panel, GridBagConstraints c, int row, String label, JComponent field) {
        c.gridy = row; c.gridx = 0; c.weightx = 0; panel.add(new JLabel(label), c);
        c.gridx = 1; c.weightx = 1; panel.add(field, c);
    }

    private void showCard(String name) { cards.show(content, name); }

    private void showError(String message) {
        JOptionPane.showMessageDialog(frame, message == null ? "Unknown error" : message,
                "Error", JOptionPane.ERROR_MESSAGE);
    }

    private Throwable rootCause(Throwable error) {
        Throwable result = error;
        while (result.getCause() != null) result = result.getCause();
        return result;
    }
}