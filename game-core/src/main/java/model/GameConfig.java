package model;

import java.util.logging.Logger;

public class GameConfig {

    private static final Logger LOGGER =
            Logger.getLogger(GameConfig.class.getName());

    public static final int MIN_PLAYERS = 2;
    public static final int MAX_PLAYERS = 4;

    public static final int MIN_DIMENSION = 3;
    public static final int MAX_DIMENSION = 10;

    private final int maxPlayers;
    private final int rows;
    private final int columns;

    public GameConfig(int maxPlayers, int rows, int columns) {
        if (maxPlayers < MIN_PLAYERS || maxPlayers > MAX_PLAYERS) {
            throw new IllegalArgumentException(
                    "Player count must be between "
                            + MIN_PLAYERS + " and " + MAX_PLAYERS
            );
        }

        if (rows < MIN_DIMENSION || rows > MAX_DIMENSION
                || columns < MIN_DIMENSION || columns > MAX_DIMENSION) {
            throw new IllegalArgumentException(
                    "Board dimensions must be between "
                            + MIN_DIMENSION + " and " + MAX_DIMENSION
            );
        }

        this.maxPlayers = maxPlayers;
        this.rows = rows;
        this.columns = columns;

        LOGGER.fine(() -> "Created " + this);
    }

    public int getMaxPlayers() {
        return maxPlayers;
    }

    public int getRows() {
        return rows;
    }

    public int getColumns() {
        return columns;
    }

    @Override
    public String toString() {
        return "GameConfig{" + "maxPlayers=" + getMaxPlayers() + ", rows=" + getRows() + ", columns=" + getColumns() + '}';
    }
}
