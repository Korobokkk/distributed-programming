package model;

public class GameBoard {

    private final int rows;
    private final int columns;

    private final boolean[][] horizontalLines;
    private final boolean[][] verticalLines;
    private final Player[][] cellOwners;

    public GameBoard(GameConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("Game config cannot be null");
        }

        this.rows = config.getRows();
        this.columns = config.getColumns();

        this.horizontalLines = new boolean[rows + 1][columns];
        this.verticalLines = new boolean[rows][columns + 1];
        this.cellOwners = new Player[rows][columns];
    }

    public int getRows() {
        return rows;
    }

    public int getColumns() {
        return columns;
    }

    public boolean addHorizontalLine(int row, int column) {
        if (row < 0 || row > rows || column < 0 || column >= columns) {
            throw new IllegalArgumentException("Invalid horizontal line position");
        }

        if (horizontalLines[row][column]) {
            return false;
        }

        horizontalLines[row][column] = true;
        return true;
    }

    public boolean addVerticalLine(int row, int column) {
        if (row < 0 || row >= rows || column < 0 || column > columns) {
            throw new IllegalArgumentException("Invalid vertical line position");
        }

        if (verticalLines[row][column]) {
            return false;
        }

        verticalLines[row][column] = true;
        return true;
    }

    public boolean hasHorizontalLine(int row, int column) {
        checkHorizontalPosition(row, column);
        return horizontalLines[row][column];
    }

    public boolean hasVerticalLine(int row, int column) {
        checkVerticalPosition(row, column);
        return verticalLines[row][column];
    }

    public Player getCellOwner(int row, int column) {
        checkCellPosition(row, column);
        return cellOwners[row][column];
    }

    public boolean isCellComplete(int row, int column) {
        checkCellPosition(row, column);

        return horizontalLines[row][column]
                && horizontalLines[row + 1][column]
                && verticalLines[row][column]
                && verticalLines[row][column + 1];
    }

    public boolean claimCell(int row, int column, Player player) {
        checkCellPosition(row, column);

        if (player == null) {
            throw new IllegalArgumentException("Player cannot be null");
        }

        if (!isCellComplete(row, column) || cellOwners[row][column] != null) {
            return false;
        }

        cellOwners[row][column] = player;
        return true;
    }

    public int getClaimedCellsCount() {
        int count = 0;

        for (Player[] row : cellOwners) {
            for (Player owner : row) {
                if (owner != null) {
                    count++;
                }
            }
        }

        return count;
    }

    public boolean isFull() {
        return getClaimedCellsCount() == rows * columns;
    }

    private void checkHorizontalPosition(int row, int column) {
        if (row < 0 || row > rows || column < 0 || column >= columns) {
            throw new IllegalArgumentException("Invalid horizontal line position");
        }
    }

    private void checkVerticalPosition(int row, int column) {
        if (row < 0 || row >= rows || column < 0 || column > columns) {
            throw new IllegalArgumentException("Invalid vertical line position");
        }
    }

    private void checkCellPosition(int row, int column) {
        if (row < 0 || row >= rows || column < 0 || column >= columns) {
            throw new IllegalArgumentException("Invalid cell position");
        }
    }
}
