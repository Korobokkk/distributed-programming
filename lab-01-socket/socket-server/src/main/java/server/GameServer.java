package server;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lobby.Lobby;
import lobby.LobbyManager;
import lobby.LobbyStatus;
import model.GameBoard;
import model.GameConfig;
import model.GameState;
import model.Player;
import session.GameSession;
import session.GameSessionManager;
import session.GameSessionStatus;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Application layer connecting the TCP transport with lobby and game domain. */
final class GameServer {
    private static final Logger LOGGER = Logger.getLogger(GameServer.class.getName());

    private final LobbyManager lobbyManager = new LobbyManager();
    private final GameSessionManager sessionManager = new GameSessionManager();
    private final Map<UUID, ClientConnection> clients = new ConcurrentHashMap<>();
    private final ObjectMapper mapper;

    GameServer(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    void handle(ClientConnection client, JsonNode request) throws IOException {
        String type = request.path("type").asText("");
        switch (type) {
            case "REGISTER" -> register(client, requiredText(request, "name"));
            case "CREATE_LOBBY" -> createLobby(client, request);
            case "JOIN_LOBBY" -> joinLobby(client, UUID.fromString(requiredText(request, "lobbyId")));
            case "LEAVE_LOBBY" -> leaveLobby(client);
            case "START_GAME" -> startGame(client);
            case "MAKE_MOVE" -> makeMove(client, request);
            case "LIST_LOBBIES" -> listLobbies(client);
            case "PING" -> send(client, "PONG", "Server is alive");
            case "QUIT" -> send(client, "BYE", "Connection will be closed");
            default -> send(client, "ERROR", "Unknown command: " + type);
        }
    }

    void disconnect(ClientConnection client) {
        UUID playerId = client.getPlayerId();
        UUID lobbyId = client.getLobbyId();
        if (playerId != null) {
            clients.remove(playerId, client);
        }
        if (lobbyId == null || playerId == null) {
            return;
        }

        Optional<Lobby> optional = lobbyManager.getLobby(lobbyId);
        if (optional.isEmpty()) {
            return;
        }
        Lobby lobby = optional.get();
        if (lobby.getStatus() == LobbyStatus.IN_PROGRESS) {
            sessionManager.abortByLobbyId(lobbyId);
            lobbyManager.removeClosedLobby(lobbyId);
            broadcast(lobbyId, "GAME_ABORTED", "A player disconnected");
            clearLobbyReferences(lobbyId);
        } else {
            try {
                boolean creator = lobby.getCreatorId().equals(playerId);
                lobbyManager.leaveLobby(lobbyId, playerId);
                if (creator) {
                    broadcast(lobbyId, "LOBBY_CLOSED", "Lobby creator disconnected");
                    clearLobbyReferences(lobbyId);
                } else {
                    broadcast(lobbyId, "PLAYER_LEFT", playerId.toString());
                    lobbyManager.getLobby(lobbyId).ifPresent(updated -> {
                        ObjectNode update = message("LOBBY_UPDATED");
                        update.set("lobby", lobbyJson(updated));
                        broadcastNode(lobbyId, update);
                    });
                }
            } catch (RuntimeException exception) {
                LOGGER.log(Level.FINE, "Could not remove disconnected player", exception);
            }
        }
    }

    private void register(ClientConnection client, String name) throws IOException {
        if (client.getPlayerId() != null) {
            send(client, "ERROR", "This connection is already registered");
            return;
        }
        Player player = Player.create(name);
        client.setIdentity(player.getId(), player.getName());
        clients.put(player.getId(), client);
        ObjectNode response = message("REGISTERED");
        response.put("playerId", player.getId().toString());
        response.put("name", player.getName());
        client.send(response);
    }

    private void createLobby(ClientConnection client, JsonNode request) throws IOException {
        Player player = requirePlayer(client);
        if (client.getLobbyId() != null) {
            throw new IllegalStateException("Leave the current lobby first");
        }
        int maxPlayers = requiredInt(request, "maxPlayers");
        int rows = requiredInt(request, "rows");
        int columns = requiredInt(request, "columns");
        Lobby lobby = lobbyManager.createLobby(player, new GameConfig(maxPlayers, rows, columns));
        client.setLobbyId(lobby.getLobbyId());
        ObjectNode response = message("LOBBY_CREATED");
        response.put("lobbyId", lobby.getLobbyId().toString());
        response.set("lobby", lobbyJson(lobby));
        client.send(response);
    }

    private void joinLobby(ClientConnection client, UUID lobbyId) throws IOException {
        Player player = requirePlayer(client);
        if (client.getLobbyId() != null) {
            throw new IllegalStateException("Leave the current lobby first");
        }
        Lobby lobby = lobbyManager.joinLobby(lobbyId, player);
        client.setLobbyId(lobbyId);
        ObjectNode update = message("LOBBY_UPDATED");
        update.set("lobby", lobbyJson(lobby));
        broadcastNode(lobbyId, update);
    }

    private void leaveLobby(ClientConnection client) throws IOException {
        Player player = requirePlayer(client);
        UUID lobbyId = requireLobby(client);

        Lobby lobby = lobbyManager.getLobby(lobbyId)
                .orElseThrow(() -> new IllegalStateException("Lobby not found"));

        boolean creator = lobby.getCreatorId().equals(player.getId());

        lobbyManager.leaveLobby(lobbyId, player.getId());

        client.setLobbyId(null);
        send(client, "LEFT_LOBBY", "You left the lobby");

        if (creator) {
            sessionManager.abortByLobbyId(lobbyId);
            broadcast(lobbyId, "LOBBY_CLOSED", "Lobby creator left");
            clearLobbyReferences(lobbyId);
        } else {
            broadcast(lobbyId, "PLAYER_LEFT", player.getId().toString());

            lobbyManager.getLobby(lobbyId).ifPresent(updated -> {
                ObjectNode update = message("LOBBY_UPDATED");
                update.set("lobby", lobbyJson(updated));
                broadcastNode(lobbyId, update);
            });
        }
    }

    private void startGame(ClientConnection client) throws IOException {
        Player player = requirePlayer(client);
        UUID lobbyId = requireLobby(client);
        Lobby lobby = lobbyManager.startGame(lobbyId, player.getId());
        GameSession session = sessionManager.startSession(lobby);
        ObjectNode update = message("GAME_STARTED");
        update.set("session", sessionJson(session));
        broadcastNode(lobbyId, update);
    }

    private void makeMove(ClientConnection client, JsonNode request) throws IOException {
        Player player = requirePlayer(client);
        UUID lobbyId = requireLobby(client);
        GameSession session = sessionManager.getByLobbyId(lobbyId).orElseThrow(
                () -> new IllegalStateException("Game session not found"));

        if (!request.has("horizontal")
                || !request.get("horizontal").isBoolean()) {
            throw new IllegalArgumentException(
                    "Missing or invalid field: horizontal"
            );
        }
        boolean horizontal = request.get("horizontal").asBoolean();

        int row = requiredInt(request, "row");
        int column = requiredInt(request, "column");
        int claimed = session.makeMove(player.getId(), horizontal, row, column);
        ObjectNode update = message("GAME_UPDATED");
        update.put("claimedCells", claimed);
        update.set("session", sessionJson(session));
        broadcastNode(lobbyId, update);
        if (session.getStatus() == GameSessionStatus.FINISHED) {
            broadcast(lobbyId, "GAME_FINISHED", "All cells have been claimed");
            sessionManager.removeFinished(lobbyId);
            lobbyManager.removeClosedLobby(lobbyId);
            clearLobbyReferences(lobbyId);
        }
    }

    private void listLobbies(ClientConnection client) throws IOException {
        ObjectNode response = message("LOBBIES");
        ArrayNode array = response.putArray("items");
        for (Lobby lobby : lobbyManager.getLobbies()) {
            if (lobby.getStatus() == LobbyStatus.WAITING_FOR_PLAYERS) {
                array.add(lobbyJson(lobby));
            }
        }
        client.send(response);
    }

    private ObjectNode lobbyJson(Lobby lobby) {
        ObjectNode node = mapper.createObjectNode();
        node.put("lobbyId", lobby.getLobbyId().toString());
        node.put("creatorId", lobby.getCreatorId().toString());
        node.put("status", lobby.getStatus().name());
        node.put("maxPlayers", lobby.getConfig().getMaxPlayers());
        node.put("rows", lobby.getConfig().getRows());
        node.put("columns", lobby.getConfig().getColumns());
        ArrayNode players = node.putArray("players");
        lobby.getPlayers().forEach(player -> {
            ObjectNode item = players.addObject();
            item.put("id", player.getId().toString());
            item.put("name", player.getName());
        });
        return node;
    }

    private ObjectNode sessionJson(GameSession session) {
        GameState state = session.getGameState();
        GameBoard board = state.getBoard();
        ObjectNode node = mapper.createObjectNode();
        node.put("sessionId", session.getId().toString());
        node.put("lobbyId", session.getLobbyId().toString());
        node.put("status", session.getStatus().name());
        node.put("currentPlayerId", state.getCurrentPlayer().getId().toString());
        ArrayNode players = node.putArray("players");
        state.getPlayers().forEach(player -> {
            ObjectNode item = players.addObject();
            item.put("id", player.getId().toString());
            item.put("name", player.getName());
            item.put("score", state.getScore(player));
        });
        ArrayNode horizontal = node.putArray("horizontalLines");
        for (int r = 0; r <= board.getRows(); r++) {
            ArrayNode row = horizontal.addArray();
            for (int c = 0; c < board.getColumns(); c++) row.add(board.hasHorizontalLine(r, c));
        }
        ArrayNode vertical = node.putArray("verticalLines");
        for (int r = 0; r < board.getRows(); r++) {
            ArrayNode row = vertical.addArray();
            for (int c = 0; c <= board.getColumns(); c++) row.add(board.hasVerticalLine(r, c));
        }
        ArrayNode owners = node.putArray("cellOwners");
        for (int r = 0; r < board.getRows(); r++) {
            ArrayNode row = owners.addArray();
            for (int c = 0; c < board.getColumns(); c++) {
                Player owner = board.getCellOwner(r, c);
                if (owner == null) row.addNull();
                else row.add(owner.getId().toString());
            }
        }
        return node;
    }

    private Player requirePlayer(ClientConnection client) {
        UUID playerId = client.getPlayerId();
        if (playerId == null) throw new IllegalStateException("Register first");
        return clients.containsKey(playerId)
                ? findPlayerInLobby(client)
                : throwState("Client is not registered");
    }

    private Player findPlayerInLobby(ClientConnection client) {
        UUID lobbyId = client.getLobbyId();
        if (lobbyId != null) {
            Lobby lobby = lobbyManager.getLobby(lobbyId).orElse(null);
            if (lobby != null) {
                return lobby.getPlayers().stream()
                        .filter(p -> p.getId().equals(client.getPlayerId()))
                        .findFirst().orElseGet(() -> new Player(client.getPlayerId(), "Player"));
            }
        }
        return new Player(client.getPlayerId(), client.getPlayerName());
    }

    private UUID requireLobby(ClientConnection client) {
        if (client.getLobbyId() == null) throw new IllegalStateException("Join or create a lobby first");
        return client.getLobbyId();
    }

    private String requiredText(JsonNode node, String field) {
        if (!node.hasNonNull(field) || !node.get(field).isTextual()
                || node.get(field).asText().isBlank()) {
            throw new IllegalArgumentException("Missing or invalid field: " + field);
        }
        return node.get(field).asText();
    }

    private int requiredInt(JsonNode node, String field) {
        if (!node.has(field) || !node.get(field).canConvertToInt()) {
            throw new IllegalArgumentException("Missing or invalid field: " + field);
        }
        return node.get(field).asInt();
    }

    private Player throwState(String message) {
        throw new IllegalStateException(message);
    }

    private ObjectNode message(String type) {
        ObjectNode node = mapper.createObjectNode();
        node.put("type", type);
        return node;
    }

    private void send(ClientConnection client, String type, String text) throws IOException {
        ObjectNode node = message(type);
        node.put("message", text);
        client.send(node);
    }

    private void broadcast(UUID lobbyId, String type, String text) {
        ObjectNode node = message(type);
        node.put("message", text);
        broadcastNode(lobbyId, node);
    }

    private void broadcastNode(UUID lobbyId, ObjectNode node) {
        for (ClientConnection connection : clients.values()) {
            if (lobbyId.equals(connection.getLobbyId())) {
                try {
                    connection.send(node.deepCopy());
                } catch (IOException exception) {
                    LOGGER.log(Level.FINE, "Could not send update to client", exception);
                }
            }
        }
    }

    private void clearLobbyReferences(UUID lobbyId) {
        for (ClientConnection connection : clients.values()) {
            if (lobbyId.equals(connection.getLobbyId())) {
                connection.setLobbyId(null);
            }
        }
    }
}
