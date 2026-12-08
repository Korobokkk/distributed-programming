package session;

import logic.GameLogic;
import model.GameState;
import model.GameStatus;
import model.Player;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class GameSession {
    private final UUID id;
    private final UUID lobbyId;
    private final GameState gameState;
    private final GameLogic gameLogic;
    private final Instant startedAt;
    private GameSessionStatus status;

    public GameSession(UUID id, UUID lobbyId, GameState gameState, GameLogic gameLogic) {
        this.id = Objects.requireNonNull(id, "Session id cannot be null");
        this.lobbyId = Objects.requireNonNull(lobbyId, "Lobby id cannot be null");
        this.gameState = Objects.requireNonNull(gameState, "Game state cannot be null");
        this.gameLogic = Objects.requireNonNull(gameLogic, "Game logic cannot be null");
        this.startedAt = Instant.now();
        this.status = GameSessionStatus.RUNNING;
    }

    public static GameSession create(UUID lobbyId, List<Player> players,
                                     model.GameConfig config) {
        return new GameSession(UUID.randomUUID(), lobbyId,
                new GameState(config, players), new GameLogic());
    }

    public UUID getId() { return id; }
    public UUID getLobbyId() { return lobbyId; }
    public Instant getStartedAt() { return startedAt; }

    public synchronized GameSessionStatus getStatus() { return status; }
    public synchronized GameState getGameState() { return gameState; }

    public synchronized int makeMove(UUID playerId, boolean horizontal,
                                      int row, int column) {
        ensureRunning();
        Objects.requireNonNull(playerId, "Player id cannot be null");

        Player currentPlayer = gameState.getCurrentPlayer();
        if (!currentPlayer.getId().equals(playerId)) {
            throw new IllegalStateException("It is not this player's turn");
        }

        int claimed = gameLogic.makeMove(gameState, horizontal, row, column);
        if (gameState.getStatus() == GameStatus.FINISHED) {
            status = GameSessionStatus.FINISHED;
        }
        return claimed;
    }

    public synchronized void abort() {
        if (status == GameSessionStatus.RUNNING) {
            status = GameSessionStatus.ABORTED;
            gameState.finish();
        }
    }

    private void ensureRunning() {
        if (status != GameSessionStatus.RUNNING) {
            throw new IllegalStateException("Game session is not running");
        }
    }
}
