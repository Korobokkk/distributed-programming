package model;

import java.util.Objects;
import java.util.UUID;
import java.util.logging.Logger;

public class Player{

    private static final Logger LOGGER =
            Logger.getLogger(Player.class.getName());

    private UUID Id;
    private String Name;

    public Player(UUID Id, String Name) {
        setId(Id);
        setName(Name);

        LOGGER.info(()-> "Created "+ this);
    }

    public static Player create(String name) {
        return new Player(UUID.randomUUID(), name);
    }

    private void setId(UUID Id){
        this.Id = Objects.requireNonNull(
                Id, "Player ID cannot be null"
        );
    }

    private void setName(String Name){
        if (Name == null || Name.isBlank()) {
            throw new IllegalArgumentException(
                    "Player name cannot be empty"
            );
        }
        this.Name = Name;
    }

    public UUID getId(){
        return this.Id;
    }

    public String getName(){
        return this.Name;
    }

    @Override
    public String toString(){
        return "Player{" + "id=" + getId() + ", name='" + getName() + '\'' + '}';
    }
}