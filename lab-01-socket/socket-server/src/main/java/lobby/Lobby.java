package lobby;

import model.GameConfig;
import model.Player;

import java.util.*;

public final class Lobby {
    private final UUID id;
    private final UUID creatorId;
    private final GameConfig config;
    private final Map<UUID, Player> players = new LinkedHashMap<>();
    private LobbyStatus status = LobbyStatus.WAITING_FOR_PLAYERS;

    public Lobby(UUID id, Player creator, GameConfig config) {
        this.id = Objects.requireNonNull(id, "Lobby id cannot be null");
        Objects.requireNonNull(creator, "Creator cannot be null");
        this.creatorId = creator.getId();
        this.config = Objects.requireNonNull(config, "Config cannot be null");
        players.put(creator.getId(), creator);
    }

    public static Lobby create(Player creator, GameConfig config) {
        return new Lobby(UUID.randomUUID(), creator, config);
    }

    public UUID getLobbyId() { return id; }
    public UUID getCreatorId() { return creatorId; }
    public GameConfig getConfig() { return config; }

    public synchronized LobbyStatus getStatus() { return status; }
    public synchronized List<Player> getPlayers() {
        return List.copyOf(players.values());
    }
    public synchronized int getPlayerCount() { return players.size(); }
    public synchronized boolean isFull() {
        return players.size() >= config.getMaxPlayers();
    }

    public synchronized void addPlayer(Player player) {
        Objects.requireNonNull(player, "Player cannot be null");
        ensureWaiting();
        if (players.containsKey(player.getId())) {
            throw new IllegalArgumentException("Player already joined");
        }
        if (isFull()) {
            throw new IllegalStateException("Lobby is full");
        }
        players.put(player.getId(), player);
    }

    public synchronized boolean removePlayer(UUID playerId) {
        Objects.requireNonNull(playerId, "Player id cannot be null");
        ensureWaiting();
        if (!players.containsKey(playerId)) {
            throw new IllegalArgumentException("Player is not in lobby");
        }
        if (creatorId.equals(playerId)) {
            close();
            return true;
        }
        players.remove(playerId);
        return false;
    }

    public synchronized void start(UUID requesterId) {
        Objects.requireNonNull(requesterId, "Requester id cannot be null");
        ensureWaiting();
        if (!creatorId.equals(requesterId)) {
            throw new IllegalStateException("Only lobby creator can start the game");
        }
        if (players.size() < GameConfig.MIN_PLAYERS) {
            throw new IllegalStateException("At least two players are required");
        }
        status = LobbyStatus.IN_PROGRESS;
    }

    public synchronized void close() {
        status = LobbyStatus.CLOSED;
        players.clear();
    }

    private void ensureWaiting() {
        if (status != LobbyStatus.WAITING_FOR_PLAYERS) {
            throw new IllegalStateException("Lobby is not waiting for players");
        }
    }

    @Override
    public synchronized String toString() {
        return "Lobby{id=" + id + ", creatorId=" + creatorId
                + ", status=" + status + ", players=" + players.values() + '}';
    }
}
