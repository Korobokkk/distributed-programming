package protocol;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;

/** Encodes one JSON object per line (JSON Lines framing is handled by the TCP layer). */
public final class MessageCodec {
    private final ObjectMapper mapper;

    public MessageCodec() { this(new ObjectMapper()); }
    public MessageCodec(ObjectMapper mapper) { this.mapper = mapper; }

    public String encode(Message message) throws IOException {
        return mapper.writeValueAsString(message.body());
    }

    public Message decode(String json) throws IOException {
        JsonNode node = mapper.readTree(json);
        if (node == null || !node.isObject() || !node.path("type").isTextual()) {
            throw new IOException("Message must be a JSON object with textual field 'type'");
        }
        MessageType type;
        try {
            type = MessageType.valueOf(node.path("type").asText());
        } catch (IllegalArgumentException exception) {
            throw new IOException("Unknown message type: " + node.path("type").asText(), exception);
        }
        return new Message(type, (ObjectNode) node);
    }

    public ObjectMapper getMapper() { return mapper; }
}
