package model;

import logic.GameLogic;

import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public class GameCoreCheck {

    private static final Logger LOGGER =
            Logger.getLogger(GameCoreCheck.class.getName());

    public static void main(String[] args) {
        // Player
        runScenario("Player creation", GameCoreCheck::checkPlayerCreation);
        runScenario("Invalid player data", GameCoreCheck::checkInvalidPlayerData);
        runScenario("Unique player IDs", GameCoreCheck::checkUniquePlayerIds);

        // GameConfig
        runScenario("Valid game configuration", GameCoreCheck::checkValidGameConfig);
        runScenario("Invalid game configuration", GameCoreCheck::checkInvalidGameConfig);

        // GameBoard
        runScenario("Horizontal and vertical lines", GameCoreCheck::checkBoardLines);
        runScenario("Invalid board coordinates", GameCoreCheck::checkBoardInvalidCoordinates);
        runScenario("Cell completion and claiming", GameCoreCheck::checkCellClaiming);
        runScenario("Board full state", GameCoreCheck::checkBoardFull);

        // GameState
        runScenario("Game state initialization", GameCoreCheck::checkGameStateInitialization);
        runScenario("Player turn rotation", GameCoreCheck::checkPlayerTurnRotation);
        runScenario("Duplicate players", GameCoreCheck::checkDuplicatePlayers);
        runScenario("Player score", GameCoreCheck::checkPlayerScore);
        runScenario("Winner determination", GameCoreCheck::checkWinnerDetermination);
        runScenario("Draw determination", GameCoreCheck::checkDrawDetermination);
        runScenario("Winners before game finish", GameCoreCheck::checkWinnersBeforeFinish);

        // GameLogic
        runScenario("Normal move", GameCoreCheck::checkNormalMove);
        runScenario("Single cell capture", GameCoreCheck::checkSingleCellCapture);
        runScenario("Two cells capture", GameCoreCheck::checkTwoCellsCapture);
        runScenario("Duplicate line", GameCoreCheck::checkDuplicateLine);
        runScenario("Invalid move coordinates", GameCoreCheck::checkInvalidMoveCoordinates);
        runScenario("Game completion", GameCoreCheck::checkGameCompletion);
        runScenario("Move after game finish", GameCoreCheck::checkMoveAfterGameFinish);

        LOGGER.info("All game core scenarios passed successfully");
    }

    private static void runScenario(String name, Runnable scenario) {
        try {
            scenario.run();
            LOGGER.info(() -> "PASSED: " + name);
        } catch (RuntimeException | AssertionError exception) {
            LOGGER.log(Level.SEVERE, "FAILED: " + name, exception);
            throw exception;
        }
    }

    // Player checks

    private static void checkPlayerCreation() {
        Player player = Player.create("  Player 1  ");

        check(player.getName().equals("Player 1"), "Player name should be trimmed");
        check(player.getId() != null, "Player ID should not be null");
    }

    private static void checkInvalidPlayerData() {
        expectException(
                IllegalArgumentException.class,
                () -> Player.create(null),
                "Null player name should be rejected"
        );

        expectException(
                IllegalArgumentException.class,
                () -> Player.create("   "),
                "Blank player name should be rejected"
        );

        expectException(
                NullPointerException.class,
                () -> new Player(null, "Player"),
                "Null player ID should be rejected"
        );
    }

    private static void checkUniquePlayerIds() {
        Player player1 = Player.create("Player 1");
        Player player2 = Player.create("Player 2");

        check(
                !player1.getId().equals(player2.getId()),
                "Players should have different IDs"
        );
    }

    // GameConfig checks

    private static void checkValidGameConfig() {
        GameConfig config = new GameConfig(4, 5, 6);

        check(config.getMaxPlayers() == 4, "Max players should be 4");
        check(config.getRows() == 5, "Rows should be 5");
        check(config.getColumns() == 6, "Columns should be 6");
    }

    private static void checkInvalidGameConfig() {
        expectException(
                IllegalArgumentException.class,
                () -> new GameConfig(1, 3, 3),
                "Configuration with one player should be rejected"
        );

        expectException(
                IllegalArgumentException.class,
                () -> new GameConfig(5, 3, 3),
                "Configuration with more than four players should be rejected"
        );

        expectException(
                IllegalArgumentException.class,
                () -> new GameConfig(2, 2, 3),
                "Board with too few rows should be rejected"
        );

        expectException(
                IllegalArgumentException.class,
                () -> new GameConfig(2, 3, 11),
                "Board with too many columns should be rejected"
        );
    }

    // GameBoard checks

    private static void checkBoardLines() {
        GameBoard board = new GameBoard(new GameConfig(2, 3, 3));

        check(
                board.addHorizontalLine(0, 0),
                "Horizontal line should be added"
        );

        check(
                board.hasHorizontalLine(0, 0),
                "Horizontal line should exist"
        );

        check(
                board.addVerticalLine(0, 0),
                "Vertical line should be added"
        );

        check(
                board.hasVerticalLine(0, 0),
                "Vertical line should exist"
        );

        check(
                !board.addHorizontalLine(0, 0),
                "Duplicate horizontal line should not be added"
        );

        check(
                !board.addVerticalLine(0, 0),
                "Duplicate vertical line should not be added"
        );
    }

    private static void checkBoardInvalidCoordinates() {
        GameBoard board = new GameBoard(new GameConfig(2, 3, 3));

        expectException(
                IllegalArgumentException.class,
                () -> board.addHorizontalLine(10, 0),
                "Invalid horizontal line coordinates should be rejected"
        );

        expectException(
                IllegalArgumentException.class,
                () -> board.addVerticalLine(0, 10),
                "Invalid vertical line coordinates should be rejected"
        );

        expectException(
                IllegalArgumentException.class,
                () -> board.hasHorizontalLine(-1, 0),
                "Negative horizontal line coordinates should be rejected"
        );

        expectException(
                IllegalArgumentException.class,
                () -> board.hasVerticalLine(0, -1),
                "Negative vertical line coordinates should be rejected"
        );

        expectException(
                IllegalArgumentException.class,
                () -> board.getCellOwner(3, 0),
                "Invalid cell coordinates should be rejected"
        );
    }

    private static void checkCellClaiming() {
        GameBoard board = new GameBoard(new GameConfig(2, 3, 3));
        Player player = Player.create("Player 1");

        check(
                !board.claimCell(0, 0, player),
                "Incomplete cell should not be claimed"
        );

        board.addHorizontalLine(0, 0);
        board.addHorizontalLine(1, 0);
        board.addVerticalLine(0, 0);
        board.addVerticalLine(0, 1);

        check(
                board.isCellComplete(0, 0),
                "Cell should be complete"
        );

        check(
                board.claimCell(0, 0, player),
                "Completed cell should be claimed"
        );

        check(
                board.getCellOwner(0, 0).equals(player),
                "Cell owner should be the claiming player"
        );

        check(
                !board.claimCell(0, 0, player),
                "Already claimed cell should not be claimed again"
        );
    }

    private static void checkBoardFull() {
        GameBoard board = new GameBoard(new GameConfig(2, 3, 3));
        Player player = Player.create("Player 1");

        addAllLines(board);

        check(!board.isFull(), "Board should not be full before cells are claimed");

        for (int row = 0; row < board.getRows(); row++) {
            for (int column = 0; column < board.getColumns(); column++) {
                check(
                        board.claimCell(row, column, player),
                        "Completed cell should be claimed"
                );
            }
        }

        check(
                board.getClaimedCellsCount() == 9,
                "All nine cells should be claimed"
        );

        check(board.isFull(), "Board should be full");
    }

    // GameState checks

    private static void checkGameStateInitialization() {
        GameState state = createGame();

        check(
                state.getStatus() == GameStatus.IN_PROGRESS,
                "New game should be in progress"
        );

        check(
                state.getCurrentPlayer().equals(state.getPlayers().get(0)),
                "First player should start the game"
        );

        check(
                state.getPlayers().size() == 2,
                "Game should contain two players"
        );
    }

    private static void checkPlayerTurnRotation() {
        GameState state = createGame();

        state.nextTurn();

        check(
                state.getCurrentPlayer().equals(state.getPlayers().get(1)),
                "Second player should have the turn"
        );

        state.nextTurn();

        check(
                state.getCurrentPlayer().equals(state.getPlayers().get(0)),
                "Turn should return to the first player"
        );
    }

    private static void checkDuplicatePlayers() {
        Player player = Player.create("Player 1");

        expectException(
                IllegalArgumentException.class,
                () -> new GameState(
                        new GameConfig(2, 3, 3),
                        List.of(
                                player,
                                new Player(player.getId(), "Player 2")
                        )
                ),
                "Players with duplicate IDs should be rejected"
        );
    }

    private static void checkPlayerScore() {
        GameState state = createGame();
        Player player1 = state.getPlayers().get(0);
        Player player2 = state.getPlayers().get(1);

        GameBoard board = state.getBoard();
        addAllLines(board);

        board.claimCell(0, 0, player1);
        board.claimCell(0, 1, player1);
        board.claimCell(1, 0, player2);

        check(state.getScore(player1) == 2, "Player 1 should have two points");
        check(state.getScore(player2) == 1, "Player 2 should have one point");

        expectException(
                IllegalArgumentException.class,
                () -> state.getScore(Player.create("Outsider")),
                "Score for a player outside the game should be rejected"
        );
    }

    private static void checkWinnerDetermination() {
        GameState state = createGame();

        Player player1 = state.getPlayers().get(0);
        Player player2 = state.getPlayers().get(1);

        GameBoard board = state.getBoard();
        addAllLines(board);

        board.claimCell(0, 0, player1);
        board.claimCell(0, 1, player1);
        board.claimCell(1, 0, player2);

        state.finish();

        List<Player> winners = state.getWinners();

        check(
                winners.size() == 1 && winners.get(0).equals(player1),
                "Player 1 should be the only winner"
        );
    }

    private static void checkDrawDetermination() {
        Player player1 = Player.create("Player 1");
        Player player2 = Player.create("Player 2");
        Player player3 = Player.create("Player 3");

        GameState state = new GameState(
                new GameConfig(3, 3, 3),
                List.of(player1, player2, player3)
        );

        GameBoard board = state.getBoard();
        addAllLines(board);

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                Player owner;

                if ((row * 3 + column) % 3 == 0) {
                    owner = player1;
                } else if ((row * 3 + column) % 3 == 1) {
                    owner = player2;
                } else {
                    owner = player3;
                }

                board.claimCell(row, column, owner);
            }
        }

        state.finish();

        List<Player> winners = state.getWinners();

        check(winners.size() == 3, "All three players should share the win");
        check(
                winners.containsAll(List.of(player1, player2, player3)),
                "All players should be winners in a draw"
        );
    }

    private static void checkWinnersBeforeFinish() {
        GameState state = createGame();

        expectException(
                IllegalStateException.class,
                state::getWinners,
                "Winners should not be available before game finish"
        );
    }

    // GameLogic checks

    private static void checkNormalMove() {
        GameState state = createGame();
        GameLogic logic = new GameLogic();

        logic.makeMove(state, true, 0, 0);

        check(
                state.getCurrentPlayer().equals(state.getPlayers().get(1)),
                "Player should change after a normal move"
        );
    }

    private static void checkSingleCellCapture() {
        GameState state = createGame();
        GameLogic logic = new GameLogic();

        Player player1 = state.getPlayers().get(0);
        Player player2 = state.getPlayers().get(1);

        logic.makeMove(state, true, 0, 0);
        logic.makeMove(state, true, 1, 0);
        logic.makeMove(state, false, 0, 0);

        int claimed = logic.makeMove(state, false, 0, 1);

        check(claimed == 1, "Exactly one cell should be claimed");
        check(state.getScore(player1) == 0, "Player 1 should have zero points");
        check(state.getScore(player2) == 1, "Player 2 should have one point");

        check(
                state.getCurrentPlayer().equals(player2),
                "Player 2 should get an additional turn"
        );
    }

    private static void checkTwoCellsCapture() {
        GameState state = createGame();
        GameLogic logic = new GameLogic();

        GameBoard board = state.getBoard();

        board.addHorizontalLine(0, 0);
        board.addHorizontalLine(0, 1);
        board.addHorizontalLine(1, 0);
        board.addHorizontalLine(1, 1);

        board.addVerticalLine(0, 0);
        board.addVerticalLine(0, 2);

        int claimed = logic.makeMove(state, false, 0, 1);

        check(claimed == 2, "Two cells should be claimed");

        check(
                state.getScore(state.getPlayers().get(0)) == 2,
                "Player 1 should have two points"
        );

        check(
                state.getCurrentPlayer().equals(state.getPlayers().get(0)),
                "Player should get an additional turn"
        );
    }

    private static void checkDuplicateLine() {
        GameState state = createGame();
        GameLogic logic = new GameLogic();

        logic.makeMove(state, true, 0, 0);

        expectException(
                IllegalArgumentException.class,
                () -> logic.makeMove(state, true, 0, 0),
                "Duplicate line should be rejected"
        );
    }

    private static void checkInvalidMoveCoordinates() {
        GameState state = createGame();
        GameLogic logic = new GameLogic();

        expectException(
                IllegalArgumentException.class,
                () -> logic.makeMove(state, true, 10, 0),
                "Invalid coordinates should be rejected"
        );
    }

    private static void checkGameCompletion() {
        GameState state = createGame();
        GameLogic logic = new GameLogic();

        GameBoard board = state.getBoard();
        Player player1 = state.getPlayers().get(0);

        // Prepare all lines except the right edge of the last cell.
        for (int row = 0; row <= board.getRows(); row++) {
            for (int column = 0; column < board.getColumns(); column++) {
                board.addHorizontalLine(row, column);
            }
        }

        for (int row = 0; row < board.getRows(); row++) {
            for (int column = 0; column <= board.getColumns(); column++) {
                if (row == 2 && column == 3) {
                    continue;
                }
                board.addVerticalLine(row, column);
            }
        }

        // Claim the first eight cells.
        for (int row = 0; row < board.getRows(); row++) {
            for (int column = 0; column < board.getColumns(); column++) {
                if (row == 2 && column == 2) {
                    continue;
                }
                board.claimCell(row, column, player1);
            }
        }

        check(!board.isFull(), "Board should have one unclaimed cell");

        int claimed = logic.makeMove(state, false, 2, 3);

        check(claimed == 1, "Final move should claim one cell");
        check(board.isFull(), "Board should be full after the final move");

        check(
                state.getStatus() == GameStatus.FINISHED,
                "Game should be finished after all cells are claimed"
        );
    }

    private static void checkMoveAfterGameFinish() {
        GameState state = createGame();
        GameLogic logic = new GameLogic();

        state.finish();

        expectException(
                IllegalStateException.class,
                () -> logic.makeMove(state, true, 0, 0),
                "Move after game finish should be rejected"
        );
    }

    // Shared helpers

    private static GameState createGame() {
        Player player1 = Player.create("Player 1");
        Player player2 = Player.create("Player 2");

        return new GameState(
                new GameConfig(2, 3, 3),
                List.of(player1, player2)
        );
    }

    private static void addAllLines(GameBoard board) {
        for (int row = 0; row <= board.getRows(); row++) {
            for (int column = 0; column < board.getColumns(); column++) {
                board.addHorizontalLine(row, column);
            }
        }

        for (int row = 0; row < board.getRows(); row++) {
            for (int column = 0; column <= board.getColumns(); column++) {
                board.addVerticalLine(row, column);
            }
        }
    }

    private static void expectException(
            Class<? extends RuntimeException> expectedException,
            Runnable action,
            String message
    ) {
        try {
            action.run();
        } catch (RuntimeException exception) {
            if (expectedException.isInstance(exception)) {
                return;
            }

            throw new IllegalStateException(
                    message + ": unexpected exception type",
                    exception
            );
        }

        throw new IllegalStateException(message);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}
