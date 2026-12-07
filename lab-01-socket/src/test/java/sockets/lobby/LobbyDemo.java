package sockets.lobby;

import model.GameConfig;
import model.Player;
import junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LobbyManagerTest {

    @Test
    void shouldCreateLobby() {
        LobbyManager manager = new LobbyManager();

        Player creator = Player.create("Player_1");
        GameConfig config = new GameConfig(2, 5, 5);

        Lobby lobby = manager.createLobby(creator, config);

        assertNotNull(lobby.getId());
        assertEquals(1, lobby.getCurrentPlayers());
        assertEquals(LobbyStatus.WAITING_FOR_PLAYERS, lobby.getStatus());
        assertEquals(creator, lobby.getCreator());
    }
}