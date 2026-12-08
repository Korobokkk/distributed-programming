package server;

import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.util.UUID;

interface ClientConnection {
    void send(ObjectNode message) throws IOException;
    UUID getPlayerId();
    String getPlayerName();
    UUID getLobbyId();
    void setIdentity(UUID playerId, String playerName);
    void setLobbyId(UUID lobbyId);
}
