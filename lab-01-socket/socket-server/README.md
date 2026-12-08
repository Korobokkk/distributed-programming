# Commands

Register before using lobby commands:

```json
{"type":"REGISTER","name":"Player 1"}
{"type":"CREATE_LOBBY","maxPlayers":4,"rows":5,"columns":5}
{"type":"LIST_LOBBIES"}
{"type":"JOIN_LOBBY","lobbyId":"<uuid>"}
{"type":"START_GAME"}
{"type":"MAKE_MOVE","horizontal":true,"row":0,"column":1}
{"type":"LEAVE_LOBBY"}
{"type":"PING"}
{"type":"QUIT"}
```
