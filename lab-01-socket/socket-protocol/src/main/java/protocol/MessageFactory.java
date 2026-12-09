package protocol;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.UUID;

/** Factory for client requests. Field names intentionally match the current server API. */
public final class MessageFactory {
    private MessageFactory() { }

    private static Message create(MessageType type) {
        return new Message(type, JsonNodeFactory.instance.objectNode());
    }
    public static Message register(String name) {
        ObjectNode node = JsonNodeFactory.instance.objectNode(); node.put("name", name);
        return new Message(MessageType.REGISTER, node);
    }
    public static Message createLobby(int maxPlayers, int rows, int columns) {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        node.put("maxPlayers", maxPlayers); node.put("rows", rows); node.put("columns", columns);
        return new Message(MessageType.CREATE_LOBBY, node);
    }
    public static Message joinLobby(UUID lobbyId) {
        ObjectNode node = JsonNodeFactory.instance.objectNode(); node.put("lobbyId", lobbyId.toString());
        return new Message(MessageType.JOIN_LOBBY, node);
    }
    public static Message makeMove(boolean horizontal, int row, int column) {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        node.put("horizontal", horizontal); node.put("row", row); node.put("column", column);
        return new Message(MessageType.MAKE_MOVE, node);
    }
    public static Message simple(MessageType type) {
        if (type != MessageType.LEAVE_LOBBY && type != MessageType.START_GAME
                && type != MessageType.LIST_LOBBIES && type != MessageType.PING
                && type != MessageType.QUIT) throw new IllegalArgumentException("Not a parameterless request: " + type);
        return create(type);
    }
}
