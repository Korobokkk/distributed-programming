package soap.server.domain;

import logic.GameLogic;
import model.GameBoard;
import model.GameConfig;
import model.GameState;
import model.GameStatus;
import model.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * SOAP application's own application/domain layer.
 * It deliberately does not depend on the Socket Server or Socket Protocol modules.
 */
public final class SoapGameService {
    private static final Logger LOGGER = Logger.getLogger(SoapGameService.class.getName());

    private final Map<UUID, PlayerSession> players = new ConcurrentHashMap<>();
    private final Map<UUID, Lobby> lobbies = new ConcurrentHashMap<>();
    private final Map<UUID, GameSession> games = new ConcurrentHashMap<>();

    public synchronized Player register(String name) {
        Player player = Player.create(name);
        players.put(player.getId(), new PlayerSession(player));
        LOGGER.info(() -> "SOAP player registered: " + player.getName() + " (" + player.getId() + ")");
        return player;
    }

    public synchronized List<Lobby> listLobbies(UUID playerId) {
        requirePlayer(playerId);
        return lobbies.values().stream()
                .filter(lobby -> lobby.status == LobbyStatus.WAITING)
                .sorted(Comparator.comparing(lobby -> lobby.createdAt))
                .toList();
    }

    public synchronized Lobby createLobby(UUID playerId, int maxPlayers, int rows, int columns) {
        PlayerSession player = requirePlayer(playerId);
        ensureNotInLobby(player);
        GameConfig config = new GameConfig(maxPlayers, rows, columns);
        Lobby lobby = new Lobby(player.player, config);
        lobbies.put(lobby.id, lobby);
        player.lobbyId = lobby.id;
        LOGGER.info(() -> "SOAP lobby created: " + lobby.id);
        return lobby;
    }

    public synchronized Lobby joinLobby(UUID playerId, UUID lobbyId) {
        PlayerSession player = requirePlayer(playerId);
        ensureNotInLobby(player);
        Lobby lobby = requireLobby(lobbyId);
        lobby.add(player.player);
        player.lobbyId = lobby.id;
        LOGGER.info(() -> "SOAP player " + playerId + " joined lobby " + lobbyId);
        return lobby;
    }

    public synchronized void leaveLobby(UUID playerId) {
        PlayerSession player = requirePlayer(playerId);
        Lobby lobby = requirePlayerLobby(player);
        if (lobby.status != LobbyStatus.WAITING) {
            throw new IllegalStateException("Cannot leave a lobby after the game has started");
        }
        if (lobby.creatorId.equals(playerId)) {
            closeLobby(lobby, "Lobby creator left", "LOBBY_CLOSED");
        } else {
            lobby.players.remove(playerId);
            player.lobbyId = null;
            LOGGER.info(() -> "SOAP player " + playerId + " left lobby " + lobby.id);
        }
    }

    public synchronized GameSession startGame(UUID playerId) {
        PlayerSession player = requirePlayer(playerId);
        Lobby lobby = requirePlayerLobby(player);
        if (!lobby.creatorId.equals(playerId)) {
            throw new IllegalStateException("Only lobby creator can start the game");
        }
        if (lobby.players.size() < GameConfig.MIN_PLAYERS) {
            throw new IllegalStateException("At least two players are required");
        }
        if (lobby.status != LobbyStatus.WAITING) {
            throw new IllegalStateException("Lobby is not waiting for players");
        }
        lobby.status = LobbyStatus.IN_PROGRESS;
        GameSession game = new GameSession(lobby);
        games.put(lobby.id, game);
        LOGGER.info(() -> "SOAP game started in lobby " + lobby.id);
        return game;
    }

    public synchronized MoveResult makeMove(UUID playerId, boolean horizontal, int row, int column) {
        PlayerSession player = requirePlayer(playerId);
        Lobby lobby = requirePlayerLobby(player);
        GameSession game = games.get(lobby.id);
        if (game == null) throw new IllegalStateException("Game session not found");
        int claimed = game.makeMove(playerId, horizontal, row, column);
        if (game.state.getStatus() == GameStatus.FINISHED) {
            for (UUID id : lobby.players.keySet()) {
                PlayerSession participant = players.get(id);
                if (participant != null) {
                    participant.lobbyId = null;
                    participant.noticeType = "GAME_FINISHED";
                    participant.notice = "All cells have been claimed";
                }
            }
            games.remove(lobby.id);
            lobbies.remove(lobby.id);
            LOGGER.info(() -> "SOAP game finished: " + lobby.id);
        }
        return new MoveResult(claimed, game);
    }

    public synchronized PollResult poll(UUID playerId) {
        PlayerSession player = requirePlayer(playerId);
        if (player.noticeType != null) {
            PollResult result = PollResult.notice(player.noticeType, player.notice);
            player.noticeType = null;
            player.notice = null;
            return result;
        }
        if (player.lobbyId == null) return PollResult.none();
        Lobby lobby = lobbies.get(player.lobbyId);
        if (lobby == null) {
            player.lobbyId = null;
            return PollResult.none();
        }
        if (lobby.status == LobbyStatus.WAITING) return PollResult.lobby(lobby);
        GameSession game = games.get(lobby.id);
        return game == null ? PollResult.none() : PollResult.game(game);
    }

    public synchronized void disconnect(UUID playerId) {
        PlayerSession player = players.remove(playerId);
        if (player == null || player.lobbyId == null) return;
        Lobby lobby = lobbies.get(player.lobbyId);
        if (lobby == null) return;
        if (lobby.status == LobbyStatus.IN_PROGRESS) {
            closeLobby(lobby, "A player disconnected", "GAME_ABORTED");
        } else if (lobby.creatorId.equals(playerId)) {
            closeLobby(lobby, "Lobby creator disconnected", "LOBBY_CLOSED");
        } else {
            lobby.players.remove(playerId);
            LOGGER.info(() -> "SOAP player disconnected from lobby " + lobby.id);
        }
    }

    private void closeLobby(Lobby lobby, String message, String noticeType) {
        games.remove(lobby.id);
        lobbies.remove(lobby.id);
        for (UUID id : lobby.players.keySet()) {
            PlayerSession participant = players.get(id);
            if (participant != null) {
                participant.lobbyId = null;
                if (!id.equals(lobby.creatorId) || noticeType.equals("GAME_ABORTED")) {
                    participant.noticeType = noticeType;
                    participant.notice = message;
                }
            }
        }
        lobby.status = LobbyStatus.CLOSED;
        LOGGER.info(() -> "SOAP lobby closed: " + lobby.id + " (" + message + ")");
    }

    private PlayerSession requirePlayer(UUID id) {
        PlayerSession player = players.get(Objects.requireNonNull(id, "Player id is required"));
        if (player == null) throw new IllegalStateException("Register first");
        return player;
    }

    private Lobby requireLobby(UUID id) {
        Lobby lobby = lobbies.get(Objects.requireNonNull(id, "Lobby id is required"));
        if (lobby == null) throw new NoSuchElementException("Lobby not found");
        return lobby;
    }

    private Lobby requirePlayerLobby(PlayerSession player) {
        if (player.lobbyId == null) throw new IllegalStateException("Join or create a lobby first");
        return requireLobby(player.lobbyId);
    }

    private void ensureNotInLobby(PlayerSession player) {
        if (player.lobbyId != null) throw new IllegalStateException("Leave the current lobby first");
    }

    public enum LobbyStatus { WAITING, IN_PROGRESS, CLOSED }

    public static final class Lobby {
        private final UUID id = UUID.randomUUID();
        private final UUID creatorId;
        private final GameConfig config;
        private final LinkedHashMap<UUID, Player> players = new LinkedHashMap<>();
        private final long createdAt = System.nanoTime();
        private LobbyStatus status = LobbyStatus.WAITING;

        private Lobby(Player creator, GameConfig config) {
            this.creatorId = creator.getId();
            this.config = config;
            players.put(creator.getId(), creator);
        }

        private void add(Player player) {
            if (status != LobbyStatus.WAITING) throw new IllegalStateException("Lobby is not waiting for players");
            if (players.containsKey(player.getId())) throw new IllegalArgumentException("Player already joined");
            if (players.size() >= config.getMaxPlayers()) throw new IllegalStateException("Lobby is full");
            players.put(player.getId(), player);
        }

        public UUID getId() { return id; }
        public UUID getCreatorId() { return creatorId; }
        public GameConfig getConfig() { return config; }
        public LobbyStatus getStatus() { return status; }
        public List<Player> getPlayers() { return List.copyOf(players.values()); }
    }

    public static final class GameSession {
        private final UUID id = UUID.randomUUID();
        private final Lobby lobby;
        private final GameState state;
        private final GameLogic logic = new GameLogic();

        private GameSession(Lobby lobby) {
            this.lobby = lobby;
            this.state = new GameState(lobby.config, lobby.getPlayers());
        }

        public synchronized int makeMove(UUID playerId, boolean horizontal, int row, int column) {
            if (state.getStatus() != GameStatus.IN_PROGRESS) throw new IllegalStateException("Game session is not running");
            if (!state.getCurrentPlayer().getId().equals(playerId)) {
                throw new IllegalStateException("It is not this player's turn");
            }
            return logic.makeMove(state, horizontal, row, column);
        }

        public UUID getId() { return id; }
        public UUID getLobbyId() { return lobby.id; }
        public GameState getState() { return state; }
    }

    public record MoveResult(int claimedCells, GameSession session) { }

    public static final class PollResult {
        public final String kind;
        public final String noticeType;
        public final String message;
        public final Lobby lobby;
        public final GameSession game;

        private PollResult(String kind, String noticeType, String message, Lobby lobby, GameSession game) {
            this.kind = kind; this.noticeType = noticeType; this.message = message;
            this.lobby = lobby; this.game = game;
        }
        public static PollResult none() { return new PollResult("NONE", null, null, null, null); }
        public static PollResult lobby(Lobby lobby) { return new PollResult("LOBBY", null, null, lobby, null); }
        public static PollResult game(GameSession game) { return new PollResult("GAME", null, null, null, game); }
        public static PollResult notice(String type, String message) { return new PollResult("NOTICE", type, message, null, null); }
    }

    private static final class PlayerSession {
        private final Player player;
        private UUID lobbyId;
        private String noticeType;
        private String notice;
        private PlayerSession(Player player) { this.player = player; }
    }
}
