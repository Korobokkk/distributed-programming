package sockets.lobby;

import model.GameConfig;
import model.Player;
import sockets.lobby.lobby.LobbyStatus;

import java.util.*;

public class Lobby {

    private final UUID id;
    private final Player creator;
    private final GameConfig config;

    private final Map<UUID, Player> players = new LinkedHashMap<>();

    private LobbyStatus status;

    Lobby(Player creator, GameConfig config) {
        this.id = UUID.randomUUID();
        this.creator = Objects.requireNonNull(creator);
        this.config = Objects.requireNonNull(config);

        this.players.put(creator.id(), creator);

        this.status = LobbyStatus.WAITING_FOR_PLAYERS;
    }

    public UUID getId() {
        return id;
    }

    public Player getCreator() {
        return creator;
    }

    public GameConfig getConfig() {
        return config;
    }

    public synchronized List<Player> getPlayers() {
        return List.copyOf(players.values());
    }

    public synchronized LobbyStatus getStatus() {
        return status;
    }

    public synchronized int getCurrentPlayers() {
        return players.size();
    }

    public synchronized boolean isFull() {
        return players.size() == config.maxPlayers();
    }

    synchronized void addPlayer(Player player) {
        if (status != LobbyStatus.WAITING_FOR_PLAYERS) {
            throw new IllegalStateException("Lobby is not accepting players");
        }

        if (players.containsKey(player.id())) {
            throw new IllegalArgumentException("Player already joined");
        }

        if (isFull()) {
            throw new IllegalStateException("Lobby is full");
        }

        players.put(player.id(), player);
    }

    synchronized boolean removePlayer(UUID playerId) {
        if (!players.containsKey(playerId)) {
            throw new IllegalArgumentException("Player is not in lobby");
        }

        if (creator.id().equals(playerId)) {
            status = LobbyStatus.CLOSED;
            players.clear();
            return true;
        }

        players.remove(playerId);
        return false;
    }

    synchronized void start(UUID requesterId) {
        if (!creator.id().equals(requesterId)) {
            throw new IllegalStateException(
                    "Only lobby creator can start the game"
            );
        }

        if (status != LobbyStatus.WAITING_FOR_PLAYERS) {
            throw new IllegalStateException("Lobby cannot be started");
        }

        if (!isFull()) {
            throw new IllegalStateException(
                    "Not enough players to start the game"
            );
        }

        status = LobbyStatus.IN_PROGRESS;
    }
}