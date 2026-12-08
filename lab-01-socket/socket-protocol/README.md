# Socket Protocol


## 1\. Типы сообщений

### 1.1. Запросы клиента


|Тип         |Параметры                |Назначение                      |
|------------|-------------------------|--------------------------------|
|`REGISTER`  |`name: String`           |Регистрация игрока              |
|`CREATE_LOBBY`|`maxPlayers`, `rows`, `columns`|Создание лобби                  |
|`JOIN_LOBBY`|`lobbyId: UUID`          |Подключение к лобби             |
|`LEAVE_LOBBY`|—                        |Выход из лобби                  |
|`LIST_LOBBIES`|—                        |Получение списка доступных лобби|
|`START_GAME`|—                        |Запуск игры                     |
|`MAKE_MOVE` |`horizontal`, `row`, `column`|Выполнение игрового хода        |
|`PING`      |—                        |Проверка доступности сервера    |
|`QUIT`      |—                        |Завершение соединения           |

### 1.2. Ответы и события сервера


|Тип          |Основные данные      |Назначение                           |
|-------------|---------------------|-------------------------------------|
|`CONNECTED`  |`message`            |Подтверждение TCP-подключения        |
|`REGISTERED` |`playerId`, `name`   |Регистрация выполнена                |
|`LOBBY_CREATED`|`lobbyId`, `lobby`   |Лобби создано                        |
|`LOBBIES`    |`items`              |Список доступных лобби               |
|`LOBBY_UPDATED`|`lobby`              |Изменение состава или состояния лобби|
|`LOBBY_CLOSED`|`message`            |Лобби закрыто                        |
|`PLAYER_LEFT`|`message`            |Игрок покинул лобби                  |
|`GAME_STARTED`|`session`            |Игра началась                        |
|`GAME_UPDATED`|`claimedCells`, `session`|Игровое состояние обновлено          |
|`GAME_FINISHED`|`message`            |Игра завершена                       |
|`GAME_ABORTED`|`message`            |Игра прервана                        |
|`PONG`       |`message`            |Ответ на PING                        |
|`BYE`        |`message`            |Подтверждение завершения соединения  |
|`ERROR`      |`message`            |Ошибка выполнения команды            |

## 2\. Примеры взаимодействия

### Регистрация

Запрос:

```json
{
  "type": "REGISTER",
  "name": "Player 1"
}
```
Ответ:

```json
{
  "type": "REGISTERED",
  "playerId": "uuid",
  "name": "Player 1"
}
```
### Создание лобби

Запрос:

```json
{
  "type": "CREATE_LOBBY",
  "maxPlayers": 2,
  "rows": 5,
  "columns": 5
}
```
Ответ:

```json
{
  "type": "LOBBY_CREATED",
  "lobbyId": "uuid",
  "lobby": {
    "lobbyId": "uuid",
    "creatorId": "uuid",
    "status": "WAITING_FOR_PLAYERS",
    "maxPlayers": 2,
    "rows": 5,
    "columns": 5,
    "players": []
  }
}
