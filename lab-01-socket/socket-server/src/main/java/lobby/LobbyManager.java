package lobby;

import model.GameConfig;
import model.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class LobbyManager {
    private final Map<UUID, Lobby> lobbies = new ConcurrentHashMap<>();

    public Lobby createLobby(Player creator, GameConfig config) {
        Lobby lobby = Lobby.create(creator, config);
        lobbies.put(lobby.getLobbyId(), lobby);
        return lobby;
    }

    public Optional<Lobby> getLobby(UUID lobbyId) {
        return Optional.ofNullable(lobbies.get(Objects.requireNonNull(lobbyId)));
    }

    public Lobby joinLobby(UUID lobbyId, Player player) {
        Lobby lobby = findLobby(lobbyId);
        lobby.addPlayer(player);
        return lobby;
    }

    public void leaveLobby(UUID lobbyId, UUID playerId) {
        Lobby lobby = findLobby(lobbyId);
        if (lobby.removePlayer(playerId)) {
            lobbies.remove(lobbyId, lobby);
        }
    }

    public Lobby startGame(UUID lobbyId, UUID requesterId) {
        Lobby lobby = findLobby(lobbyId);
        lobby.start(requesterId);
        return lobby;
    }

    public void removeClosedLobby(UUID lobbyId) {
        Lobby lobby = lobbies.remove(lobbyId);
        if (lobby != null && lobby.getStatus() != LobbyStatus.CLOSED) {
            lobby.close();
        }
    }

    public Collection<Lobby> getLobbies() {
        return List.copyOf(lobbies.values());
    }

    private Lobby findLobby(UUID lobbyId) {
        Lobby lobby = lobbies.get(Objects.requireNonNull(lobbyId));
        if (lobby == null) {
            throw new NoSuchElementException("Lobby not found: " + lobbyId);
        }
        return lobby;
    }
}
