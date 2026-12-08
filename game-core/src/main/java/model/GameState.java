package model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class GameState {

    private final GameBoard board;
    private final List<Player> players;

    private int currentPlayerIndex;
    private GameStatus status;

    public GameState(GameConfig config, List<Player> players) {
        Objects.requireNonNull(config, "Game config cannot be null");
        Objects.requireNonNull(players, "Players cannot be null");

        if (players.size() < GameConfig.MIN_PLAYERS
                || players.size() > config.getMaxPlayers()) {
            throw new IllegalArgumentException("Invalid number of players");
        }

        Set<Object> playerIds = new HashSet<>();

        for (Player player : players) {
            Objects.requireNonNull(player, "Player cannot be null");

            if (!playerIds.add(player.getId())) {
                throw new IllegalArgumentException("Duplicate player ID");
            }
        }

        this.board = new GameBoard(config);
        this.players = Collections.unmodifiableList(new ArrayList<>(players));
        this.currentPlayerIndex = 0;
        this.status = GameStatus.IN_PROGRESS;
    }

    public GameBoard getBoard() {
        return board;
    }

    public List<Player> getPlayers() {
        return players;
    }

    public Player getCurrentPlayer() {
        return players.get(currentPlayerIndex);
    }

    public int getCurrentPlayerIndex() {
        return currentPlayerIndex;
    }

    public GameStatus getStatus() {
        return status;
    }

    public void nextTurn() {
        if (status != GameStatus.IN_PROGRESS) {
            throw new IllegalStateException("Game is already finished");
        }

        currentPlayerIndex = (currentPlayerIndex + 1) % players.size();
    }

    public void finish() {
        status = GameStatus.FINISHED;
    }

    public int getScore(Player player) {
        Objects.requireNonNull(player, "Player cannot be null");

        if (players.stream().noneMatch(p -> p.getId().equals(player.getId()))) {
            throw new IllegalArgumentException("Player does not belong to this game");
        }

        int score = 0;

        for (int row = 0; row < board.getRows(); row++) {
            for (int column = 0; column < board.getColumns(); column++) {
                Player owner = board.getCellOwner(row, column);

                if (owner != null && owner.getId().equals(player.getId())) {
                    score++;
                }
            }
        }

        return score;
    }

    public List<Player> getWinners() {
        if (status != GameStatus.FINISHED) {
            throw new IllegalStateException("Game is not finished");
        }

        int maxScore = -1;
        List<Player> winners = new ArrayList<>();

        for (Player player : players) {
            int score = getScore(player);

            if (score > maxScore) {
                maxScore = score;
                winners.clear();
                winners.add(player);
            } else if (score == maxScore) {
                winners.add(player);
            }
        }

        return Collections.unmodifiableList(winners);
    }
}
