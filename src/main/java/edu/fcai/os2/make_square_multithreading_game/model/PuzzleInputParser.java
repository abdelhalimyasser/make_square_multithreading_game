package edu.fcai.os2.make_square_multithreading_game.model;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Reads custom puzzle definitions from text files or {@link Reader} streams using
 * the assignment format: piece count on the first line, followed by each piece's
 * {@code rows cols} header and {@code rows} lines of {@code 0}/{@code 1} shape data.
 */
public class PuzzleInputParser {
    private static final char UTF8_BOM = '\uFEFF';

    /**
     * Parses puzzle pieces from the specified UTF-8 text file.
     *
     * @param file input file containing one puzzle definition
     * @return unmodifiable list of parsed {@link Piece}s with 1-based IDs
     * @throws IOException              if an I/O error occurs while reading the file
     * @throws IllegalArgumentException if {@code file} is {@code null} or the file format is invalid
     */
    public List<Piece> parse(File file) throws IOException {
        if (file == null) {
            throw new IllegalArgumentException("Input file cannot be null.");
        }
        try (BufferedReader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            return parse(reader);
        }
    }

    /**
     * Parses puzzle pieces from the given character {@link Reader}.
     * The caller remains responsible for closing {@code reader}.
     *
     * @param reader character stream containing one puzzle definition
     * @return unmodifiable list of parsed {@link Piece}s with 1-based IDs
     * @throws IOException              if an I/O error occurs while reading
     * @throws IllegalArgumentException if {@code reader} is {@code null} or the input format is invalid
     */
    public List<Piece> parse(Reader reader) throws IOException {
        if (reader == null) {
            throw new IllegalArgumentException("Input reader cannot be null.");
        }
        BufferedReader br = (reader instanceof BufferedReader)
                ? (BufferedReader) reader
                : new BufferedReader(reader);

        LineCursor cursor = new LineCursor(br);
        String firstLine = cursor.nextNonBlankLine();
        if (firstLine == null) {
            throw new IllegalArgumentException("Input is empty; expected piece count.");
        }

        int pieceCount = parseSinglePositiveInt(firstLine, cursor.lineNumber, "piece count");
        List<Piece> pieces = new ArrayList<Piece>(Math.min(pieceCount, 16));

        for (int pieceId = 1; pieceId <= pieceCount; pieceId++) {
            String headerLine = cursor.nextNonBlankLine();
            if (headerLine == null) {
                throw new IllegalArgumentException(
                        "Unexpected end of input before dimensions of piece #" + pieceId + ".");
            }
            int[] dims = parseDimensions(headerLine, cursor.lineNumber, pieceId);
            int rows = dims[0];
            int cols = dims[1];

            List<int[]> parsedRows = new ArrayList<int[]>(Math.min(rows, 16));
            for (int r = 0; r < rows; r++) {
                String shapeLine = cursor.nextNonBlankLine();
                if (shapeLine == null) {
                    throw new IllegalArgumentException(
                            "Unexpected end of input while reading row " + (r + 1)
                                    + " of " + rows + " for piece #" + pieceId + ".");
                }
                int[] rowCells = parseShapeRow(shapeLine, cols, cursor.lineNumber, pieceId, r + 1);
                parsedRows.add(rowCells);
            }

            int[][] shape = parsedRows.toArray(new int[parsedRows.size()][]);
            pieces.add(new Piece(pieceId, "Piece " + pieceId, shape));
        }

        String trailing = cursor.nextNonBlankLine();
        if (trailing != null) {
            throw new IllegalArgumentException(
                    "Unexpected trailing content at line " + cursor.lineNumber + ": '" + trailing + "'.");
        }

        return Collections.unmodifiableList(pieces);
    }

    /**
     * Checks whether the given file exists, is a regular file, and conforms to the puzzle input format.
     *
     * @param file file to validate
     * @return {@code true} if the file can be parsed cleanly, {@code false} otherwise
     */
    public boolean validateFormat(File file) {
        if (file == null || !file.exists() || !file.isFile()) {
            return false;
        }
        try {
            parse(file);
            return true;
        } catch (IOException | IllegalArgumentException ex) {
            return false;
        }
    }

    private static int parseSinglePositiveInt(String line, int lineNumber, String fieldName) {
        String[] tokens = line.split("\\s+");
        if (tokens.length != 1) {
            throw new IllegalArgumentException(
                    "Expected a single integer for " + fieldName + " at line " + lineNumber
                            + ", found: '" + line + "'.");
        }
        int value;
        try {
            value = Integer.parseInt(tokens[0]);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(
                    "Invalid integer for " + fieldName + " at line " + lineNumber
                            + ": '" + tokens[0] + "'.", ex);
        }
        if (value <= 0) {
            throw new IllegalArgumentException(
                    "Expected a positive integer for " + fieldName + " at line " + lineNumber
                            + ", got: " + value + ".");
        }
        return value;
    }

    private static int[] parseDimensions(String line, int lineNumber, int pieceId) {
        String[] tokens = line.split("\\s+");
        if (tokens.length != 2) {
            throw new IllegalArgumentException(
                    "Expected 'rows cols' for piece #" + pieceId + " at line " + lineNumber
                            + ", found: '" + line + "'.");
        }
        int rows;
        int cols;
        try {
            rows = Integer.parseInt(tokens[0]);
            cols = Integer.parseInt(tokens[1]);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(
                    "Invalid dimensions for piece #" + pieceId + " at line " + lineNumber
                            + ": '" + line + "'.", ex);
        }
        if (rows <= 0 || cols <= 0) {
            throw new IllegalArgumentException(
                    "Piece #" + pieceId + " dimensions must be positive at line " + lineNumber
                            + ", got: " + rows + "x" + cols + ".");
        }
        return new int[]{rows, cols};
    }

    private static int[] parseShapeRow(String line, int expectedCols, int lineNumber,
                                       int pieceId, int rowNumber) {
        String compact = removeWhitespace(line);
        if (compact.length() != expectedCols) {
            throw new IllegalArgumentException(
                    "Piece #" + pieceId + " row " + rowNumber + " at line " + lineNumber
                            + " must have " + expectedCols + " columns, found " + compact.length() + ".");
        }
        int[] row = new int[expectedCols];
        for (int c = 0; c < expectedCols; c++) {
            char ch = compact.charAt(c);
            if (ch == '0') {
                row[c] = 0;
            } else if (ch == '1') {
                row[c] = 1;
            } else {
                throw new IllegalArgumentException(
                        "Invalid character '" + ch + "' in piece #" + pieceId
                                + " at line " + lineNumber + "; only '0' and '1' are allowed.");
            }
        }
        return row;
    }

    private static String removeWhitespace(String input) {
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            if (!Character.isWhitespace(ch)) {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    private static final class LineCursor {
        private final BufferedReader reader;
        private int lineNumber;
        private boolean bomChecked;

        private LineCursor(BufferedReader reader) {
            this.reader = reader;
            this.lineNumber = 0;
            this.bomChecked = false;
        }

        private String nextNonBlankLine() throws IOException {
            String raw;
            while ((raw = this.reader.readLine()) != null) {
                this.lineNumber++;
                if (!this.bomChecked) {
                    this.bomChecked = true;
                    if (!raw.isEmpty() && raw.charAt(0) == UTF8_BOM) {
                        raw = raw.substring(1);
                    }
                }
                String trimmed = raw.trim();
                if (!trimmed.isEmpty()) {
                    return trimmed;
                }
            }
            return null;
        }
    }
}
