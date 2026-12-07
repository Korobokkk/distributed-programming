package sockets.lobby;

import model.GameConfig;
import model.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

public class LobbyManager {

    private static final Logger LOGGER =
            Logger.getLogger(LobbyManager.class.getName());

    private final Map<UUID, Lobby> lobbies = new ConcurrentHashMap<>();

    public Lobby createLobby(Player creator, GameConfig config) {
        Lobby lobby = Lobby.create(creator, config);
        lobbies.put(lobby.getLobbyId(), lobby);
        LOGGER.info(() -> "Lobby registered: " + lobby.getLobbyId()
                + ". Total lobbies: " + lobbies.size());
        return lobby;
    }

    public Optional<Lobby> getLobby(UUID lobbyId) {
        return Optional.ofNullable(lobbies.get(lobbyId));
    }

    public Lobby joinLobby(UUID lobbyId, Player player) {
        Lobby lobby = findLobby(lobbyId);
        lobby.addPlayer(player);
        LOGGER.info(() -> "Player " + player.getId()
                + " joined lobby " + lobbyId);
        return lobby;
    }

    public void leaveLobby(UUID lobbyId, UUID playerId) {
        Lobby lobby = findLobby(lobbyId);
        boolean closed = lobby.removePlayer(playerId);
        if (closed) {
            lobbies.remove(lobbyId, lobby);
            LOGGER.info(() -> "Lobby removed from manager: " + lobbyId
                    + ". Total lobbies: " + lobbies.size());
        }
    }

    public Lobby startGame(UUID lobbyId, UUID requesterId) {
        Lobby lobby = findLobby(lobbyId);
        lobby.start(requesterId);
        LOGGER.info(() -> "Game start request accepted for lobby " + lobbyId);
        return lobby;
    }

    private Lobby findLobby(UUID lobbyId) {
        Lobby lobby = lobbies.get(lobbyId);
        if (lobby == null) {
            throw new NoSuchElementException(
                    "Lobby not found: " + lobbyId
            );
        }
        return lobby;
    }

    @Override
    public String toString() {
        return "LobbyManager{" + "lobbiesCount=" + lobbies.size() + ", lobbyIds=" + lobbies.keySet() + '}';
    }
}