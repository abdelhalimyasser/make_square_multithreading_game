package edu.fcai.os2.make_square_multithreading_game.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Holds all input data and execution parameters required for one puzzle run,
 * together with validation helpers.
 */
public class SolverConfig {
    private final List<Piece> pieces;
    private final int animationDelayMs;
    private final boolean allowFlip;

    /**
     * Creates a solver configuration for the specified pieces, animation delay, and flip setting.
     * Invalid puzzle parameters are preserved so callers can inspect them via {@link #validate()}
     * and {@link #getValidationErrors()}.
     *
     * @param pieces    list of puzzle pieces (may be {@code null} or empty, treated as empty list)
     * @param delayMs   visualization delay in milliseconds between board updates
     * @param allowFlip whether pieces may be flipped horizontally in addition to rotated
     */
    public SolverConfig(List<Piece> pieces, int delayMs, boolean allowFlip) {
        if (pieces == null) {
            this.pieces = Collections.emptyList();
        } else {
            this.pieces = Collections.unmodifiableList(new ArrayList<Piece>(pieces));
        }
        this.animationDelayMs = delayMs;
        this.allowFlip = allowFlip;
    }

    /**
     * Returns an unmodifiable list of pieces configured for this puzzle.
     *
     * @return list of pieces
     */
    public List<Piece> getPieces() {
        return this.pieces;
    }

    /**
     * Returns the configured visualization animation delay in milliseconds.
     *
     * @return animation delay in milliseconds
     */
    public int getAnimationDelayMs() {
        return this.animationDelayMs;
    }

    /**
     * Indicates whether horizontal flipping is allowed for pieces in this run.
     *
     * @return {@code true} if flipping is allowed, {@code false} otherwise
     */
    public boolean allowsFlip() {
        return this.allowFlip;
    }

    /**
     * Computes the total number of solid cells across all non-null pieces in this configuration.
     *
     * @return total solid cell count
     */
    public int getTotalCellCount() {
        int total = 0;
        for (Piece piece : this.pieces) {
            if (piece != null) {
                total += piece.getCellCount();
            }
        }
        return total;
    }

    /**
     * Checks whether the total solid cells of all pieces exactly equals the 4x4 board area (16).
     *
     * @return {@code true} if total cell count equals {@code Board.SIZE * Board.SIZE}
     */
    public boolean hasExactBoardArea() {
        return getTotalCellCount() == Board.SIZE * Board.SIZE;
    }

    /**
     * Validates this configuration against all puzzle constraints.
     *
     * @return {@code true} if there are no validation errors, {@code false} otherwise
     */
    public boolean validate() {
        return getValidationErrors().isEmpty();
    }

    /**
     * Collects all human-readable validation error messages for this configuration.
     *
     * @return unmodifiable list of validation errors (empty if configuration is valid)
     */
    public List<String> getValidationErrors() {
        List<String> errors = new ArrayList<String>();
        boolean hasNullPiece = false;

        if (this.pieces.isEmpty()) {
            errors.add("At least one piece must be provided.");
        } else {
            Set<Integer> seenIds = new HashSet<Integer>();
            for (Piece piece : this.pieces) {
                if (piece == null) {
                    if (!hasNullPiece) {
                        errors.add("Pieces list must not contain null entries.");
                        hasNullPiece = true;
                    }
                    continue;
                }
                if (!seenIds.add(piece.getId())) {
                    errors.add("Each piece must have a unique ID (duplicate ID: " + piece.getId() + ").");
                }
                if (!canFitOnBoard(piece, this.allowFlip)) {
                    errors.add("Piece '" + piece.getName() + "' cannot fit within the 4x4 board.");
                }
            }
        }

        if (this.animationDelayMs < 0) {
            errors.add("Animation delay cannot be negative.");
        }

        if (!this.pieces.isEmpty() && !hasNullPiece && !hasExactBoardArea()) {
            int requiredArea = Board.SIZE * Board.SIZE;
            errors.add("Total piece cells must equal " + requiredArea
                    + " for a 4x4 board, but got " + getTotalCellCount() + ".");
        }

        return Collections.unmodifiableList(errors);
    }

    /**
     * Builds a {@link SolverConfig} from counts of predefined standard Tetris {@link PieceType}s.
     * Pieces are assigned sequential 1-based IDs in deterministic {@link PieceType} enum order.
     *
     * @param counts    map of piece types to desired counts (may be {@code null} or empty)
     * @param delayMs   animation delay in milliseconds
     * @param allowFlip whether pieces may be flipped horizontally
     * @return constructed {@link SolverConfig}
     * @throws IllegalArgumentException if {@code counts} contains a {@code null} key or negative count
     */
    public static SolverConfig fromTetrisCounts(Map<PieceType, Integer> counts, int delayMs, boolean allowFlip) {
        List<Piece> pieceList = new ArrayList<Piece>();
        if (counts != null) {
            if (counts.containsKey(null)) {
                throw new IllegalArgumentException("PieceType key in counts map cannot be null.");
            }
            int nextId = 1;
            for (PieceType type : PieceType.values()) {
                Integer count = counts.get(type);
                if (count == null || count == 0) {
                    continue;
                }
                if (count < 0) {
                    throw new IllegalArgumentException(
                            "Piece count cannot be negative for type " + type + ": " + count);
                }
                for (int i = 0; i < count; i++) {
                    pieceList.add(new Piece(nextId++, type));
                }
            }
        }
        return new SolverConfig(pieceList, delayMs, allowFlip);
    }

    private static boolean canFitOnBoard(Piece piece, boolean allowFlip) {
        List<PieceOrientation> orientations = piece.getOrientations(allowFlip);
        for (PieceOrientation orientation : orientations) {
            if (orientation.getRowCount() <= Board.SIZE && orientation.getColCount() <= Board.SIZE) {
                return true;
            }
        }
        return false;
    }
}
