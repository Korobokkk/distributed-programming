# Lab 02 — SOAP

A second, independent distributed implementation of the Corridors game using SOAP 1.1.

## Architecture

```text
                         shared-client
                         (Swing GUI)
                              |
                     ClientTransport API
                       /             \
                      /               \
              TcpClient             SoapClient
                 |                      |
          JSON Lines / TCP         SOAP 1.1 / HTTP
                 |                      |
           Socket Server            SOAP Server
                 |                      |
                 |                 SoapGameService
                 |                      |
                 +--------+-------------+
                          |
                       game-core
```

The Socket and SOAP servers are separate applications. The SOAP server does not call the Socket
server and does not depend on Socket modules. Both use the existing `game-core` for game rules.

`client-api` contains the GUI-facing message and snapshot types. `shared-client` contains the
existing Swing GUI and the transport interface. `Message` objects are used only inside the Java
client to communicate with the GUI; SOAP requests and responses on the network are XML envelopes.

## Modules

- `soap-contract` — SOAP namespace and endpoint constants.
- `soap-server` — HTTP endpoint, WSDL, SOAP Faults, player/lobby/session state and server entry point.
- `soap-client` — SOAP HTTP client and GUI entry point.
- `shared-client` — existing GUI, injected with a transport implementation.
- `client-api` — in-process GUI message and DTO types.
- `game-core` — shared game rules and state model.

## Run

Build all modules:

```bash
mvn clean install
```

Terminal 1 — SOAP server:

```bash
mvn -pl lab-02-soap/soap-server exec:java
```

Terminal 2 — first GUI client:

```bash
mvn -pl lab-02-soap/soap-client exec:java
```

Terminal 3 — second GUI client:

```bash
mvn -pl lab-02-soap/soap-client exec:java
```

Connect both clients to `127.0.0.1:8080`.

WSDL: `http://localhost:8080/soap?wsdl`

## Technology constraints

- Java 17.
- No JAX-WS/JAXB runtime dependencies and no third-party SOAP library.
- SOAP 1.1 envelope and HTTP binding are implemented with JDK APIs.
- XML parsing disables DTD and external entity access.
- Logging uses `java.util.logging.Logger`.
- The only third-party library in the GUI event model is Jackson, already used by Lab 01;
  SOAP itself does not use Jackson on the wire.

## SOAP update model

SOAP uses request/response calls rather than a persistent bidirectional connection. Each client
polls `poll` every 500 ms. The server remains authoritative: it validates player turns and moves,
updates the shared game model, and returns snapshots to clients.
