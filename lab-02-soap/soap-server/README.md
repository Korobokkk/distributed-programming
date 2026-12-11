# SOAP Server

Standalone SOAP 1.1 server for the Corridors game.

- HTTP endpoint: `http://localhost:8080/soap`
- WSDL: `http://localhost:8080/soap?wsdl`
- SOAP version: 1.1
- Binding: document/literal over HTTP
- XML processing and HTTP server: JDK 17 APIs (`HttpServer`, DOM, Transformer)
- Logging: `java.util.logging.Logger`

The server has its own player, lobby and game-session application layer. It does not depend on
`socket-server`, `socket-client` or `socket-protocol`. Only the shared `game-core` module contains
the common game rules and state model.

## Operations

| Operation | Purpose |
|---|---|
| `register` | Register a player and return its player ID |
| `listLobbies` | List waiting lobbies |
| `createLobby` | Create a lobby |
| `joinLobby` | Join a waiting lobby |
| `leaveLobby` | Leave a lobby |
| `startGame` | Start a game as the lobby creator |
| `makeMove` | Submit a horizontal or vertical line |
| `poll` | Retrieve lobby/game changes and notices |
| `disconnect` | Notify the server that a client disconnected |

SOAP is request/response. To deliver changes to all participants, SOAP clients call `poll` periodically.
The current polling interval is 500 ms.

## Run

From the repository root:

```bash
mvn -pl lab-02-soap/soap-server exec:java
```

Override the port:

```bash
mvn -pl lab-02-soap/soap-server exec:java -Dexec.args="9090"
```

## Check the application service

`SoapGameServiceCheck` is a dependency-free executable check:

```bash
mvn -pl lab-02-soap/soap-server test-compile
java -cp lab-02-soap/soap-server/target/classes:lab-02-soap/soap-server/target/test-classes:game-core/target/classes soap.server.domain.SoapGameServiceCheck
```
