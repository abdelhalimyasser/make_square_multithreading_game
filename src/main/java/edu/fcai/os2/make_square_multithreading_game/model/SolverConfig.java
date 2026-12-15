package edu.fcai.os2.make_square_multithreading_game.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record SolverConfig(List<Piece> pieces, int animationDelayMs, boolean allowFlip) {

    public SolverConfig {
        pieces = (pieces == null)
                ? List.of()
                : Collections.unmodifiableList(new ArrayList<>(pieces));
    }

    public List<Piece> getPieces() {
        return this.pieces;
    }

    public int getAnimationDelayMs() {
        return this.animationDelayMs;
    }

    public boolean allowsFlip() {
        return this.allowFlip;
    }

    public int getTotalCellCount() {
        int total = 0;
        for (Piece piece : this.pieces) {
            if (piece != null) {
                total += piece.getCellCount();
            }
        }
        return total;
    }

    public boolean hasExactBoardArea() {
        return getTotalCellCount() == Board.SIZE * Board.SIZE;
    }

    public boolean validate() {
        return getValidationErrors().isEmpty();
    }

    public List<String> getValidationErrors() {
        List<String> errors = new ArrayList<>();
        boolean hasNullPiece = false;

        if (this.pieces.isEmpty()) {
            errors.add("At least one piece must be provided.");
        } else {
            Set<Integer> seenIds = new HashSet<>();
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

    public static SolverConfig fromTetrisCounts(Map<PieceType, Integer> counts, int delayMs, boolean allowFlip) {
        List<Piece> pieceList = new ArrayList<>();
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