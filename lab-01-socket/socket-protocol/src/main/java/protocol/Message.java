package protocol;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.Objects;

/** A protocol message. Payload fields are kept at the JSON root for server compatibility. */
public final class Message {
    private final MessageType type;
    private final ObjectNode body;

    public Message(MessageType type, ObjectNode body) {
        this.type = Objects.requireNonNull(type, "Message type cannot be null");
        this.body = Objects.requireNonNull(body, "Message body cannot be null").deepCopy();
        this.body.put("type", type.name());
    }

    public MessageType getType() { return type; }
    public JsonNode get(String field) { return body.get(field); }
    public JsonNode body() { return body.deepCopy(); }
    public String text(String field) { return body.path(field).asText(null); }
    public int integer(String field) { return body.path(field).asInt(); }
    public boolean has(String field) { return body.has(field); }
}
