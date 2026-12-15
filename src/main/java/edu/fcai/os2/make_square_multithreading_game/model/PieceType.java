package edu.fcai.os2.make_square_multithreading_game.model;

import java.util.Arrays;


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

    
    public int[][] getBaseShape() {
        return copyShape(this.baseShape);
    }

    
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
