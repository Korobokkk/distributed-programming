package sockets.lobby;

import model.GameConfig;
import model.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class LobbyManager {

    private final Map<UUID, Lobby> lobbies = new ConcurrentHashMap<>();

    public Lobby createLobby(Player creator, GameConfig config) {

        Lobby lobby = new Lobby(creator, config);

        lobbies.put(lobby.getId(), lobby);

        return lobby;
    }

    public Optional<Lobby> getLobby(UUID lobbyId) {
        return Optional.ofNullable(lobbies.get(lobbyId));
    }

    public Lobby joinLobby(UUID lobbyId, Player player) {

        Lobby lobby = findLobby(lobbyId);

        lobby.addPlayer(player);

        return lobby;
    }

    public void leaveLobby(UUID lobbyId, UUID playerId) {

        Lobby lobby = findLobby(lobbyId);

        boolean closed = lobby.removePlayer(playerId);

        if (closed) {
            lobbies.remove(lobbyId, lobby);
        }
    }

    public Lobby startGame(UUID lobbyId, UUID requesterId) {

        Lobby lobby = findLobby(lobbyId);

        lobby.start(requesterId);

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
}