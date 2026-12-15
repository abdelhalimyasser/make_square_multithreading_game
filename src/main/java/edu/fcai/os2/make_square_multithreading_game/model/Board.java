package edu.fcai.os2.make_square_multithreading_game.model;

import java.util.Arrays;


public class Board {
    public static final int SIZE = 4;

    private final int[][] grid;


    public Board() {
        this.grid = new int[SIZE][SIZE];
    }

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

    public int[][] snapshot() {
        int[][] copy = new int[SIZE][SIZE];
        for (int r = 0; r < SIZE; r++) {
            copy[r] = Arrays.copyOf(this.grid[r], SIZE);
        }
        return copy;
    }

    public void clear() {
        for (int r = 0; r < SIZE; r++) {
            Arrays.fill(this.grid[r], 0);
        }
    }
}
