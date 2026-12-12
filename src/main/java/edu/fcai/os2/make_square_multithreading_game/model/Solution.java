package edu.fcai.os2.make_square_multithreading_game.model;

import java.util.Arrays;
import java.util.Objects;

/**
 * Stores an immutable snapshot of a completed 4x4 puzzle solution together with
 * a deterministic, collision-free hash string for deduplication.
 */
public class Solution {
    private final int[][] grid;
    private final String hash;

    /**
     * Creates an immutable solution from a completed 4x4 board grid.
     *
     * @param grid 4x4 matrix where every cell contains a positive piece ID
     * @throws IllegalArgumentException if {@code grid} is {@code null}, not 4x4, or contains any non-positive cell
     */
    public Solution(int[][] grid) {
        validateGrid(grid);
        this.grid = copyGrid(grid);
        this.hash = computeHash(this.grid);
    }

    /**
     * Returns a defensive deep copy of the 4x4 solution grid.
     *
     * @return fresh 4x4 array copy
     */
    public int[][] getGridCopy() {
        return copyGrid(this.grid);
    }

    /**
     * Returns the deterministic hash string uniquely identifying this solution grid.
     *
     * @return solution hash string
     */
    public String getHash() {
        return this.hash;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Solution)) {
            return false;
        }
        Solution other = (Solution) o;
        return this.hash.equals(other.hash);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.hash);
    }

    @Override
    public String toString() {
        return "Solution{" + this.hash + "}";
    }

    private static void validateGrid(int[][] grid) {
        if (grid == null || grid.length != Board.SIZE) {
            throw new IllegalArgumentException(
                    "Solution grid must be a non-null " + Board.SIZE + "x" + Board.SIZE + " matrix.");
        }
        for (int r = 0; r < Board.SIZE; r++) {
            if (grid[r] == null || grid[r].length != Board.SIZE) {
                throw new IllegalArgumentException(
                        "Solution grid row " + r + " must have length " + Board.SIZE + ".");
            }
            for (int c = 0; c < Board.SIZE; c++) {
                if (grid[r][c] <= 0) {
                    throw new IllegalArgumentException(
                            "Completed solution cannot contain empty or non-positive cell at ("
                                    + r + ", " + c + "): " + grid[r][c]);
                }
            }
        }
    }

    private static int[][] copyGrid(int[][] source) {
        int[][] copy = new int[Board.SIZE][Board.SIZE];
        for (int r = 0; r < Board.SIZE; r++) {
            copy[r] = Arrays.copyOf(source[r], Board.SIZE);
        }
        return copy;
    }

    private static String computeHash(int[][] grid) {
        StringBuilder sb = new StringBuilder(32);
        for (int r = 0; r < Board.SIZE; r++) {
            if (r > 0) {
                sb.append(';');
            }
            for (int c = 0; c < Board.SIZE; c++) {
                if (c > 0) {
                    sb.append(',');
                }
                sb.append(grid[r][c]);
            }
        }
        return sb.toString();
    }
}
