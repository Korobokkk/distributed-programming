package model;

import java.util.Objects;
import java.util.UUID;
import java.util.logging.Logger;

public class Player {

    private static final Logger LOGGER =
            Logger.getLogger(Player.class.getName());

    private final UUID id;
    private final String name;

    public Player(UUID id, String name) {
        this.id = Objects.requireNonNull(id, "Player ID cannot be null");

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Player name cannot be empty");
        }

        this.name = name.trim();
        LOGGER.fine(() -> "Created " + this);
    }

    public static Player create(String name) {
        return new Player(UUID.randomUUID(), name);
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    @Override
    public String toString() {
        return "Player{" + "id=" + getId() + ", name='" + getName() + '\'' + '}';
    }
}
