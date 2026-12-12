package edu.fcai.os2.make_square_multithreading_game.model;

import java.util.Arrays;

/**
 * Represents the fixed 4x4 puzzle board.
 * Cell value {@code 0} indicates an empty cell; positive values represent placed piece IDs.
 */
public class Board {
    public static final int SIZE = 4;

    private final int[][] grid;

    /**
     * Creates an empty 4x4 board with all cells initialized to {@code 0}.
     */
    public Board() {
        this.grid = new int[SIZE][SIZE];
    }

    /**
     * Checks whether the given piece orientation can be placed at top-left coordinates
     * {@code (row, col)} without going out of bounds or overlapping existing solid cells.
     *
     * @param orientation piece orientation to check
     * @param row         top-left board row index
     * @param col         top-left board column index
     * @return {@code true} if the placement is valid, {@code false} otherwise
     */
    public boolean canPlace(PieceOrientation orientation, int row, int col) {
        if (orientation == null) {
            return false;
        }
        int rows = orientation.getRowCount();
        int cols = orientation.getColCount();
        if (row < 0 || col < 0 || row + rows > SIZE || col + cols > SIZE) {
            return false;
        }
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (orientation.getCell(r, c) == 1 && this.grid[row + r][col + c] != 0) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Places the given piece orientation onto the board at {@code (row, col)} using {@code pieceId}.
     * Only solid ({@code 1}) cells in the orientation overwrite the board.
     *
     * @param orientation piece orientation to place
     * @param row         top-left board row index
     * @param col         top-left board column index
     * @param pieceId     positive identifier of the piece
     * @throws IllegalArgumentException if {@code orientation} is {@code null}, {@code pieceId <= 0},
     *                                  or the piece cannot be placed at {@code (row, col)}
     */
    public void place(PieceOrientation orientation, int row, int col, int pieceId) {
        if (orientation == null) {
            throw new IllegalArgumentException("PieceOrientation cannot be null.");
        }
        if (pieceId <= 0) {
            throw new IllegalArgumentException("Piece ID must be positive, got: " + pieceId);
        }
        if (!canPlace(orientation, row, col)) {
            throw new IllegalArgumentException(
                    "Cannot place piece " + pieceId + " at (" + row + ", " + col + ").");
        }
        int rows = orientation.getRowCount();
        int cols = orientation.getColCount();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (orientation.getCell(r, c) == 1) {
                    this.grid[row + r][col + c] = pieceId;
                }
            }
        }
    }

    /**
     * Removes the given piece orientation from the board at {@code (row, col)} by clearing
     * only its solid ({@code 1}) cells back to {@code 0}.
     *
     * @param orientation piece orientation to remove
     * @param row         top-left board row index
     * @param col         top-left board column index
     * @throws IllegalArgumentException if {@code orientation} is {@code null} or out of bounds
     */
    public void remove(PieceOrientation orientation, int row, int col) {
        if (orientation == null) {
            throw new IllegalArgumentException("PieceOrientation cannot be null.");
        }
        int rows = orientation.getRowCount();
        int cols = orientation.getColCount();
        if (row < 0 || col < 0 || row + rows > SIZE || col + cols > SIZE) {
            throw new IllegalArgumentException(
                    "Cannot remove orientation out of bounds at (" + row + ", " + col + ").");
        }
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (orientation.getCell(r, c) == 1) {
                    this.grid[row + r][col + c] = 0;
                }
            }
        }
    }

    /**
     * Checks whether every cell on the 4x4 board is occupied (non-zero).
     *
     * @return {@code true} if all 16 cells are filled, {@code false} otherwise
     */
    public boolean isFull() {
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                if (this.grid[r][c] == 0) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Returns an isolated deep copy of the current 4x4 board grid.
     *
     * @return fresh 4x4 snapshot array
     */
    public int[][] snapshot() {
        int[][] copy = new int[SIZE][SIZE];
        for (int r = 0; r < SIZE; r++) {
            copy[r] = Arrays.copyOf(this.grid[r], SIZE);
        }
        return copy;
    }

    /**
     * Clears the board by setting all cells back to {@code 0}.
     */
    public void clear() {
        for (int r = 0; r < SIZE; r++) {
            Arrays.fill(this.grid[r], 0);
        }
    }
}
