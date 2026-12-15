package edu.fcai.os2.make_square_multithreading_game.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;


public final class Piece {
    private final int id;
    private final String name;
    private final PieceType type;
    private final int[][] baseShape;
    private final List<PieceOrientation> allUniqueOrientations;


    public Piece(int id, PieceType type) {
        if (id <= 0) {
            throw new IllegalArgumentException("Piece id must be positive, got: " + id);
        }
        if (type == null) {
            throw new IllegalArgumentException("PieceType cannot be null.");
        }
        this.id = id;
        this.name = type.name();
        this.type = type;
        this.baseShape = type.getBaseShape();
        this.allUniqueOrientations = generateAllUniqueOrientations();
    }


    public Piece(int id, String name, int[][] baseShape) {
        if (id <= 0) {
            throw new IllegalArgumentException("Piece id must be positive, got: " + id);
        }
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Piece name cannot be null or blank.");
        }
        validateShape(baseShape);
        this.id = id;
        this.name = name.trim();
        this.type = null;
        this.baseShape = copyGrid(baseShape);
        this.allUniqueOrientations = generateAllUniqueOrientations();
    }

    public int getId() {
        return this.id;
    }


    public String getName() {
        return this.name;
    }

    public PieceType getType() {
        return this.type;
    }

    public int getCellCount() {
        int count = 0;
        for (int r = 0; r < this.baseShape.length; r++) {
            for (int c = 0; c < this.baseShape[r].length; c++) {
                if (this.baseShape[r][c] == 1) {
                    count++;
                }
            }
        }
        return count;
    }

    public int[][] getBaseShapeCopy() {
        return copyGrid(this.baseShape);
    }

    public List<PieceOrientation> getOrientations(boolean allowFlip) {
        if (allowFlip) {
            return this.allUniqueOrientations;
        }
        List<PieceOrientation> unflipped = new ArrayList<PieceOrientation>();
        for (PieceOrientation orientation : this.allUniqueOrientations) {
            if (!orientation.isFlippedHorizontally()) {
                unflipped.add(orientation);
            }
        }
        return Collections.unmodifiableList(unflipped);
    }

    private List<PieceOrientation> generateAllUniqueOrientations() {
        int[][] trimmed = trimShape(this.baseShape);
        List<PieceOrientation> unique = new ArrayList<PieceOrientation>();
        Set<String> seenKeys = new HashSet<String>();

        // Pass 1: pure clockwise rotations (unflipped first so reachable shapes stay unflipped)
        int[][] current = trimmed;
        for (int i = 0; i < 4; i++) {
            int degrees = i * 90;
            if (i > 0) {
                current = rotate90Clockwise(current);
            }
            String key = shapeKey(current);
            if (seenKeys.add(key)) {
                unique.add(new PieceOrientation(current, degrees, false));
            }
        }

        // Pass 2: rotate clockwise by degrees, then flip horizontally ({R deg + F H})
        current = trimmed;
        for (int i = 0; i < 4; i++) {
            int degrees = i * 90;
            if (i > 0) {
                current = rotate90Clockwise(current);
            }
            int[][] flipped = flipHorizontal(current);
            String key = shapeKey(flipped);
            if (seenKeys.add(key)) {
                unique.add(new PieceOrientation(flipped, degrees, true));
            }
        }

        return Collections.unmodifiableList(unique);
    }

    private static void validateShape(int[][] shape) {
        if (shape == null || shape.length == 0 || shape[0] == null || shape[0].length == 0) {
            throw new IllegalArgumentException("Piece baseShape must be a non-empty 2D array.");
        }
        int cols = shape[0].length;
        boolean hasSolidCell = false;
        for (int r = 0; r < shape.length; r++) {
            if (shape[r] == null || shape[r].length != cols) {
                throw new IllegalArgumentException("Piece baseShape must be rectangular.");
            }
            for (int c = 0; c < cols; c++) {
                int val = shape[r][c];
                if (val != 0 && val != 1) {
                    throw new IllegalArgumentException(
                            "Piece baseShape cells must be 0 or 1, found: " + val);
                }
                if (val == 1) {
                    hasSolidCell = true;
                }
            }
        }
        if (!hasSolidCell) {
            throw new IllegalArgumentException("Piece baseShape must contain at least one 1 cell.");
        }
    }

    private static int[][] trimShape(int[][] shape) {
        int minRow = shape.length;
        int maxRow = -1;
        int minCol = shape[0].length;
        int maxCol = -1;

        for (int r = 0; r < shape.length; r++) {
            for (int c = 0; c < shape[r].length; c++) {
                if (shape[r][c] == 1) {
                    if (r < minRow) {
                        minRow = r;
                    }
                    if (r > maxRow) {
                        maxRow = r;
                    }
                    if (c < minCol) {
                        minCol = c;
                    }
                    if (c > maxCol) {
                        maxCol = c;
                    }
                }
            }
        }

        int trimmedRows = maxRow - minRow + 1;
        int trimmedCols = maxCol - minCol + 1;
        int[][] trimmed = new int[trimmedRows][trimmedCols];
        for (int r = 0; r < trimmedRows; r++) {
            for (int c = 0; c < trimmedCols; c++) {
                trimmed[r][c] = shape[minRow + r][minCol + c];
            }
        }
        return trimmed;
    }

    private static int[][] rotate90Clockwise(int[][] matrix) {
        int rows = matrix.length;
        int cols = matrix[0].length;
        int[][] rotated = new int[cols][rows];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                rotated[c][rows - 1 - r] = matrix[r][c];
            }
        }
        return rotated;
    }

    private static int[][] flipHorizontal(int[][] matrix) {
        int rows = matrix.length;
        int cols = matrix[0].length;
        int[][] flipped = new int[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                flipped[r][cols - 1 - c] = matrix[r][c];
            }
        }
        return flipped;
    }

    private static String shapeKey(int[][] matrix) {
        int rows = matrix.length;
        int cols = matrix[0].length;
        StringBuilder sb = new StringBuilder(rows * cols + 8);
        sb.append(rows).append('x').append(cols).append(':');
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                sb.append(matrix[r][c]);
            }
        }
        return sb.toString();
    }

    private static int[][] copyGrid(int[][] source) {
        int[][] copy = new int[source.length][];
        for (int r = 0; r < source.length; r++) {
            copy[r] = Arrays.copyOf(source[r], source[r].length);
        }
        return copy;
    }
}
