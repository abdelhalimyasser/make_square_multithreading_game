package edu.fcai.os2.make_square_multithreading_game.ui;

import edu.fcai.os2.make_square_multithreading_game.model.Board;
import edu.fcai.os2.make_square_multithreading_game.model.Piece;
import edu.fcai.os2.make_square_multithreading_game.model.PieceType;
import edu.fcai.os2.make_square_multithreading_game.model.WorkerStatus;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeType;

/**
 * Reusable JavaFX card component rendering a 4x4 deep-black puzzle board for either a live
 * {@code SolverWorker} thread or a discovered unique solution.
 *
 * <p>Uses lock-free frame coalescing ({@link AtomicReference} + {@link AtomicBoolean}) so rapid
 * backtracking updates at 0 ms delay coalesce into the latest board state without flooding the
 * JavaFX Application Thread event queue.
 */
public class BoardView extends VBox {

    /**
     * Immutable frame payload queued for coalesced rendering on the JavaFX Application Thread.
     *
     * @param snapshot latest 4x4 grid snapshot (may be {@code null} for status-only updates)
     * @param status   worker execution status (may be {@code null} for static solution cards)
     */
    public record PendingFrame(int[][] snapshot, WorkerStatus status) {
    }

    private record CellTheme(Color fill, Color border, Color textFill, String labelText) {
    }

    private static final Color BOARD_WELL_BG = Color.web("#0A0A0C");
    private static final Color EMPTY_CELL_FILL = Color.web("#121215");
    private static final Color EMPTY_CELL_BORDER = Color.web("#222227");
    private static final Color DARK_INK = Color.web("#111113");
    private static final Color LIGHT_INK = Color.web("#F2F2F5");

    /**
     * Curated matte, desaturated mineral/earth tones harmonized against #0A0A0C deep black.
     * Deliberately excludes purple, violet, indigo, cyan, magenta, and neon saturation.
     */
    private static final String[] PIECE_HEX_PALETTE = {
        "#D99B38", // Solid Ochre Gold
        "#CC4B3E", // Solid Crimson Terracotta
        "#3B78A8", // Solid Steel Blue
        "#3E9461", // Solid Forest Green
        "#2F8C8C", // Solid Deep Teal
        "#D67A38", // Solid Burnt Amber
        "#B85A4B", // Solid Brick Red
        "#7A9A3E", // Solid Olive Green
        "#A6754B", // Solid Warm Bronze
        "#46826B", // Solid Pine Green
        "#C4882F", // Solid Harvest Amber
        "#4F6D8E", // Solid Slate Blue
        "#AD543B", // Solid Rust Red
        "#5F8F5E", // Solid Moss Green
        "#BFA054", // Solid Brass Sand
        "#3E6E78"  // Solid Petrol Teal
    };

    private static final double WORKER_CARD_WIDTH = 228.0;
    private static final double WORKER_CELL_SIZE = 44.0;
    private static final double SOLUTION_CARD_WIDTH = 190.0;
    private static final double SOLUTION_CELL_SIZE = 34.0;
    private static final double CELL_ARC = 6.0; // 3px corner radius

    private final int workerId;
    private final Label titleLabel;
    private final Label statusLabel;
    private final Rectangle[][] cells;
    private final Label[][] cellLabels;
    private final int[][] renderedIds;
    private final Map<Integer, CellTheme> cellThemes;

    private final AtomicReference<PendingFrame> pendingFrame = new AtomicReference<>();
    private final AtomicBoolean renderScheduled = new AtomicBoolean(false);

    private WorkerStatus renderedStatus;

    /**
     * Creates a live worker board card with default deterministic piece colors.
     *
     * @param workerId unique worker identifier
     * @param title    human-readable worker label (piece and orientation)
     */
    public BoardView(int workerId, String title) {
        this(workerId, title, Collections.emptyMap());
    }

    /**
     * Creates a live worker board card using a prebuilt {@code pieceId -> Color} map.
     *
     * @param workerId    unique worker identifier
     * @param title       human-readable worker label (piece and orientation)
     * @param pieceColors deterministic piece color map for the current run
     */
    public BoardView(int workerId, String title, Map<Integer, Color> pieceColors) {
        this(workerId, "W#" + workerId, formatWorkerSubtitle(title), title, pieceColors, false);
        applyStatusOnFxThread(WorkerStatus.RUNNING);
    }

    private BoardView(
            int workerId,
            String idBadgeText,
            String subtitleText,
            String fullTooltip,
            Map<Integer, Color> pieceColors,
            boolean compactSolutionMode) {

        this.workerId = workerId;
        this.cells = new Rectangle[Board.SIZE][Board.SIZE];
        this.cellLabels = new Label[Board.SIZE][Board.SIZE];
        this.renderedIds = new int[Board.SIZE][Board.SIZE];
        for (int r = 0; r < Board.SIZE; r++) {
            Arrays.fill(this.renderedIds[r], -1);
        }
        this.cellThemes = buildThemeCache(pieceColors);

        getStyleClass().add(compactSolutionMode ? "solution-card" : "worker-card");
        double cardWidth = compactSolutionMode ? SOLUTION_CARD_WIDTH : WORKER_CARD_WIDTH;
        setMinWidth(cardWidth);
        setPrefWidth(cardWidth);
        setMaxWidth(cardWidth);
        setSpacing(compactSolutionMode ? 8.0 : 10.0);
        setPadding(new Insets(compactSolutionMode ? 10.0 : 12.0));

        Label idBadge = new Label(idBadgeText);
        idBadge.getStyleClass().add("worker-id-tag");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        this.statusLabel = new Label(compactSolutionMode ? "4x4" : WorkerStatus.RUNNING.name());
        this.statusLabel.getStyleClass().add(compactSolutionMode ? "solution-meta-badge" : "status-badge");

        HBox topRow = new HBox(8.0, idBadge, spacer, this.statusLabel);
        topRow.setAlignment(Pos.CENTER_LEFT);

        this.titleLabel = new Label(subtitleText);
        this.titleLabel.getStyleClass().add("worker-title");
        this.titleLabel.setMaxWidth(Double.MAX_VALUE);
        if (fullTooltip != null && !fullTooltip.isBlank()) {
            Tooltip.install(this.titleLabel, new Tooltip(fullTooltip));
        }

        VBox headerBox = new VBox(4.0, topRow);
        if (!compactSolutionMode) {
            headerBox.getChildren().add(this.titleLabel);
        }

        double cellSize = compactSolutionMode ? SOLUTION_CELL_SIZE : WORKER_CELL_SIZE;
        GridPane gridPane = new GridPane();
        gridPane.setHgap(3.0);
        gridPane.setVgap(3.0);
        gridPane.setAlignment(Pos.CENTER);

        for (int r = 0; r < Board.SIZE; r++) {
            for (int c = 0; c < Board.SIZE; c++) {
                Rectangle rect = new Rectangle(cellSize, cellSize);
                rect.setArcWidth(CELL_ARC);
                rect.setArcHeight(CELL_ARC);
                rect.setFill(EMPTY_CELL_FILL);
                rect.setStroke(EMPTY_CELL_BORDER);
                rect.setStrokeWidth(1.0);
                rect.setStrokeType(StrokeType.INSIDE);

                Label cellLabel = new Label();
                cellLabel.getStyleClass().add(compactSolutionMode ? "cell-id-label-compact" : "cell-id-label");
                cellLabel.setMouseTransparent(true);

                StackPane cellStack = new StackPane(rect, cellLabel);
                cellStack.setAlignment(Pos.CENTER);
                cellStack.setMinSize(cellSize, cellSize);
                cellStack.setPrefSize(cellSize, cellSize);
                cellStack.setMaxSize(cellSize, cellSize);

                this.cells[r][c] = rect;
                this.cellLabels[r][c] = cellLabel;
                gridPane.add(cellStack, c, r);
            }
        }

        StackPane boardWell = new StackPane(gridPane);
        boardWell.getStyleClass().add("board-well");
        boardWell.setPadding(new Insets(compactSolutionMode ? 6.0 : 7.0));
        boardWell.setAlignment(Pos.CENTER);

        getChildren().addAll(headerBox, boardWell);
    }

    /**
     * Creates a compact static 4x4 board card for displaying a discovered unique solution.
     *
     * @param solutionIndex 1-based display index of the solution
     * @param grid          4x4 completed solution grid
     * @param pieceColors   deterministic piece color map for the run
     * @return configured read-only solution card
     */
    public static BoardView createSolutionCard(
            int solutionIndex,
            int[][] grid,
            Map<Integer, Color> pieceColors) {
        BoardView card = new BoardView(
                solutionIndex,
                "Solution #" + solutionIndex,
                "",
                "Unique Solution #" + solutionIndex,
                pieceColors,
                true);
        card.applyGridOnFxThread(grid);
        return card;
    }

    /**
     * Builds a deterministic {@code pieceId -> Color} map from the ordered pieces in a
     * {@link edu.fcai.os2.make_square_multithreading_game.model.SolverConfig}.
     *
     * @param pieces ordered list of pieces for the upcoming run
     * @return unmodifiable deterministic color mapping keyed by piece ID
     */
    public static Map<Integer, Color> buildPieceColorMap(List<Piece> pieces) {
        if (pieces == null || pieces.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Integer, Color> map = new LinkedHashMap<>(pieces.size());
        for (int i = 0; i < pieces.size(); i++) {
            Piece piece = pieces.get(i);
            if (piece != null) {
                map.put(piece.getId(), Color.web(PIECE_HEX_PALETTE[i % PIECE_HEX_PALETTE.length]));
            }
        }
        return Collections.unmodifiableMap(map);
    }

    /**
     * Returns a harmonious matte preview color for a standard Tetris {@link PieceType}
     * used in the sidebar piece selector.
     *
     * @param type standard Tetris piece type
     * @return matte preview {@link Color}
     */
    public static Color getPresetPreviewColor(PieceType type) {
        if (type == null) {
            return Color.web(PIECE_HEX_PALETTE[0]);
        }
        return switch (type) {
            case I -> Color.web("#3B78A8");
            case O -> Color.web("#D99B38");
            case T -> Color.web("#A6754B");
            case L -> Color.web("#D67A38");
            case J -> Color.web("#2F8C8C");
            case S -> Color.web("#3E9461");
            case Z -> Color.web("#CC4B3E");
        };
    }

    public int getWorkerId() {
        return this.workerId;
    }

    /**
     * Submits a board snapshot and worker status for coalesced rendering on the JavaFX thread.
     * Safe to invoke at high frequency from background worker threads.
     *
     * @param snapshot 4x4 board grid snapshot (0 for empty, positive piece ID for occupied)
     * @param status   current worker execution status
     */
    public void render(int[][] snapshot, WorkerStatus status) {
        pendingFrame.set(new PendingFrame(snapshot, status));
        if (renderScheduled.compareAndSet(false, true)) {
            Platform.runLater(this::flushPendingRender);
        }
    }

    /**
     * Updates the worker status badge on the JavaFX thread while preserving the last rendered board.
     *
     * @param status terminal or updated worker status
     */
    public void updateStatus(WorkerStatus status) {
        if (status == null) {
            return;
        }
        PendingFrame current = pendingFrame.get();
        int[][] snapshot = (current != null) ? current.snapshot() : null;
        render(snapshot, status);
    }

    private void flushPendingRender() {
        renderScheduled.set(false);
        PendingFrame frame = pendingFrame.getAndSet(null);
        if (frame != null) {
            applyFrameOnFxThread(frame.snapshot(), frame.status());
        }
        // Re-check in case a worker wrote a newer frame concurrently right before renderScheduled reset.
        if (pendingFrame.get() != null && renderScheduled.compareAndSet(false, true)) {
            Platform.runLater(this::flushPendingRender);
        }
    }

    private void applyFrameOnFxThread(int[][] snapshot, WorkerStatus status) {
        if (snapshot != null) {
            applyGridOnFxThread(snapshot);
        }
        if (status != null) {
            applyStatusOnFxThread(status);
        }
    }

    private void applyGridOnFxThread(int[][] snapshot) {
        if (snapshot == null || snapshot.length < Board.SIZE) {
            return;
        }
        for (int r = 0; r < Board.SIZE; r++) {
            int[] row = snapshot[r];
            if (row == null || row.length < Board.SIZE) {
                continue;
            }
            for (int c = 0; c < Board.SIZE; c++) {
                int pieceId = row[c];
                if (this.renderedIds[r][c] == pieceId) {
                    continue;
                }
                this.renderedIds[r][c] = pieceId;
                Rectangle rect = this.cells[r][c];
                Label label = this.cellLabels[r][c];
                if (pieceId <= 0) {
                    rect.setFill(EMPTY_CELL_FILL);
                    rect.setStroke(EMPTY_CELL_BORDER);
                    label.setText("");
                } else {
                    CellTheme theme = themeForPieceId(pieceId);
                    rect.setFill(theme.fill());
                    rect.setStroke(theme.border());
                    label.setTextFill(theme.textFill());
                    label.setText(theme.labelText());
                }
            }
        }
    }

    private void applyStatusOnFxThread(WorkerStatus status) {
        if (status == null || status == this.renderedStatus) {
            return;
        }
        this.renderedStatus = status;
        statusLabel.setText(status.name());
        statusLabel.getStyleClass().removeAll(
                "status-running",
                "status-completed",
                "status-cancelled",
                "status-failed");
        switch (status) {
            case RUNNING -> statusLabel.getStyleClass().add("status-running");
            case COMPLETED -> statusLabel.getStyleClass().add("status-completed");
            case CANCELLED -> statusLabel.getStyleClass().add("status-cancelled");
            case FAILED -> statusLabel.getStyleClass().add("status-failed");
        }
    }

    private CellTheme themeForPieceId(int pieceId) {
        return cellThemes.computeIfAbsent(pieceId, id -> {
            Color fallback = Color.web(PIECE_HEX_PALETTE[Math.floorMod(id - 1, PIECE_HEX_PALETTE.length)]);
            return createCellTheme(id, fallback);
        });
    }

    private static Map<Integer, CellTheme> buildThemeCache(Map<Integer, Color> pieceColors) {
        Map<Integer, CellTheme> map = new HashMap<>();
        if (pieceColors != null) {
            for (Map.Entry<Integer, Color> entry : pieceColors.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    map.put(entry.getKey(), createCellTheme(entry.getKey(), entry.getValue()));
                }
            }
        }
        return map;
    }

    private static CellTheme createCellTheme(int pieceId, Color baseColor) {
        Color border = baseColor.interpolate(BOARD_WELL_BG, 0.34);
        double luminance = 0.2126 * baseColor.getRed()
                + 0.7152 * baseColor.getGreen()
                + 0.0722 * baseColor.getBlue();
        Color textColor = (luminance > 0.48) ? DARK_INK : LIGHT_INK;
        return new CellTheme(baseColor, border, textColor, Integer.toString(pieceId));
    }

    private static String formatWorkerSubtitle(String rawTitle) {
        if (rawTitle == null || rawTitle.isBlank()) {
            return "Anchor Orientation";
        }
        int dashIdx = rawTitle.indexOf('—');
        if (dashIdx >= 0 && dashIdx + 1 < rawTitle.length()) {
            return rawTitle.substring(dashIdx + 1).trim();
        }
        return rawTitle.trim();
    }
}
