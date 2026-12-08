# Arch
```
distributed-programming/
│
├── pom.xml
│
├── game-core/
│
├── lab-01-socket/
│   ├── pom.xml
│   │
│   ├── socket-protocol/
│   │   ├── pom.xml
│   │   └── src/
│   │
│   ├── socket-server/
│   │   ├── pom.xml
│   │   └── src/
│   │
│   └── socket-client/
│       ├── pom.xml
│       └── src/
│
└── lab-02-soap/
```
## Dependency diagram
```
                 game-core
                     ↑
                     |
               socket-server
                     |
                     ↓
               socket-protocol
                     ↑
                     |
               socket-client
```
## game-core
```
game-core/
└── src/main/java/
    └── org/example/corridors/
        ├── model/
        │   ├── Player.java
        │   ├── GameConfig.java
        │   ├── GameState.java
        │   └── GameBoard.java
        │
        └── logic/
            └── GameLogic.java
```


## lab-01
### socket-protocol module
```

socket-protocol/
└── src/main/java/
    └── sockets/protocol/
        ├── Message.java
        ├── MessageType.java
        ├── MessageCodec.java
        │
        ├── request/
        │   ├── RegisterRequest.java
        │   ├── CreateLobbyRequest.java
        │   ├── JoinLobbyRequest.java
        │   └── MakeMoveRequest.java
        │
        ├── response/
        │   ├── RegisterResponse.java
        │   ├── LobbyResponse.java
        │   ├── MoveResponse.java
        │   └── ErrorResponse.java
        │
        └── event/
            ├── PlayerJoinedEvent.java
            ├── PlayerLeftEvent.java
            ├── GameStartedEvent.java
            └── GameStateUpdatedEvent.java
```
### socket-server
```
socket-server/
└── src/main/java/
    └── sockets/server/
        │
        ├── ServerApplication.java
        │
        ├── network/
        │   ├── TcpServer.java
        │   ├── ConnectionManager.java
        │   └── ClientSession.java
        │
        ├── handler/
        │   └── MessageDispatcher.java
        │
        ├── lobby/
        │   ├── Lobby.java
        │   ├── LobbyManager.java
        │   └── LobbyStatus.java
        │
        ├── game/
        │   └── GameManager.java
        │
        └── service/
            ├── PlayerService.java
            └── GameService.java
```

### socket-client
```
socket-client/
└── src/main/java/
    └── sockets/client/
        │
        ├── ClientApplication.java
        │
        ├── network/
        │   ├── TcpClient.java
        │   └── ServerMessageListener.java
        │
        ├── controller/
        │   ├── LobbyController.java
        │   └── GameController.java
        │
        ├── view/
        │   ├── MainView.java
        │   ├── LobbyView.java
        │   └── GameView.java
        │
        └── model/
            ├── ClientState.java
            └── GameViewModel.java
```


# Rules
1. GameLogic находится в game-core.
2. DTO для сетевого обмена находятся в socket-protocol.
3. Клиент не зависит от game-core.
4. Сервер и клиент запускаются независимо.
5. JSON Lines поверх TCP.
6. Сервер — единственный источник актуального игрового состояния.
