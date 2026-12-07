package org.example.corridors.model;

public record GameConfig(
        int maxPlayers,
        int rows,
        int columns
) {

    public GameConfig {
        if (maxPlayers < 2 || maxPlayers > 4) {
            throw new IllegalArgumentException(
                    "Player count must be between 2 and 4"
            );
        }

        if (rows <= 0 || columns <= 0) {
            throw new IllegalArgumentException(
                    "Board dimensions must be positive"
            );
        }
    }
}