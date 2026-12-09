package session;

import lobby.Lobby;
import lobby.LobbyStatus;
import model.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class GameSessionManager {
    private final Map<UUID, GameSession> sessionsByLobby = new ConcurrentHashMap<>();

    public GameSession startSession(Lobby lobby) {
        Objects.requireNonNull(lobby, "Lobby cannot be null");
        if (lobby.getStatus() != LobbyStatus.IN_PROGRESS) {
            throw new IllegalStateException("Lobby must be started before creating a session");
        }
        GameSession session = GameSession.create(
                lobby.getLobbyId(), lobby.getPlayers(), lobby.getConfig());
        GameSession previous = sessionsByLobby.putIfAbsent(lobby.getLobbyId(), session);
        if (previous != null) {
            throw new IllegalStateException("Session already exists for this lobby");
        }
        return session;
    }

    public Optional<GameSession> getByLobbyId(UUID lobbyId) {
        return Optional.ofNullable(sessionsByLobby.get(lobbyId));
    }

    public void abortByLobbyId(UUID lobbyId) {
        GameSession session = sessionsByLobby.remove(lobbyId);
        if (session != null) {
            session.abort();
        }
    }

    public void removeFinished(UUID lobbyId) {
        GameSession session = sessionsByLobby.get(lobbyId);
        if (session != null && session.getStatus() != GameSessionStatus.RUNNING) {
            sessionsByLobby.remove(lobbyId, session);
        }
    }
}
