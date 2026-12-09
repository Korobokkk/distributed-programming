package soap.server.domain;

import model.GameConfig;
import model.Player;

import java.util.logging.Logger;

/** Lightweight executable checks; run with assertions enabled or inspect the PASS log. */
public final class SoapGameServiceCheck {
    private static final Logger LOGGER = Logger.getLogger(SoapGameServiceCheck.class.getName());

    private SoapGameServiceCheck() { }

    public static void main(String[] args) {
        SoapGameService service = new SoapGameService();
        Player alice = service.register("Alice");
        Player bob = service.register("Bob");

        SoapGameService.Lobby lobby = service.createLobby(
                alice.getId(), 2, 3, 3);
        service.joinLobby(bob.getId(), lobby.getId());

        check(service.listLobbies(alice.getId()).size() == 1,
                "Created lobby must be visible");
        check(lobby.getPlayers().size() == 2,
                "Lobby must contain both players");

        SoapGameService.GameSession game = service.startGame(alice.getId());
        check(service.poll(bob.getId()).kind.equals("GAME"),
                "Second player must observe the started game");

        expectIllegalState(() -> service.makeMove(bob.getId(), true, 0, 0),
                "A player must not move out of turn");
        service.makeMove(alice.getId(), true, 0, 0);
        check(service.poll(bob.getId()).kind.equals("GAME"),
                "Second player must receive current game state");

        service.disconnect(alice.getId());
        check(service.poll(bob.getId()).noticeType.equals("GAME_ABORTED"),
                "Disconnect during a game must abort it for the other player");

        LOGGER.info("All SOAP service scenarios passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        LOGGER.info(() -> "PASSED: " + message);
    }

    private static void expectIllegalState(Runnable action, String message) {
        try {
            action.run();
            throw new AssertionError(message);
        } catch (IllegalStateException expected) {
            LOGGER.info(() -> "PASSED: " + message);
        }
    }
}
