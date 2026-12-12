package edu.fcai.os2.make_square_multithreading_game.model;

import java.util.Arrays;

/**
 * Seven predefined standard Tetris piece types with their base 0/1 shapes and UI hex colors.
 */
public enum PieceType {
    I(new int[][]{
            {1, 1, 1, 1}
    }, "#00BCD4"),

    O(new int[][]{
            {1, 1},
            {1, 1}
    }, "#FBC02D"),

    T(new int[][]{
            {1, 1, 1},
            {0, 1, 0}
    }, "#9C27B0"),

    L(new int[][]{
            {1, 0},
            {1, 0},
            {1, 1}
    }, "#FF9800"),

    J(new int[][]{
            {0, 1},
            {0, 1},
            {1, 1}
    }, "#2196F3"),

    S(new int[][]{
            {0, 1, 1},
            {1, 1, 0}
    }, "#4CAF50"),

    Z(new int[][]{
            {1, 1, 0},
            {0, 1, 1}
    }, "#F44336");

    private final int[][] baseShape;
    private final String colorHex;

    PieceType(int[][] baseShape, String colorHex) {
        this.baseShape = copyShape(baseShape);
        this.colorHex = colorHex;
    }

    /**
     * Returns a defensive deep copy of the base 0/1 shape matrix for this piece type.
     *
     * @return a fresh 2D array containing the base shape
     */
    public int[][] getBaseShape() {
        return copyShape(this.baseShape);
    }

    /**
     * Returns the hexadecimal RGB color string associated with this piece type.
     *
     * @return color hex string (for example, {@code "#00BCD4"})
     */
    public String getColorHex() {
        return this.colorHex;
    }

    private static int[][] copyShape(int[][] source) {
        int[][] copy = new int[source.length][];
        for (int r = 0; r < source.length; r++) {
            copy[r] = Arrays.copyOf(source[r], source[r].length);
        }
        return copy;
    }
}
