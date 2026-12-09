package protocol.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Immutable client-side representation of the server-authoritative board snapshot. */
public record GameSnapshot(UUID sessionId, UUID lobbyId, String status, UUID currentPlayerId,
                           List<PlayerDto> players, boolean[][] horizontalLines,
                           boolean[][] verticalLines, UUID[][] cellOwners) {
    public static GameSnapshot fromJson(JsonNode node) {
        List<PlayerDto> players = new ArrayList<>();
        node.path("players").forEach(p -> players.add(PlayerDto.fromJson(p)));
        boolean[][] horizontal = booleans(node.path("horizontalLines"));
        boolean[][] vertical = booleans(node.path("verticalLines"));
        JsonNode ownersNode = node.path("cellOwners");
        UUID[][] owners = new UUID[ownersNode.size()][];
        for (int r = 0; r < ownersNode.size(); r++) {
            JsonNode row = ownersNode.get(r); owners[r] = new UUID[row.size()];
            for (int c = 0; c < row.size(); c++) {
                if (!row.get(c).isNull()) owners[r][c] = UUID.fromString(row.get(c).asText());
            }
        }
        return new GameSnapshot(UUID.fromString(node.path("sessionId").asText()),
                UUID.fromString(node.path("lobbyId").asText()), node.path("status").asText(),
                UUID.fromString(node.path("currentPlayerId").asText()), List.copyOf(players),
                horizontal, vertical, owners);
    }
    private static boolean[][] booleans(JsonNode node) {
        boolean[][] result = new boolean[node.size()][];
        for (int r = 0; r < node.size(); r++) {
            JsonNode row = node.get(r); result[r] = new boolean[row.size()];
            for (int c = 0; c < row.size(); c++) result[r][c] = row.get(c).asBoolean();
        }
        return result;
    }
    public int rows() { return cellOwners.length; }
    public int columns() { return cellOwners.length == 0 ? 0 : cellOwners[0].length; }
}
