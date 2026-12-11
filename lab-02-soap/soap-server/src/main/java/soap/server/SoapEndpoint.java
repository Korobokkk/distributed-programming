package soap.server;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import org.w3c.dom.*;
import soap.contract.SoapContract;
import soap.server.domain.SoapGameService;
import soap.server.domain.SoapGameService.GameSession;
import soap.server.domain.SoapGameService.Lobby;
import soap.server.domain.SoapGameService.MoveResult;
import soap.server.domain.SoapGameService.PollResult;
import model.GameBoard;
import model.GameState;
import model.Player;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Minimal SOAP 1.1 document/literal endpoint implemented with JDK XML and HTTP APIs. */
final class SoapEndpoint implements HttpHandler {
    private static final Logger LOGGER = Logger.getLogger(SoapEndpoint.class.getName());
    private static final String SOAP = SoapContract.SOAP_NAMESPACE;
    private static final String NS = SoapContract.NAMESPACE;
    private final SoapGameService service;

    SoapEndpoint(SoapGameService service) { this.service = service; }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            if ("GET".equalsIgnoreCase(exchange.getRequestMethod())
                    && (exchange.getRequestURI().getRawQuery() != null
                    || exchange.getRequestURI().getPath().endsWith("wsdl"))) {
                send(exchange, 200, "text/xml; charset=utf-8", wsdl(exchange.getLocalAddress().getPort()));
                return;
            }
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                send(exchange, 405, "text/plain; charset=utf-8", "POST SOAP requests to this endpoint.");
                return;
            }
            Document request = parse(exchange.getRequestBody());
            Element body = firstElement(request.getDocumentElement(), "Body", SOAP);
            Element operation = firstChildElement(body);
            if (operation == null) throw new IllegalArgumentException("SOAP Body is empty");
            String operationName = operation.getLocalName();

            Document response = newDocument();
            Element envelope = response.createElementNS(SOAP, "soap:Envelope");
            envelope.setAttributeNS("http://www.w3.org/2000/xmlns/", "xmlns:soap", SOAP);
            envelope.setAttributeNS("http://www.w3.org/2000/xmlns/", "xmlns:tns", NS);
            response.appendChild(envelope);
            Element responseBody = response.createElementNS(SOAP, "soap:Body");
            envelope.appendChild(responseBody);
            Element result = response.createElementNS(NS, "tns:" + operationName + "Response");
            responseBody.appendChild(result);

            dispatch(operationName, operation, result, response);
            send(exchange, 200, "text/xml; charset=utf-8", serialize(response));
        } catch (Exception exception) {
            LOGGER.log(Level.WARNING, "SOAP request failed: {0}", exception.getMessage());
            send(exchange, 500, "text/xml; charset=utf-8",
                    fault(exception.getMessage() == null ? "Request failed" : exception.getMessage()));
        } finally {
            exchange.close();
        }
    }

    private void dispatch(String operation, Element request, Element response, Document document) {
        switch (operation) {
            case "register" -> {
                Player player = service.register(text(request, "name"));
                addText(document, response, "playerId", player.getId().toString());
                addText(document, response, "name", player.getName());
            }
            case "listLobbies" -> {
                Element items = child(document, response, "items");
                for (Lobby lobby : service.listLobbies(uuid(request, "playerId"))) {
                    writeLobby(document, items, lobby);
                }
            }
            case "createLobby" -> writeLobby(document, response,
                    service.createLobby(uuid(request, "playerId"), integer(request, "maxPlayers"),
                            integer(request, "rows"), integer(request, "columns")));
            case "joinLobby" -> writeLobby(document, response,
                    service.joinLobby(uuid(request, "playerId"), uuid(request, "lobbyId")));
            case "leaveLobby" -> {
                service.leaveLobby(uuid(request, "playerId"));
                addText(document, response, "message", "You left the lobby");
            }
            case "startGame" -> writeGame(document, response, service.startGame(uuid(request, "playerId")));
            case "makeMove" -> {
                MoveResult move = service.makeMove(uuid(request, "playerId"),
                        Boolean.parseBoolean(text(request, "horizontal")),
                        integer(request, "row"), integer(request, "column"));
                addText(document, response, "claimedCells", Integer.toString(move.claimedCells()));
                writeGame(document, response, move.session());
            }
            case "poll" -> {
                PollResult poll = service.poll(uuid(request, "playerId"));
                addText(document, response, "kind", poll.kind);
                if (poll.lobby != null) writeLobby(document, response, poll.lobby);
                if (poll.game != null) writeGame(document, response, poll.game);
                if (poll.noticeType != null) {
                    addText(document, response, "noticeType", poll.noticeType);
                    addText(document, response, "message", poll.message);
                }
            }
            case "disconnect" -> service.disconnect(uuid(request, "playerId"));
            default -> throw new IllegalArgumentException("Unknown SOAP operation: " + operation);
        }
    }

    private void writeLobby(Document document, Element parent, Lobby lobby) {
        Element node = child(document, parent, "lobby");
        addText(document, node, "lobbyId", lobby.getId().toString());
        addText(document, node, "creatorId", lobby.getCreatorId().toString());
        addText(document, node, "status", lobby.getStatus().name());
        addText(document, node, "maxPlayers", Integer.toString(lobby.getConfig().getMaxPlayers()));
        addText(document, node, "rows", Integer.toString(lobby.getConfig().getRows()));
        addText(document, node, "columns", Integer.toString(lobby.getConfig().getColumns()));
        Element players = child(document, node, "players");
        for (Player player : lobby.getPlayers()) {
            Element item = child(document, players, "player");
            addText(document, item, "id", player.getId().toString());
            addText(document, item, "name", player.getName());
        }
    }

    private void writeGame(Document document, Element parent, GameSession session) {
        GameState state = session.getState();
        GameBoard board = state.getBoard();
        Element node = child(document, parent, "session");
        addText(document, node, "sessionId", session.getId().toString());
        addText(document, node, "lobbyId", session.getLobbyId().toString());
        addText(document, node, "status", state.getStatus().name());
        addText(document, node, "currentPlayerId", state.getCurrentPlayer().getId().toString());

        Element players = child(document, node, "players");
        for (Player player : state.getPlayers()) {
            Element item = child(document, players, "player");
            addText(document, item, "id", player.getId().toString());
            addText(document, item, "name", player.getName());
            addText(document, item, "score", Integer.toString(state.getScore(player)));
        }

        Element horizontal = child(document, node, "horizontalLines");
        for (int row = 0; row <= board.getRows(); row++) {
            Element rowElement = child(document, horizontal, "row");
            for (int column = 0; column < board.getColumns(); column++) {
                addText(document, rowElement, "line", Boolean.toString(board.hasHorizontalLine(row, column)));
            }
        }
        Element vertical = child(document, node, "verticalLines");
        for (int row = 0; row < board.getRows(); row++) {
            Element rowElement = child(document, vertical, "row");
            for (int column = 0; column <= board.getColumns(); column++) {
                addText(document, rowElement, "line", Boolean.toString(board.hasVerticalLine(row, column)));
            }
        }
        Element owners = child(document, node, "cellOwners");
        for (int row = 0; row < board.getRows(); row++) {
            Element rowElement = child(document, owners, "row");
            for (int column = 0; column < board.getColumns(); column++) {
                Player owner = board.getCellOwner(row, column);
                addText(document, rowElement, "owner", owner == null ? "" : owner.getId().toString());
            }
        }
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

    private static Document newDocument() throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        return factory.newDocumentBuilder().newDocument();
    }

    private static Element firstElement(Element parent, String localName, String namespace) {
        NodeList nodes = parent.getElementsByTagNameNS(namespace, localName);
        if (nodes.getLength() == 0) throw new IllegalArgumentException("Missing SOAP " + localName);
        return (Element) nodes.item(0);
    }

    private static Element firstChildElement(Element parent) {
        Node child = parent.getFirstChild();
        while (child != null && !(child instanceof Element)) child = child.getNextSibling();
        return (Element) child;
    }

    private static String text(Element parent, String name) {
        NodeList nodes = parent.getElementsByTagNameNS("*", name);
        if (nodes.getLength() == 0) throw new IllegalArgumentException("Missing field: " + name);
        return nodes.item(0).getTextContent();
    }

    private static int integer(Element parent, String name) {
        try { return Integer.parseInt(text(parent, name)); }
        catch (NumberFormatException exception) { throw new IllegalArgumentException("Invalid integer field: " + name); }
    }

    private static UUID uuid(Element parent, String name) {
        try { return UUID.fromString(text(parent, name)); }
        catch (IllegalArgumentException exception) { throw new IllegalArgumentException("Invalid UUID field: " + name); }
    }

    private static Element child(Document document, Element parent, String name) {
        Element element = document.createElementNS(NS, "tns:" + name);
        parent.appendChild(element);
        return element;
    }

    private static void addText(Document document, Element parent, String name, String value) {
        child(document, parent, name).setTextContent(value == null ? "" : value);
    }

    private static String serialize(Document document) throws Exception {
        TransformerFactory factory = TransformerFactory.newInstance();
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
        var transformer = factory.newTransformer();
        transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
        transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no");
        transformer.setOutputProperty(OutputKeys.INDENT, "yes");
        StringWriter writer = new StringWriter();
        transformer.transform(new DOMSource(document), new StreamResult(writer));
        return writer.toString();
    }

    private static String fault(String message) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<soap:Envelope xmlns:soap=\"" + SOAP + "\"><soap:Body>"
                + "<soap:Fault><faultcode>soap:Server</faultcode><faultstring>"
                + escape(message) + "</faultstring></soap:Fault></soap:Body></soap:Envelope>";
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;");
    }

    private static void send(HttpExchange exchange, int status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    private static String wsdl(int port) {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <definitions xmlns="http://schemas.xmlsoap.org/wsdl/"
                             xmlns:soap="http://schemas.xmlsoap.org/wsdl/soap/"
                             xmlns:tns="urn:corridors:soap"
                             xmlns:xsd="http://www.w3.org/2001/XMLSchema"
                             targetNamespace="urn:corridors:soap" name="CorridorsService">
                  <types><xsd:schema xmlns:tns="urn:corridors:soap" targetNamespace="urn:corridors:soap" elementFormDefault="qualified">
                    %s
                  </xsd:schema></types>
                  %s
                  <portType name="CorridorsPortType">%s</portType>
                  <binding name="CorridorsSoapBinding" type="tns:CorridorsPortType">
                    <soap:binding style="document" transport="http://schemas.xmlsoap.org/soap/http"/>
                    %s
                  </binding>
                  <service name="CorridorsService"><port name="CorridorsPort" binding="tns:CorridorsSoapBinding">
                    <soap:address location="http://localhost:8080/soap"/>
                  </port></service>
                </definitions>
                """.formatted(wsdlElements(), wsdlMessages(), wsdlPortOperations(), wsdlBindingOperations())
                .replace("http://localhost:8080/soap", "http://localhost:" + port + "/soap");
    }

    private static String wsdlElements() {
        StringBuilder xml = new StringBuilder("""
                <xsd:complexType name="EmptyType"><xsd:sequence/></xsd:complexType>
                <xsd:complexType name="NameRequestType"><xsd:sequence>
                  <xsd:element name="name" type="xsd:string"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="PlayerRequestType"><xsd:sequence>
                  <xsd:element name="playerId" type="xsd:string"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="CreateLobbyRequestType"><xsd:sequence>
                  <xsd:element name="playerId" type="xsd:string"/>
                  <xsd:element name="maxPlayers" type="xsd:int"/>
                  <xsd:element name="rows" type="xsd:int"/>
                  <xsd:element name="columns" type="xsd:int"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="JoinLobbyRequestType"><xsd:sequence>
                  <xsd:element name="playerId" type="xsd:string"/>
                  <xsd:element name="lobbyId" type="xsd:string"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="MoveRequestType"><xsd:sequence>
                  <xsd:element name="playerId" type="xsd:string"/>
                  <xsd:element name="horizontal" type="xsd:boolean"/>
                  <xsd:element name="row" type="xsd:int"/>
                  <xsd:element name="column" type="xsd:int"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="RegisterResponseType"><xsd:sequence>
                  <xsd:element name="playerId" type="xsd:string"/>
                  <xsd:element name="name" type="xsd:string"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="MessageResponseType"><xsd:sequence>
                  <xsd:element name="message" type="xsd:string"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="PlayerType"><xsd:sequence>
                  <xsd:element name="id" type="xsd:string"/>
                  <xsd:element name="name" type="xsd:string"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="PlayerListType"><xsd:sequence>
                  <xsd:element name="player" type="tns:PlayerType" minOccurs="0" maxOccurs="unbounded"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="LobbyType"><xsd:sequence>
                  <xsd:element name="lobbyId" type="xsd:string"/>
                  <xsd:element name="creatorId" type="xsd:string"/>
                  <xsd:element name="status" type="xsd:string"/>
                  <xsd:element name="maxPlayers" type="xsd:int"/>
                  <xsd:element name="rows" type="xsd:int"/>
                  <xsd:element name="columns" type="xsd:int"/>
                  <xsd:element name="players" type="tns:PlayerListType"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="LobbyListType"><xsd:sequence>
                  <xsd:element name="lobby" type="tns:LobbyType" minOccurs="0" maxOccurs="unbounded"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="BooleanRowType"><xsd:sequence>
                  <xsd:element name="line" type="xsd:boolean" minOccurs="0" maxOccurs="unbounded"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="BooleanMatrixType"><xsd:sequence>
                  <xsd:element name="row" type="tns:BooleanRowType" minOccurs="0" maxOccurs="unbounded"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="OwnerRowType"><xsd:sequence>
                  <xsd:element name="owner" type="xsd:string" minOccurs="0" maxOccurs="unbounded"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="OwnerMatrixType"><xsd:sequence>
                  <xsd:element name="row" type="tns:OwnerRowType" minOccurs="0" maxOccurs="unbounded"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="PlayerScoreType"><xsd:sequence>
                  <xsd:element name="id" type="xsd:string"/>
                  <xsd:element name="name" type="xsd:string"/>
                  <xsd:element name="score" type="xsd:int"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="PlayerScoreListType"><xsd:sequence>
                  <xsd:element name="player" type="tns:PlayerScoreType" minOccurs="0" maxOccurs="unbounded"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="GameSessionType"><xsd:sequence>
                  <xsd:element name="sessionId" type="xsd:string"/>
                  <xsd:element name="lobbyId" type="xsd:string"/>
                  <xsd:element name="status" type="xsd:string"/>
                  <xsd:element name="currentPlayerId" type="xsd:string"/>
                  <xsd:element name="players" type="tns:PlayerScoreListType"/>
                  <xsd:element name="horizontalLines" type="tns:BooleanMatrixType"/>
                  <xsd:element name="verticalLines" type="tns:BooleanMatrixType"/>
                  <xsd:element name="cellOwners" type="tns:OwnerMatrixType"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="LobbyResponseType"><xsd:sequence>
                  <xsd:element name="lobby" type="tns:LobbyType"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="LobbyListResponseType"><xsd:sequence>
                  <xsd:element name="items" type="tns:LobbyListType"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="GameResponseType"><xsd:sequence>
                  <xsd:element name="session" type="tns:GameSessionType"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="MoveResponseType"><xsd:sequence>
                  <xsd:element name="claimedCells" type="xsd:int"/>
                  <xsd:element name="session" type="tns:GameSessionType"/>
                </xsd:sequence></xsd:complexType>
                <xsd:complexType name="PollResponseType"><xsd:sequence>
                  <xsd:element name="kind" type="xsd:string"/>
                  <xsd:element name="lobby" type="tns:LobbyType" minOccurs="0"/>
                  <xsd:element name="session" type="tns:GameSessionType" minOccurs="0"/>
                  <xsd:element name="noticeType" type="xsd:string" minOccurs="0"/>
                  <xsd:element name="message" type="xsd:string" minOccurs="0"/>
                </xsd:sequence></xsd:complexType>
                """);
        String[][] elements = {
                {"register", "NameRequestType"}, {"registerResponse", "RegisterResponseType"},
                {"listLobbies", "PlayerRequestType"}, {"listLobbiesResponse", "LobbyListResponseType"},
                {"createLobby", "CreateLobbyRequestType"}, {"createLobbyResponse", "LobbyResponseType"},
                {"joinLobby", "JoinLobbyRequestType"}, {"joinLobbyResponse", "LobbyResponseType"},
                {"leaveLobby", "PlayerRequestType"}, {"leaveLobbyResponse", "MessageResponseType"},
                {"startGame", "PlayerRequestType"}, {"startGameResponse", "GameResponseType"},
                {"makeMove", "MoveRequestType"}, {"makeMoveResponse", "MoveResponseType"},
                {"poll", "PlayerRequestType"}, {"pollResponse", "PollResponseType"},
                {"disconnect", "PlayerRequestType"}, {"disconnectResponse", "EmptyType"}
        };
        for (String[] element : elements) {
            xml.append("<xsd:element name=\"").append(element[0])
                    .append("\" type=\"tns:").append(element[1]).append("\"/>");
        }
        return xml.toString();
    }

    private static String wsdlMessages() {
        StringBuilder xml = new StringBuilder();
        for (String operation : operations()) {
            xml.append("<message name=\"").append(operation).append("Input\"><part name=\"parameters\" element=\"tns:")
                    .append(operation).append("\"/></message>");
            xml.append("<message name=\"").append(operation).append("Output\"><part name=\"parameters\" element=\"tns:")
                    .append(operation).append("Response\"/></message>");
        }
        return xml.toString();
    }

    private static String wsdlPortOperations() {
        StringBuilder xml = new StringBuilder();
        for (String operation : operations()) {
            xml.append("<operation name=\"").append(operation).append("\"><input message=\"tns:")
                    .append(operation).append("Input\"/><output message=\"tns:")
                    .append(operation).append("Output\"/></operation>");
        }
        return xml.toString();
    }

    private static String wsdlBindingOperations() {
        StringBuilder xml = new StringBuilder();
        for (String operation : operations()) {
            xml.append("<operation name=\"").append(operation).append("\"><soap:operation soapAction=\"urn:corridors:soap/")
                    .append(operation).append("\"/><input><soap:body use=\"literal\"/></input>")
                    .append("<output><soap:body use=\"literal\"/></output></operation>");
        }
        return xml.toString();
    }

    private static String[] operations() {
        return new String[]{"register", "listLobbies", "createLobby", "joinLobby", "leaveLobby",
                "startGame", "makeMove", "poll", "disconnect"};
    }
}
