package server;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

final class ClientHandler implements Runnable, ClientConnection {
    private static final Logger LOGGER = Logger.getLogger(ClientHandler.class.getName());

    private final Socket socket;
    private final ObjectMapper mapper;
    private final GameServer gameServer;
    private BufferedWriter writer;
    private UUID playerId;
    private String playerName;
    private UUID lobbyId;

    ClientHandler(Socket socket, ObjectMapper mapper, GameServer gameServer) {
        this.socket = socket;
        this.mapper = mapper;
        this.gameServer = gameServer;
    }

    @Override
    public void run() {
        try (socket;
             BufferedReader reader = new BufferedReader(new InputStreamReader(
                     socket.getInputStream(), StandardCharsets.UTF_8))) {
            writer = new BufferedWriter(new OutputStreamWriter(
                    socket.getOutputStream(), StandardCharsets.UTF_8));
            ObjectNode connected = mapper.createObjectNode();
            connected.put("type", "CONNECTED");
            connected.put("message", "TCP connection established. Send REGISTER to begin.");
            send(connected);

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                try {
                    JsonNode request = mapper.readTree(line);
                    if (request == null || !request.isObject()
                            || !request.path("type").isTextual()) {
                        sendError("Message must be a JSON object with string field 'type'");
                        continue;
                    }
                    try {
                        gameServer.handle(this, request);
                        if ("QUIT".equals(request.path("type").asText())) break;
                    } catch (RuntimeException | IOException exception) {
                        sendError(exception.getMessage() == null
                                ? "Request failed" : exception.getMessage());
                    }
                } catch (IOException exception) {
                    sendError("Invalid JSON message");
                }
            }
        } catch (IOException exception) {
            LOGGER.log(Level.FINE, "Client connection closed", exception);
        } finally {
            gameServer.disconnect(this);
        }
    }

    private void sendError(String text) throws IOException {
        ObjectNode node = mapper.createObjectNode();
        node.put("type", "ERROR");
        node.put("message", text);
        send(node);
    }

    @Override
    public synchronized void send(ObjectNode message) throws IOException {
        if (writer == null) return;
        writer.write(mapper.writeValueAsString(message));
        writer.newLine();
        writer.flush();
    }

    @Override public UUID getPlayerId() { return playerId; }
    @Override public String getPlayerName() { return playerName; }
    @Override public UUID getLobbyId() { return lobbyId; }
    @Override public void setIdentity(UUID id, String name) {
        playerId = id;
        playerName = name;
    }
    @Override public void setLobbyId(UUID id) { lobbyId = id; }
}
