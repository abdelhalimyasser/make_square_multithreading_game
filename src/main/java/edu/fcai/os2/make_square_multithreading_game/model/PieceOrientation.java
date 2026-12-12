package edu.fcai.os2.make_square_multithreading_game.model;

import java.util.Arrays;
import java.util.Objects;

/**
 * Represents one immutable valid orientation of a puzzle piece.
 * An orientation is defined by its 0/1 shape matrix, clockwise rotation in degrees,
 * and whether it was flipped horizontally.
 */
public class PieceOrientation {
    private final int[][] shape;
    private final int rotationDegrees;
    private final boolean flippedHorizontally;

    /**
     * Creates an immutable orientation from the given shape and transformation metadata.
     *
     * @param shape               non-empty rectangular 0/1 matrix with at least one {@code 1} cell
     * @param rotationDegrees     clockwise rotation angle in degrees (must be a multiple of 90)
     * @param flippedHorizontally {@code true} if horizontally flipped, {@code false} otherwise
     * @throws IllegalArgumentException if the shape is invalid or {@code rotationDegrees} is not a multiple of 90
     */
    public PieceOrientation(int[][] shape, int rotationDegrees, boolean flippedHorizontally) {
        validateShape(shape);
        if (rotationDegrees % 90 != 0) {
            throw new IllegalArgumentException(
                    "Rotation degrees must be a multiple of 90, got: " + rotationDegrees);
        }
        this.shape = copyShape(shape);
        this.rotationDegrees = ((rotationDegrees % 360) + 360) % 360;
        this.flippedHorizontally = flippedHorizontally;
    }

    /**
     * Returns a defensive deep copy of this orientation's 0/1 shape matrix.
     *
     * @return a fresh 2D array copy of the shape
     */
    public int[][] getShapeCopy() {
        return copyShape(this.shape);
    }

    /**
     * Returns the clockwise rotation in degrees ({@code 0}, {@code 90}, {@code 180}, or {@code 270}).
     *
     * @return normalized rotation degrees
     */
    public int getRotationDegrees() {
        return this.rotationDegrees;
    }

    /**
     * Indicates whether this orientation is horizontally flipped.
     *
     * @return {@code true} if horizontally flipped, {@code false} otherwise
     */
    public boolean isFlippedHorizontally() {
        return this.flippedHorizontally;
    }

    int getRowCount() {
        return this.shape.length;
    }

    int getColCount() {
        return this.shape[0].length;
    }

    int getCell(int row, int col) {
        return this.shape[row][col];
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PieceOrientation)) {
            return false;
        }
        PieceOrientation that = (PieceOrientation) o;
        return this.rotationDegrees == that.rotationDegrees
                && this.flippedHorizontally == that.flippedHorizontally
                && Arrays.deepEquals(this.shape, that.shape);
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(this.rotationDegrees, this.flippedHorizontally);
        result = 31 * result + Arrays.deepHashCode(this.shape);
        return result;
    }

    @Override
    public String toString() {
        return this.flippedHorizontally
                ? this.rotationDegrees + "° + FlipH"
                : this.rotationDegrees + "°";
    }

    private static void validateShape(int[][] shape) {
        if (shape == null || shape.length == 0 || shape[0] == null || shape[0].length == 0) {
            throw new IllegalArgumentException("Orientation shape must be a non-empty 2D array.");
        }
        int cols = shape[0].length;
        boolean hasSolidCell = false;
        for (int r = 0; r < shape.length; r++) {
            if (shape[r] == null || shape[r].length != cols) {
                throw new IllegalArgumentException("Orientation shape must be rectangular.");
            }
            for (int c = 0; c < cols; c++) {
                int val = shape[r][c];
                if (val != 0 && val != 1) {
                    throw new IllegalArgumentException(
                            "Orientation shape cells must be 0 or 1, found: " + val);
                }
                if (val == 1) {
                    hasSolidCell = true;
                }
            }
        }
        if (!hasSolidCell) {
            throw new IllegalArgumentException("Orientation shape must contain at least one 1 cell.");
        }
    }

    private static int[][] copyShape(int[][] source) {
        int[][] copy = new int[source.length][];
        for (int r = 0; r < source.length; r++) {
            copy[r] = Arrays.copyOf(source[r], source[r].length);
        }
        return copy;
    }
}
