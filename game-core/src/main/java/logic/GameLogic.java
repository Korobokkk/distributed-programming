package logic;

import model.GameBoard;
import model.GameState;
import model.GameStatus;
import model.Player;

import java.util.logging.Logger;

public class GameLogic {

    private static final Logger LOGGER =
            Logger.getLogger(GameLogic.class.getName());

    public int makeMove(
            GameState state,
            boolean horizontal,
            int row,
            int column
    ) {
        if (state == null) {
            throw new IllegalArgumentException("Game state cannot be null");
        }

        if (state.getStatus() != GameStatus.IN_PROGRESS) {
            throw new IllegalStateException("Game is already finished");
        }

        GameBoard board = state.getBoard();
        Player currentPlayer = state.getCurrentPlayer();

        boolean added;

        if (horizontal) {
            added = board.addHorizontalLine(row, column);
        } else {
            added = board.addVerticalLine(row, column);
        }

        if (!added) {
            throw new IllegalArgumentException("Line already exists");
        }

        int claimedCells = claimAdjacentCells(
                board, currentPlayer, horizontal, row, column
        );

        if (board.isFull()) {
            state.finish();
        } else if (claimedCells == 0) {
            state.nextTurn();
        }

        LOGGER.fine(() ->
                "Player " + currentPlayer.getName()
                        + " made a move. Claimed cells: " + claimedCells
        );

        return claimedCells;
    }

    private int claimAdjacentCells(
            GameBoard board,
            Player player,
            boolean horizontal,
            int row,
            int column
    ) {
        int claimedCells = 0;

        if (horizontal) {
            if (row > 0 && board.isCellComplete(row - 1, column)) {
                if (board.claimCell(row - 1, column, player)) {
                    claimedCells++;
                }
            }

            if (row < board.getRows() && board.isCellComplete(row, column)) {
                if (board.claimCell(row, column, player)) {
                    claimedCells++;
                }
            }
        } else {
            if (column > 0 && board.isCellComplete(row, column - 1)) {
                if (board.claimCell(row, column - 1, player)) {
                    claimedCells++;
                }
            }

            if (column < board.getColumns() && board.isCellComplete(row, column)) {
                if (board.claimCell(row, column, player)) {
                    claimedCells++;
                }
            }
        }

        return claimedCells;
    }
}
