package protocol.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.UUID;

public record LobbyDto(UUID lobbyId, UUID creatorId, String status,
                       int maxPlayers, int rows, int columns, List<PlayerDto> players) {
    public static LobbyDto fromJson(JsonNode node) {
        List<PlayerDto> players = new java.util.ArrayList<>();
        node.path("players").forEach(p -> players.add(PlayerDto.fromJson(p)));
        return new LobbyDto(UUID.fromString(node.path("lobbyId").asText()),
                UUID.fromString(node.path("creatorId").asText()), node.path("status").asText(),
                node.path("maxPlayers").asInt(), node.path("rows").asInt(),
                node.path("columns").asInt(), List.copyOf(players));
    }
}
