package model;

import java.util.logging.Logger;

public class GameConfig{

    private static final Logger LOGGER =
            Logger.getLogger(GameConfig.class.getName());


    public static final int MIN_PLAYERS = 2;
        public static final int MAX_PLAYERS = 4;
        public static final int MIN_DIMENSION = 3;
        public static final int MAX_DIMENSION = 10;

        private int MaxPlayers;
        private int Rows;
        private int Columns;

    public GameConfig(int MaxPlayers, int Rows, int Columns) {
        setMaxPlayers(MaxPlayers);
        setBounds(Rows, Columns);

        LOGGER.info(() -> "Created " + this);
    }

    private void setMaxPlayers(int MaxPlayers){
        if (MaxPlayers < MIN_PLAYERS || MaxPlayers > MAX_PLAYERS) {
            throw new IllegalArgumentException(
                    "Player count must be between " + MAX_PLAYERS + " and " + MAX_PLAYERS
            );
        }
        this.MaxPlayers = MaxPlayers;
    }

    private void setBounds(int Rows, int Columns){

        if (Rows < MIN_DIMENSION || Rows > MAX_DIMENSION|| Columns < MIN_DIMENSION || Columns > MAX_DIMENSION){
            throw new IllegalArgumentException(
                    "Board dimensions must between " + MIN_DIMENSION +  " and "+ MAX_DIMENSION
            );
        }
        this.Rows = Rows;
        this.Columns= Columns;
    }

    public int getMaxPlayers(){
        return this.MaxPlayers;
    }

    public int getRows(){
        return this.Rows;
    }

    public int getColumns(){
        return this.Columns;
    }

    @Override
    public String toString() {
        return "GameConfig{" + "maxPlayers=" + getMaxPlayers() + ", rows=" + getRows() + ", columns=" + getColumns() + '}';
    }
}