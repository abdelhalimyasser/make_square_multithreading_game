package edu.fcai.os2.make_square_multithreading_game.model;

import java.util.List;

/**
 * Formats completed puzzle {@link Solution}s into the exact textual output format
 * specified by the Make a Square assignment.
 */
public class SolutionFormatter {
    private static final String NO_SOLUTION_TEXT = "No solution possible";

    /**
     * Formats all solutions into a single string where each solution is rendered as a 4x4 grid
     * of piece IDs and consecutive solutions are separated by a blank line.
     * If the list is {@code null} or empty, returns {@link #formatNoSolution()}.
     *
     * @param solutions list of solutions to format
     * @return formatted textual output
     * @throws IllegalArgumentException if {@code solutions} contains a {@code null} element
     */
    public String formatAll(List<Solution> solutions) {
        if (solutions == null || solutions.isEmpty()) {
            return formatNoSolution();
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < solutions.size(); i++) {
            Solution solution = solutions.get(i);
            if (solution == null) {
                throw new IllegalArgumentException("Solutions list must not contain null entries.");
            }
            if (i > 0) {
                sb.append("\n\n");
            }
            appendSolutionGrid(sb, solution.getGridCopy());
        }
        return sb.toString();
    }

    /**
     * Returns the exact message required when no solution exists.
     *
     * @return {@code "No solution possible"}
     */
    public String formatNoSolution() {
        return NO_SOLUTION_TEXT;
    }

    private static void appendSolutionGrid(StringBuilder sb, int[][] grid) {
        boolean hasMultiDigitId = false;
        for (int r = 0; r < Board.SIZE; r++) {
            for (int c = 0; c < Board.SIZE; c++) {
                if (grid[r][c] >= 10) {
                    hasMultiDigitId = true;
                    break;
                }
            }
            if (hasMultiDigitId) {
                break;
            }
        }

        for (int r = 0; r < Board.SIZE; r++) {
            if (r > 0) {
                sb.append('\n');
            }
            for (int c = 0; c < Board.SIZE; c++) {
                if (hasMultiDigitId && c > 0) {
                    sb.append(' ');
                }
                sb.append(grid[r][c]);
            }
        }
    }
}
