package sockets.lobby;

import java.util.logging.Logger;

import model.GameConfig;
import model.Player;
import src.lobby.Lobby;
import src.lobby.LobbyManager;

public class LobbyDemo {

    private static final Logger logger =
            Logger.getLogger(LobbyDemo.class.getName());

    public static void main(String[] args) {
        logger.info("Starting lobby demo");

        LobbyManager manager = new LobbyManager();

        Player p1 = Player.create("Player_1");
        Player p2 = Player.create("Player_2");

        GameConfig config = new GameConfig(2, 5, 5);

        Lobby lobby = manager.createLobby(p1, config);

        manager.joinLobby(lobby.getLobbyId(), p2);

        manager.startGame(lobby.getLobbyId(), p1.getId());

        logger.info("Lobby status: " + lobby.getLobbyStatus());
    }
}