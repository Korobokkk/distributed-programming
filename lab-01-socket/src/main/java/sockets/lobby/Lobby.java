package sockets.lobby;

import model.GameConfig;
import model.Player;

import java.util.*;
import java.util.logging.Logger;

public class Lobby {

    private static final Logger LOGGER =
            Logger.getLogger(Lobby.class.getName());

    private final UUID Id;
    private final UUID CreatorId;
    private final GameConfig Config;

    private final Map<UUID, Player> Players = new LinkedHashMap<>();

    private LobbyStatus Status;

    public Lobby(UUID Id, Player Creator, GameConfig Config) {
        this.Id = Objects.requireNonNull(Id, "Lobby ID cannot be null");
        Objects.requireNonNull(Creator, "Creator not be Null");
        this.CreatorId = Objects.requireNonNull(Creator.getId(), "Creator.Id not be Null");
        this.Config = Objects.requireNonNull(Config, "Config not be Null");
        this.Players.put(Creator.getId(), Creator);
        setLobbyStatus(LobbyStatus.WAITING_FOR_PLAYERS);

        LOGGER.info(() -> "Created "+ toString());
    }

    public static Lobby create(Player creator, GameConfig config){
        return new Lobby(UUID.randomUUID(), creator, config);
    }

    private void setLobbyStatus(LobbyStatus status){
        this.Status = Objects.requireNonNull(status, "Status cannot be Null");
    }

    public UUID getLobbyId(){
        return this.Id;
    }

    public UUID getLobbyCreatorId(){
        return this.CreatorId;
    }

    public GameConfig getLobbyGameConfig(){
        return this.Config;
    }

    public synchronized LobbyStatus getLobbyStatus(){
        return this.Status;
    }

    public synchronized List<Player> getListPlayers(){
        return List.copyOf(Players.values());
    }

    public synchronized int getCurrCountPlayers(){
        return Players.size();
    }

    public synchronized boolean isFull(){
        return getCurrCountPlayers()>= Config.getMaxPlayers();
    }

    synchronized void addPlayer(Player player) {
        Objects.requireNonNull(player, "Player cannot be null");
        if (Status != LobbyStatus.WAITING_FOR_PLAYERS) {
            throw new IllegalStateException("Lobby is not accepting players");
        }

        if (Players.containsKey(player.getId())) {
            throw new IllegalArgumentException("Player already joined");
        }

        if (isFull()) {
            throw new IllegalStateException("Lobby is full");
        }

        Players.put(player.getId(), player);

        LOGGER.info(() -> "Player " + player.getId()
                + " joined lobby " + Id
                + ". Players count: " + Players.size());
    }

    synchronized boolean removePlayer(UUID playerId) {
        Objects.requireNonNull(playerId, "Player ID cannot be null");
        if (!Players.containsKey(playerId)) {
            throw new IllegalArgumentException("Player is not in lobby");
        }

        if (CreatorId.equals(playerId)) {
            Status = LobbyStatus.CLOSED;
            Players.clear();
            LOGGER.info(() -> "Lobby " + Id + " closed: creator left");
            return true;
        }

        Players.remove(playerId);
        LOGGER.info(() -> "Player " + playerId
                + " left lobby " + Id
                + ". Players count: " + Players.size());
        return false;
    }

    synchronized void start(UUID requesterId) {
        if (!CreatorId.equals(requesterId)) {
            throw new IllegalStateException(
                    "Only lobby creator can start the game"
            );
        }

        if (Status != LobbyStatus.WAITING_FOR_PLAYERS) {
            throw new IllegalStateException("Lobby cannot be started");
        }

        if (!isFull()) {
            throw new IllegalStateException(
                    "Not enough players to start the game"
            );
        }

        Status = LobbyStatus.IN_PROGRESS;
        LOGGER.info(() -> "Game started in lobby " + Id);
    }

    @Override
    public synchronized String toString() {
        return "Lobby{" + "id=" + Id + ", creatorId=" + CreatorId + ", config=" + Config + ", status=" + Status + ", players=" + Players.values() + '}';
    }

}
