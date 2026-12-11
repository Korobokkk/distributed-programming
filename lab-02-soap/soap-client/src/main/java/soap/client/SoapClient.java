package soap.client;

import client.network.ClientTransport;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import protocol.Message;
import protocol.MessageType;
import soap.contract.SoapContract;
import org.w3c.dom.*;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * SOAP implementation of the GUI transport contract.
 * It exchanges SOAP 1.1 XML over HTTP; Message is only the GUI's internal event model.
 */
public final class SoapClient implements ClientTransport {
    private static final Logger LOGGER = Logger.getLogger(SoapClient.class.getName());
    private static final String SOAP = SoapContract.SOAP_NAMESPACE;
    private static final String NS = SoapContract.NAMESPACE;

    private final ExecutorService requests = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "soap-client-requests");
        thread.setDaemon(true);
        return thread;
    });
    private final ScheduledExecutorService poller = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "soap-client-polling");
        thread.setDaemon(true);
        return thread;
    });
    private final AtomicBoolean connected = new AtomicBoolean();
    private final AtomicBoolean pollInFlight = new AtomicBoolean();
    private volatile Consumer<Message> messageListener = ignored -> { };
    private volatile String endpoint;
    private volatile UUID playerId;
    private volatile ScheduledFuture<?> pollingTask;
    private volatile String lastLobbyState = "";
    private volatile String lastGameState = "";

    @Override
    public void connect(String host, int port, Consumer<Message> onMessage,
                        Consumer<Throwable> onDisconnect) throws IOException {
        if (connected.get()) throw new IllegalStateException("Already connected");
        if (host == null || host.isBlank() || port < 1 || port > 65535) {
            throw new IllegalArgumentException("Invalid SOAP server address");
        }
        endpoint = "http://" + host.trim() + ":" + port + SoapContract.ENDPOINT_PATH;
        messageListener = onMessage == null ? ignored -> { } : onMessage;
        playerId = null;
        lastLobbyState = "";
        lastGameState = "";
        connected.set(true);
        LOGGER.info(() -> "SOAP client configured for " + endpoint);
    }

    @Override
    public void send(Message message) throws IOException {
        if (!connected.get()) throw new IOException("Not connected to SOAP server");
        requests.execute(() -> {
            try {
                handleMessage(message);
            } catch (Exception exception) {
                LOGGER.log(Level.WARNING, "SOAP request failed", exception);
                emit(error(exception.getMessage()));
                if (message.getType() == MessageType.REGISTER && playerId == null) {
                    connected.set(false);
                }
            }
        });
    }

    private void handleMessage(Message message) throws Exception {
        switch (message.getType()) {
            case REGISTER -> {
                Document response = call("register", "name", message.text("name"));
                UUID registeredId = UUID.fromString(value(response, "playerId"));
                if (!connected.get()) {
                    call("disconnect", "playerId", registeredId.toString());
                    return;
                }
                playerId = registeredId;
                ObjectNode body = object("REGISTERED");
                body.put("playerId", playerId.toString());
                body.put("name", value(response, "name"));
                emit(new Message(MessageType.REGISTERED, body));
                startPolling();
            }
            case LIST_LOBBIES -> {
                Document response = call("listLobbies", "playerId", playerId.toString());
                ObjectNode body = object("LOBBIES");
                ArrayNode items = body.putArray("items");
                NodeList lobbies = response.getElementsByTagNameNS(NS, "lobby");
                for (int i = 0; i < lobbies.getLength(); i++) items.add(lobbyJson((Element) lobbies.item(i)));
                emit(new Message(MessageType.LOBBIES, body));
            }
            case CREATE_LOBBY -> {
                Document response = call("createLobby",
                        "playerId", playerId.toString(),
                        "maxPlayers", Integer.toString(message.integer("maxPlayers")),
                        "rows", Integer.toString(message.integer("rows")),
                        "columns", Integer.toString(message.integer("columns")));
                ObjectNode body = object("LOBBY_CREATED");
                ObjectNode lobby = lobbyJson(first(response, "lobby"));
                body.put("lobbyId", lobby.path("lobbyId").asText());
                body.set("lobby", lobby);
                emit(new Message(MessageType.LOBBY_CREATED, body));
            }
            case JOIN_LOBBY -> {
                Document response = call("joinLobby", "playerId", playerId.toString(),
                        "lobbyId", message.text("lobbyId"));
                ObjectNode body = object("LOBBY_UPDATED");
                body.set("lobby", lobbyJson(first(response, "lobby")));
                emit(new Message(MessageType.LOBBY_UPDATED, body));
            }
            case LEAVE_LOBBY -> {
                Document response = call("leaveLobby", "playerId", playerId.toString());
                emit(simple(MessageType.LEFT_LOBBY, value(response, "message")));
            }
            case START_GAME -> {
                Document response = call("startGame", "playerId", playerId.toString());
                ObjectNode body = object("GAME_STARTED");
                body.set("session", gameJson(first(response, "session")));
                emit(new Message(MessageType.GAME_STARTED, body));
            }
            case MAKE_MOVE -> {
                Document response = call("makeMove",
                        "playerId", playerId.toString(),
                        "horizontal", Boolean.toString(message.get("horizontal").asBoolean()),
                        "row", Integer.toString(message.integer("row")),
                        "column", Integer.toString(message.integer("column")));
                ObjectNode body = object("GAME_UPDATED");
                body.put("claimedCells", Integer.parseInt(value(response, "claimedCells")));
                body.set("session", gameJson(first(response, "session")));
                emit(new Message(MessageType.GAME_UPDATED, body));
            }
            case PING -> emit(simple(MessageType.PONG, "SOAP server is alive"));
            case QUIT -> {
                emit(simple(MessageType.BYE, "SOAP client disconnected"));
                close();
            }
            default -> emit(error("Unsupported SOAP client command: " + message.getType()));
        }
    }

    private void startPolling() {
        ScheduledFuture<?> previous = pollingTask;
        if (previous != null) previous.cancel(false);
        pollingTask = poller.scheduleWithFixedDelay(() -> {
            if (!connected.get() || playerId == null
                    || !pollInFlight.compareAndSet(false, true)) return;
            requests.execute(() -> {
                try {
                    Document response = call("poll", "playerId", playerId.toString());
                    String kind = value(response, "kind");
                    if ("LOBBY".equals(kind)) {
                        ObjectNode lobby = lobbyJson(first(response, "lobby"));
                        String fingerprint = lobby.toString();
                        if (!fingerprint.equals(lastLobbyState)) {
                            lastLobbyState = fingerprint;
                            ObjectNode body = object("LOBBY_UPDATED");
                            body.set("lobby", lobby);
                            emit(new Message(MessageType.LOBBY_UPDATED, body));
                        }
                    } else if ("GAME".equals(kind)) {
                        ObjectNode game = gameJson(first(response, "session"));
                        String fingerprint = game.toString();
                        if (!fingerprint.equals(lastGameState)) {
                            lastGameState = fingerprint;
                            ObjectNode body = object("GAME_UPDATED");
                            body.set("session", game);
                            emit(new Message(MessageType.GAME_UPDATED, body));
                        }
                    } else if ("NOTICE".equals(kind)) {
                        String type = value(response, "noticeType");
                        String message = value(response, "message");
                        MessageType messageType = MessageType.valueOf(type);
                        emit(simple(messageType, message));
                        lastLobbyState = "";
                        lastGameState = "";
                    }
                } catch (Exception exception) {
                    LOGGER.log(Level.FINE, "SOAP polling failed", exception);
                    // A transient HTTP failure does not immediately destroy the client session.
                } finally {
                    pollInFlight.set(false);
                }
            });
        }, 300, 500, TimeUnit.MILLISECONDS);
    }

    private Document call(String operation, String... fields) throws Exception {
        if (fields.length % 2 != 0) throw new IllegalArgumentException("SOAP fields must be name/value pairs");
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < fields.length; i += 2) {
            body.append("<tns:").append(fields[i]).append(">")
                    .append(escape(fields[i + 1])).append("</tns:").append(fields[i]).append(">");
        }
        String envelope = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<soap:Envelope xmlns:soap=\"" + SOAP + "\" xmlns:tns=\"" + NS + "\">"
                + "<soap:Body><tns:" + operation + ">" + body
                + "</tns:" + operation + "></soap:Body></soap:Envelope>";

        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(4000);
        connection.setReadTimeout(5000);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "text/xml; charset=utf-8");
        connection.setRequestProperty("SOAPAction", "\"" + NS + "/" + operation + "\"");
        byte[] bytes = envelope.getBytes(StandardCharsets.UTF_8);
        connection.setFixedLengthStreamingMode(bytes.length);
        try (OutputStream output = connection.getOutputStream()) {
            output.write(bytes);
        }
        int status = connection.getResponseCode();
        InputStream input = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
        if (input == null) throw new IOException("SOAP server returned HTTP " + status);
        Document document;
        try (input) { document = parse(input); }
        finally { connection.disconnect(); }
        NodeList faults = document.getElementsByTagNameNS(SOAP, "Fault");
        if (faults.getLength() > 0) {
            String fault = childText((Element) faults.item(0), "faultstring");
            throw new IOException(fault == null ? "SOAP Fault" : fault);
        }
        if (status >= 400) throw new IOException("SOAP server returned HTTP " + status);
        return document;
    }

    private static Document parse(InputStream input) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        return factory.newDocumentBuilder().parse(input);
    }

    private static String value(Document document, String name) throws IOException {
        NodeList nodes = document.getElementsByTagNameNS(NS, name);
        if (nodes.getLength() == 0) throw new IOException("Missing SOAP response field: " + name);
        return nodes.item(0).getTextContent();
    }

    private static Element first(Document document, String name) throws IOException {
        NodeList nodes = document.getElementsByTagNameNS(NS, name);
        if (nodes.getLength() == 0) throw new IOException("Missing SOAP response element: " + name);
        return (Element) nodes.item(0);
    }

    private static String childText(Element parent, String name) {
        NodeList nodes = parent.getElementsByTagNameNS("*", name);
        return nodes.getLength() == 0 ? null : nodes.item(0).getTextContent();
    }

    private static ObjectNode lobbyJson(Element lobby) {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        node.put("lobbyId", childText(lobby, "lobbyId"));
        node.put("creatorId", childText(lobby, "creatorId"));
        node.put("status", childText(lobby, "status"));
        node.put("maxPlayers", Integer.parseInt(childText(lobby, "maxPlayers")));
        node.put("rows", Integer.parseInt(childText(lobby, "rows")));
        node.put("columns", Integer.parseInt(childText(lobby, "columns")));
        ArrayNode players = node.putArray("players");
        NodeList playerNodes = lobby.getElementsByTagNameNS(NS, "player");
        for (int i = 0; i < playerNodes.getLength(); i++) {
            Element player = (Element) playerNodes.item(i);
            ObjectNode item = players.addObject();
            item.put("id", childText(player, "id"));
            item.put("name", childText(player, "name"));
        }
        return node;
    }

    private static ObjectNode gameJson(Element session) {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        node.put("sessionId", childText(session, "sessionId"));
        node.put("lobbyId", childText(session, "lobbyId"));
        node.put("status", childText(session, "status"));
        node.put("currentPlayerId", childText(session, "currentPlayerId"));

        ArrayNode players = node.putArray("players");
        NodeList playerNodes = session.getElementsByTagNameNS(NS, "player");
        for (int i = 0; i < playerNodes.getLength(); i++) {
            Element player = (Element) playerNodes.item(i);
            ObjectNode item = players.addObject();
            item.put("id", childText(player, "id"));
            item.put("name", childText(player, "name"));
            item.put("score", Integer.parseInt(childText(player, "score")));
        }
        node.set("horizontalLines", matrix(session, "horizontalLines", "line", false));
        node.set("verticalLines", matrix(session, "verticalLines", "line", false));
        node.set("cellOwners", matrix(session, "cellOwners", "owner", true));
        return node;
    }

    private static ArrayNode matrix(Element session, String matrixName, String itemName, boolean nullable) {
        ArrayNode result = JsonNodeFactory.instance.arrayNode();
        Element matrix = childElement(session, matrixName);
        NodeList rows = matrix.getElementsByTagNameNS(NS, "row");
        for (int r = 0; r < rows.getLength(); r++) {
            ArrayNode row = result.addArray();
            NodeList items = ((Element) rows.item(r)).getElementsByTagNameNS(NS, itemName);
            for (int c = 0; c < items.getLength(); c++) {
                String text = items.item(c).getTextContent();
                if (nullable && text.isBlank()) row.addNull();
                else if (nullable) row.add(text);
                else row.add(Boolean.parseBoolean(text));
            }
        }
        return result;
    }

    private static Element childElement(Element parent, String name) {
        NodeList nodes = parent.getElementsByTagNameNS(NS, name);
        return (Element) nodes.item(0);
    }

    private static ObjectNode object(String type) {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        node.put("type", type);
        return node;
    }

    private static Message simple(MessageType type, String text) {
        ObjectNode node = object(type.name());
        if (text != null) node.put("message", text);
        return new Message(type, node);
    }

    private static Message error(String text) {
        return simple(MessageType.ERROR, text == null ? "SOAP request failed" : text);
    }

    private void emit(Message message) {
        if (connected.get()) messageListener.accept(message);
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;");
    }

    @Override
    public void close() {
        if (!connected.getAndSet(false)) return;
        ScheduledFuture<?> task = pollingTask;
        if (task != null) task.cancel(false);
        UUID id = playerId;
        playerId = null;
        if (id != null) {
            requests.execute(() -> {
                try { call("disconnect", "playerId", id.toString()); }
                catch (Exception exception) { LOGGER.log(Level.FINE, "SOAP disconnect failed", exception); }
            });
        }
        LOGGER.info("SOAP client disconnected");
    }
}
