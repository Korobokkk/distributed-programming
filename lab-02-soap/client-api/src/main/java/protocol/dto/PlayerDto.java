package protocol.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.UUID;

public record PlayerDto(UUID id, String name, int score) {
    public static PlayerDto fromJson(JsonNode node) {
        return new PlayerDto(UUID.fromString(node.path("id").asText()),
                node.path("name").asText(), node.path("score").asInt(0));
    }
}
