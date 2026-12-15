package edu.fcai.os2.make_square_multithreading_game.ui;

import edu.fcai.os2.make_square_multithreading_game.model.Board;
import edu.fcai.os2.make_square_multithreading_game.model.Piece;
import edu.fcai.os2.make_square_multithreading_game.model.PieceType;
import edu.fcai.os2.make_square_multithreading_game.model.PuzzleInputParser;
import edu.fcai.os2.make_square_multithreading_game.model.Solution;
import edu.fcai.os2.make_square_multithreading_game.model.SolutionFormatter;
import edu.fcai.os2.make_square_multithreading_game.model.SolverConfig;
import edu.fcai.os2.make_square_multithreading_game.model.WorkerStatus;
import edu.fcai.os2.make_square_multithreading_game.solver.SolverCoordinator;
import edu.fcai.os2.make_square_multithreading_game.solver.SolverObserver;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import javafx.animation.AnimationTimer;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.event.EventTarget;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.stage.FileChooser;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * Primary JavaFX controller for Make a Square.
 *
 * <p>Implements {@link SolverObserver} to observe parallel solver workers safely from the JavaFX
 * Application Thread, manages custom cross-platform window chrome actions, handles Tetris preset
 * and {@code .txt} file inputs via {@link PuzzleInputParser}, and renders live worker boards and
 * formatted solutions via {@link SolutionFormatter}.
 */
public class MakeSquareController implements SolverObserver {

    private static final int BOARD_AREA = Board.SIZE * Board.SIZE;
    private static final int MAX_TETRIS_PIECE_COUNT = 16;
    private static final double RESTORE_DRAG_THRESHOLD = 4.0;
    private static final String ICON_MAXIMIZE = "M 1.5 1.5 H 10.5 V 10.5 H 1.5 Z";
    private static final String ICON_RESTORE = "M 3.5 1.5 H 10.5 V 8.5 M 1.5 3.5 H 8.5 V 10.5 H 1.5 Z";

    // Window chrome
    @FXML private BorderPane rootPane;
    @FXML private HBox titleBar;
    @FXML private HBox windowControlsBox;
    @FXML private Button minimizeBtn;
    @FXML private Button maximizeBtn;
    @FXML private SVGPath maximizeIcon;
    @FXML private Button closeBtn;

    // Left sidebar controls
    @FXML private ScrollPane sidebarScrollPane;
    @FXML private Button clearPiecesBtn;
    @FXML private Label cellCounterLabel;
    @FXML private StackPane budgetTrack;
    @FXML private Region budgetFill;
    @FXML private VBox tetrisSelectorContainer;
    @FXML private VBox customFileCard;
    @FXML private Label loadedFileNameLabel;
    @FXML private Label loadedFileMetaLabel;
    @FXML private FlowPane customFilePreviewPane;
    @FXML private Button usePresetsBtn;
    @FXML private Button loadFileBtn;
    @FXML private CheckBox allowFlipCheckBox;
    @FXML private Label delayValueLabel;
    @FXML private Slider delaySlider;
    @FXML private VBox validationBox;
    @FXML private VBox validationMessagesBox;
    @FXML private Button startBtn;
    @FXML private Button stopBtn;

    // Right workspace telemetry & tabs
    @FXML private Region stateIndicatorDot;
    @FXML private Label searchStateLabel;
    @FXML private Label activeWorkersLabel;
    @FXML private Label solutionsCountLabel;
    @FXML private Label elapsedTimeLabel;
    @FXML private Button liveThreadsTabBtn;
    @FXML private Button solutionsTabBtn;
    @FXML private StackPane workspaceStack;
    @FXML private StackPane liveThreadsPane;
    @FXML private ScrollPane threadsScrollPane;
    @FXML private FlowPane boardsFlowPane;
    @FXML private VBox threadsEmptyState;
    @FXML private VBox solutionsPane;
    @FXML private Label solutionsSummaryLabel;
    @FXML private Label copyStatusLabel;
    @FXML private Button copyOutputBtn;
    @FXML private FlowPane solutionsFlowPane;
    @FXML private VBox solutionsEmptyState;
    @FXML private Label solutionsEmptyTitleLabel;
    @FXML private Label solutionsEmptySubLabel;
    @FXML private TextArea solutionsTextArea;

    // Window state
    private Stage stage;
    private WindowResizeHelper resizeHelper;
    private boolean customMaximized;
    private Rectangle2D savedRestoreBounds;
    private boolean draggingWindow;
    private double dragOffsetX;
    private double dragOffsetY;
    private double dragPressScreenX;
    private double dragPressScreenY;

    // Input state
    private final Map<PieceType, Integer> tetrisCounts = new EnumMap<>(PieceType.class);
    private final Map<PieceType, StepperRowRefs> tetrisRows = new EnumMap<>(PieceType.class);
    private List<Piece> customLoadedPieces;
    private File lastChooserDirectory;

    // Solver & thread-safety state
    private final AtomicLong runGeneration = new AtomicLong(0);
    private final AtomicBoolean shuttingDown = new AtomicBoolean(false);
    private final ConcurrentMap<Integer, BoardView> workerBoards = new ConcurrentHashMap<>();
    private final ConcurrentMap<Integer, AtomicReference<BoardView.PendingFrame>> earlyWorkerFrames =
            new ConcurrentHashMap<>();
    private final SolutionFormatter solutionFormatter = new SolutionFormatter();
    private final PuzzleInputParser puzzleInputParser = new PuzzleInputParser();

    private SolverCoordinator coordinator;
    private volatile Map<Integer, Color> activePieceColors = Map.of();

    // FX-thread-only run state
    private final Set<Integer> activeWorkerIds = new HashSet<>();
    private final List<Solution> discoveredSolutions = new ArrayList<>();
    private final Set<String> discoveredSolutionHashes = new HashSet<>();
    private boolean running;
    private long searchStartNanos;
    private long lastDisplayedTenths = -1L;
    private AnimationTimer elapsedTimer;
    private PauseTransition copyFeedbackTimer;

    private record StepperRowRefs(Button minusBtn, Label countLabel, Button plusBtn) {
    }

    /**
     * Explicit public constructor required by {@link javafx.fxml.FXMLLoader}.
     */
    public MakeSquareController() {
    }

    @FXML
    private void initialize() {
        // Eagerly load core model classes at startup so first Start click has zero lazy classload delay.
        new Piece(1, PieceType.O);

        this.coordinator = new SolverCoordinator(createGenerationObserver(runGeneration.get()));

        Tooltip.install(minimizeBtn, new Tooltip("Minimize"));
        Tooltip.install(maximizeBtn, new Tooltip("Maximize"));
        Tooltip.install(closeBtn, new Tooltip("Close"));

        initTetrisSelector();
        initSolverSettings();
        initElapsedTimer();

        budgetTrack.widthProperty().addListener((obs, oldW, newW) -> updateCellBudgetUI());
        updateCellBudgetUI();
        setSearchState("Idle", "state-dot-idle");
        showTab(true);
    }

    /**
     * Attaches the primary undecorated stage and resize helper for custom title bar interactions.
     *
     * @param stage        primary undecorated stage
     * @param resizeHelper installed 8-direction resize helper
     */
    public void attachStage(Stage stage, WindowResizeHelper resizeHelper) {
        this.stage = stage;
        this.resizeHelper = resizeHelper;
        installTitleBarInteractions();
    }

    /**
     * Stops timers, ignores further solver callbacks, and shuts down the active coordinator pool.
     * Safe to invoke multiple times (e.g., from both the Close button and {@code Application.stop()}).
     */
    public void shutdown() {
        if (!shuttingDown.compareAndSet(false, true)) {
            return;
        }
        runGeneration.incrementAndGet();
        if (elapsedTimer != null) {
            elapsedTimer.stop();
        }
        if (copyFeedbackTimer != null) {
            copyFeedbackTimer.stop();
        }
        SolverCoordinator current = this.coordinator;
        if (current != null) {
            current.shutdown();
        }
    }

    // =========================================================================
    // Custom Cross-Platform Window Chrome Actions
    // =========================================================================

    private void installTitleBarInteractions() {
        titleBar.setOnMousePressed(this::handleTitleBarMousePressed);
        titleBar.setOnMouseDragged(this::handleTitleBarMouseDragged);
        titleBar.setOnMouseReleased(event -> draggingWindow = false);
        titleBar.setOnMouseClicked(this::handleTitleBarMouseClicked);
    }

    private void handleTitleBarMousePressed(MouseEvent event) {
        if (stage == null || event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        if (isDescendantOf(event.getTarget(), windowControlsBox)) {
            draggingWindow = false;
            return;
        }
        if (resizeHelper != null && (resizeHelper.isResizing() || resizeHelper.isInResizeZone(event))) {
            draggingWindow = false;
            return;
        }
        draggingWindow = true;
        dragPressScreenX = event.getScreenX();
        dragPressScreenY = event.getScreenY();
        dragOffsetX = event.getScreenX() - stage.getX();
        dragOffsetY = event.getScreenY() - stage.getY();
    }

    private void handleTitleBarMouseDragged(MouseEvent event) {
        if (!draggingWindow || stage == null || (resizeHelper != null && resizeHelper.isResizing())) {
            return;
        }

        if (customMaximized) {
            double dist = Math.hypot(
                    event.getScreenX() - dragPressScreenX,
                    event.getScreenY() - dragPressScreenY);
            if (dist < RESTORE_DRAG_THRESHOLD) {
                return;
            }
            double currentWidth = Math.max(1.0, stage.getWidth());
            double ratioX = Math.max(0.1, Math.min(0.9, (event.getScreenX() - stage.getX()) / currentWidth));

            double restoreW = (savedRestoreBounds != null) ? savedRestoreBounds.getWidth() : 1240.0;
            double restoreH = (savedRestoreBounds != null) ? savedRestoreBounds.getHeight() : 780.0;

            customMaximized = false;
            if (resizeHelper != null) {
                resizeHelper.setMaximized(false);
            }
            updateMaximizeVisuals();

            double newX = event.getScreenX() - (restoreW * ratioX);
            double newY = event.getScreenY() - Math.min(20.0, dragOffsetY);
            stage.setWidth(restoreW);
            stage.setHeight(restoreH);
            stage.setX(newX);
            stage.setY(newY);

            dragOffsetX = event.getScreenX() - newX;
            dragOffsetY = event.getScreenY() - newY;
            return;
        }

        stage.setX(event.getScreenX() - dragOffsetX);
        stage.setY(event.getScreenY() - dragOffsetY);
    }

    private void handleTitleBarMouseClicked(MouseEvent event) {
        if (stage == null || event.getButton() != MouseButton.PRIMARY || event.getClickCount() != 2) {
            return;
        }
        if (isDescendantOf(event.getTarget(), windowControlsBox)) {
            return;
        }
        if (resizeHelper != null && resizeHelper.isInResizeZone(event)) {
            return;
        }
        toggleMaximizeRestore();
    }

    @FXML
    private void onMinimizeClicked() {
        if (stage != null) {
            stage.setIconified(true);
        }
    }

    @FXML
    private void onMaximizeRestoreClicked() {
        toggleMaximizeRestore();
    }

    @FXML
    private void onCloseClicked() {
        shutdown();
        if (stage != null) {
            stage.close();
        }
        Platform.exit();
    }

    private void toggleMaximizeRestore() {
        if (stage == null) {
            return;
        }
        if (!customMaximized) {
            savedRestoreBounds = new Rectangle2D(
                    stage.getX(), stage.getY(), stage.getWidth(), stage.getHeight());
            Screen currentScreen = findContainingScreen(stage);
            Rectangle2D visualBounds = currentScreen.getVisualBounds();

            customMaximized = true;
            if (resizeHelper != null) {
                resizeHelper.setMaximized(true);
            }
            stage.setX(visualBounds.getMinX());
            stage.setY(visualBounds.getMinY());
            stage.setWidth(visualBounds.getWidth());
            stage.setHeight(visualBounds.getHeight());
        } else {
            customMaximized = false;
            if (resizeHelper != null) {
                resizeHelper.setMaximized(false);
            }
            if (savedRestoreBounds != null) {
                stage.setX(savedRestoreBounds.getMinX());
                stage.setY(savedRestoreBounds.getMinY());
                stage.setWidth(savedRestoreBounds.getWidth());
                stage.setHeight(savedRestoreBounds.getHeight());
            }
        }
        updateMaximizeVisuals();
    }

    private void updateMaximizeVisuals() {
        if (maximizeIcon != null) {
            maximizeIcon.setContent(customMaximized ? ICON_RESTORE : ICON_MAXIMIZE);
        }
        if (maximizeBtn != null) {
            Tooltip.install(maximizeBtn, new Tooltip(customMaximized ? "Restore" : "Maximize"));
        }
    }

    private static Screen findContainingScreen(Stage stage) {
        double centerX = stage.getX() + (stage.getWidth() / 2.0);
        double centerY = stage.getY() + (stage.getHeight() / 2.0);
        List<Screen> screens = Screen.getScreensForRectangle(centerX, centerY, 1.0, 1.0);
        if (!screens.isEmpty()) {
            return screens.get(0);
        }
        screens = Screen.getScreensForRectangle(
                stage.getX(),
                stage.getY(),
                Math.max(1.0, stage.getWidth()),
                Math.max(1.0, stage.getHeight()));
        if (!screens.isEmpty()) {
            return screens.get(0);
        }
        return Screen.getPrimary();
    }

    private static boolean isDescendantOf(EventTarget target, Node ancestor) {
        if (!(target instanceof Node node) || ancestor == null) {
            return false;
        }
        Node cursor = node;
        while (cursor != null) {
            if (cursor == ancestor) {
                return true;
            }
            cursor = cursor.getParent();
        }
        return false;
    }

    // =========================================================================
    // Left Control Sidebar (Tetris Presets, File Loader, Settings, Validation)
    // =========================================================================

    private void initTetrisSelector() {
        tetrisSelectorContainer.getChildren().clear();
        tetrisCounts.clear();
        tetrisRows.clear();

        for (PieceType type : PieceType.values()) {
            tetrisCounts.put(type, 0);

            StackPane previewWell = createMiniShapePreview(
                    type.getBaseShape(),
                    BoardView.getPresetPreviewColor(type),
                    36.0,
                    24.0,
                    5.5);

            Label nameLabel = new Label(type.name());
            nameLabel.getStyleClass().add("piece-name-label");

            int cells = countShapeCells(type.getBaseShape());
            Label metaLabel = new Label(cells + " cells");
            metaLabel.getStyleClass().add("piece-cells-meta");

            VBox infoBox = new VBox(1.0, nameLabel, metaLabel);
            infoBox.setAlignment(Pos.CENTER_LEFT);

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            Button minusBtn = new Button("-");
            minusBtn.getStyleClass().add("stepper-btn");
            minusBtn.setDisable(true);
            minusBtn.setOnAction(e -> adjustTetrisCount(type, -1));

            Label countLabel = new Label("0");
            countLabel.getStyleClass().add("stepper-count");

            Button plusBtn = new Button("+");
            plusBtn.getStyleClass().add("stepper-btn");
            plusBtn.setOnAction(e -> adjustTetrisCount(type, 1));

            HBox stepperBox = new HBox(4.0, minusBtn, countLabel, plusBtn);
            stepperBox.setAlignment(Pos.CENTER_RIGHT);

            HBox row = new HBox(10.0, previewWell, infoBox, spacer, stepperBox);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("piece-row");

            tetrisRows.put(type, new StepperRowRefs(minusBtn, countLabel, plusBtn));
            tetrisSelectorContainer.getChildren().add(row);
        }
    }

    private void initSolverSettings() {
        allowFlipCheckBox.setSelected(false);
        allowFlipCheckBox.selectedProperty().addListener((obs, oldVal, newVal) -> hideValidationBox());

        delaySlider.setMin(0.0);
        delaySlider.setMax(250.0);
        delaySlider.setValue(25.0);
        updateDelayReadout(25);
        delaySlider.valueProperty().addListener((obs, oldVal, newVal) ->
                updateDelayReadout((int) Math.round(newVal.doubleValue())));
    }

    private void initElapsedTimer() {
        elapsedTimer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                updateElapsedDisplay(now - searchStartNanos);
            }
        };
    }

    private void adjustTetrisCount(PieceType type, int delta) {
        if (running || customLoadedPieces != null) {
            return;
        }
        int current = tetrisCounts.getOrDefault(type, 0);
        int updated = Math.max(0, Math.min(MAX_TETRIS_PIECE_COUNT, current + delta));
        if (updated == current) {
            return;
        }
        tetrisCounts.put(type, updated);
        refreshStepperRow(type, updated);
        hideValidationBox();
        updateCellBudgetUI();
    }

    private void refreshStepperRow(PieceType type, int count) {
        StepperRowRefs refs = tetrisRows.get(type);
        if (refs == null) {
            return;
        }
        refs.countLabel().setText(Integer.toString(count));
        refs.countLabel().getStyleClass().remove("stepper-count-active");
        if (count > 0) {
            refs.countLabel().getStyleClass().add("stepper-count-active");
        }
        refs.minusBtn().setDisable(running || count <= 0);
        refs.plusBtn().setDisable(running || count >= MAX_TETRIS_PIECE_COUNT);
    }

    @FXML
    private void onClearPiecesClicked() {
        if (running) {
            return;
        }
        if (customLoadedPieces != null) {
            switchToTetrisPresetMode();
        }
        for (PieceType type : PieceType.values()) {
            tetrisCounts.put(type, 0);
            refreshStepperRow(type, 0);
        }
        hideValidationBox();
        updateCellBudgetUI();
    }

    @FXML
    private void onLoadFileClicked() {
        if (running) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Load Puzzle Input File");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Puzzle Text Files (*.txt)", "*.txt"),
                new FileChooser.ExtensionFilter("All Files (*.*)", "*.*"));
        if (lastChooserDirectory != null && lastChooserDirectory.isDirectory()) {
            chooser.setInitialDirectory(lastChooserDirectory);
        }

        File selectedFile = chooser.showOpenDialog(stage);
        if (selectedFile == null) {
            return;
        }
        if (selectedFile.getParentFile() != null) {
            lastChooserDirectory = selectedFile.getParentFile();
        }

        try {
            List<Piece> parsedPieces = puzzleInputParser.parse(selectedFile);
            customLoadedPieces = parsedPieces;
            hideValidationBox();
            showCustomFileCard(selectedFile.getName(), parsedPieces);
            updateCellBudgetUI();
        } catch (IOException | IllegalArgumentException ex) {
            String message = (ex.getMessage() != null && !ex.getMessage().isBlank())
                    ? ex.getMessage()
                    : "Unable to parse selected file: " + selectedFile.getName();
            showValidationErrors(List.of(message));
        }
    }

    @FXML
    private void onSwitchToPresetsClicked() {
        if (running) {
            return;
        }
        switchToTetrisPresetMode();
        hideValidationBox();
        updateCellBudgetUI();
    }

    private void showCustomFileCard(String fileName, List<Piece> pieces) {
        tetrisSelectorContainer.setVisible(false);
        tetrisSelectorContainer.setManaged(false);

        customFileCard.setVisible(true);
        customFileCard.setManaged(true);

        int totalCells = 0;
        for (Piece p : pieces) {
            totalCells += p.getCellCount();
        }
        loadedFileNameLabel.setText(fileName);
        loadedFileMetaLabel.setText(pieces.size() + (pieces.size() == 1 ? " piece · " : " pieces · ")
                + totalCells + " cells");

        Map<Integer, Color> previewColors = BoardView.buildPieceColorMap(pieces);
        customFilePreviewPane.getChildren().clear();
        for (Piece piece : pieces) {
            Color color = previewColors.getOrDefault(piece.getId(), Color.web("#9A9AA4"));
            StackPane shapePreview = createMiniShapePreview(piece.getBaseShapeCopy(), color, 30.0, 22.0, 4.5);
            shapePreview.getStyleClass().setAll("custom-piece-chip");
            Tooltip.install(shapePreview, new Tooltip(
                    piece.getName() + " (#" + piece.getId() + ", " + piece.getCellCount() + " cells)"));
            customFilePreviewPane.getChildren().add(shapePreview);
        }
    }

    private void switchToTetrisPresetMode() {
        customLoadedPieces = null;
        customFileCard.setVisible(false);
        customFileCard.setManaged(false);
        tetrisSelectorContainer.setVisible(true);
        tetrisSelectorContainer.setManaged(true);
    }

    private void updateCellBudgetUI() {
        int totalCells = computeCurrentCellCount();
        cellCounterLabel.setText("Cells: " + totalCells + " / " + BOARD_AREA);

        cellCounterLabel.getStyleClass().removeAll("budget-exact", "budget-over");
        budgetFill.getStyleClass().removeAll("budget-partial", "budget-exact", "budget-over");

        if (totalCells == BOARD_AREA) {
            cellCounterLabel.getStyleClass().add("budget-exact");
            budgetFill.getStyleClass().add("budget-exact");
        } else if (totalCells > BOARD_AREA) {
            cellCounterLabel.getStyleClass().add("budget-over");
            budgetFill.getStyleClass().add("budget-over");
        } else if (totalCells > 0) {
            budgetFill.getStyleClass().add("budget-partial");
        }

        double trackWidth = budgetTrack.getWidth();
        if (trackWidth <= 0) {
            trackWidth = 252.0;
        }
        double ratio = Math.min(1.0, (double) totalCells / BOARD_AREA);
        double fillWidth = Math.max(0.0, trackWidth * ratio);
        budgetFill.setPrefWidth(fillWidth);
        budgetFill.setMaxWidth(fillWidth);
    }

    private int computeCurrentCellCount() {
        if (customLoadedPieces != null) {
            int sum = 0;
            for (Piece p : customLoadedPieces) {
                sum += p.getCellCount();
            }
            return sum;
        }
        int sum = 0;
        for (Map.Entry<PieceType, Integer> entry : tetrisCounts.entrySet()) {
            int count = entry.getValue();
            if (count > 0) {
                sum += count * countShapeCells(entry.getKey().getBaseShape());
            }
        }
        return sum;
    }

    private void updateDelayReadout(int delayMs) {
        delayValueLabel.setText(delayMs + " ms");
    }

    private void showValidationErrors(List<String> errors) {
        validationMessagesBox.getChildren().clear();
        if (errors == null || errors.isEmpty()) {
            hideValidationBox();
            return;
        }
        for (String error : errors) {
            Label item = new Label("• " + error);
            item.getStyleClass().add("validation-item");
            item.setWrapText(true);
            validationMessagesBox.getChildren().add(item);
        }
        validationBox.setVisible(true);
        validationBox.setManaged(true);
        Platform.runLater(() -> sidebarScrollPane.setVvalue(1.0));
    }

    private void hideValidationBox() {
        validationBox.setVisible(false);
        validationBox.setManaged(false);
        validationMessagesBox.getChildren().clear();
    }

    private static StackPane createMiniShapePreview(
            int[][] shape,
            Color fillColor,
            double boxW,
            double boxH,
            double cellSize) {

        GridPane grid = new GridPane();
        grid.setHgap(1.5);
        grid.setVgap(1.5);
        grid.setAlignment(Pos.CENTER);

        int rows = shape.length;
        int cols = shape[0].length;
        double adjustedCell = cellSize;
        if (cols > 4 || rows > 3) {
            adjustedCell = Math.max(3.0, Math.min((boxW - 8.0) / cols, (boxH - 6.0) / rows) - 1.0);
        }
        Color border = fillColor.interpolate(Color.web("#0A0A0C"), 0.35);
        Color wellBg = Color.web("#0A0A0C");

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                Rectangle rect = new Rectangle(adjustedCell, adjustedCell);
                rect.setArcWidth(2.0);
                rect.setArcHeight(2.0);
                if (shape[r][c] == 1) {
                    rect.setFill(fillColor);
                    rect.setStroke(border);
                    rect.setStrokeWidth(0.75);
                } else {
                    rect.setFill(wellBg);
                    rect.setStroke(wellBg);
                }
                grid.add(rect, c, r);
            }
        }

        StackPane well = new StackPane(grid);
        well.getStyleClass().add("piece-preview-well");
        well.setAlignment(Pos.CENTER);
        well.setMinSize(boxW, boxH);
        well.setPrefSize(boxW, boxH);
        well.setMaxSize(boxW, boxH);
        return well;
    }

    private static int countShapeCells(int[][] shape) {
        int count = 0;
        for (int[] row : shape) {
            for (int cell : row) {
                if (cell == 1) {
                    count++;
                }
            }
        }
        return count;
    }

    // =========================================================================
    // Solver Lifecycle Controls & Tab Switching
    // =========================================================================

    private SolverConfig buildSolverConfig() {
        int delayMs = (int) Math.round(delaySlider.getValue());
        boolean allowFlip = allowFlipCheckBox.isSelected();
        if (customLoadedPieces != null) {
            return new SolverConfig(customLoadedPieces, delayMs, allowFlip);
        }
        return SolverConfig.fromTetrisCounts(tetrisCounts, delayMs, allowFlip);
    }

    @FXML
    private void onStartClicked() {
        if (running || shuttingDown.get()) {
            return;
        }
        SolverConfig config = buildSolverConfig();

        // Let SolverCoordinator perform validation and invoke onValidationFailed when invalid,
        // without clearing existing boards or starting the timer.
        if (!config.validate()) {
            coordinator.start(config);
            return;
        }

        hideValidationBox();
        long nextGen = runGeneration.incrementAndGet();

        // Replace coordinator with a generation-bound instance so late callbacks from any
        // previous run can never contaminate this run.
        SolverCoordinator previous = this.coordinator;
        if (previous != null) {
            previous.shutdown();
        }
        this.coordinator = new SolverCoordinator(createGenerationObserver(nextGen));

        this.activePieceColors = BoardView.buildPieceColorMap(config.getPieces());
        resetWorkspaceForNewRun();

        setRunningState(true);
        setSearchState("Running", "state-dot-running");
        searchStartNanos = System.nanoTime();
        lastDisplayedTenths = -1L;
        elapsedTimeLabel.setText("00:00.0");
        elapsedTimer.start();

        this.coordinator.start(config);
    }

    @FXML
    private void onStopClicked() {
        if (!running || coordinator == null) {
            return;
        }
        stopBtn.setDisable(true);
        coordinator.stop();
    }

    @FXML
    private void onShowLiveThreadsTab() {
        showTab(true);
    }

    @FXML
    private void onShowSolutionsTab() {
        showTab(false);
    }

    @FXML
    private void onCopyOutputClicked() {
        String text = solutionsTextArea.getText();
        if (text == null || text.isBlank()) {
            return;
        }
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        Clipboard.getSystemClipboard().setContent(content);

        copyStatusLabel.setText("Copied");
        if (copyFeedbackTimer != null) {
            copyFeedbackTimer.stop();
        }
        copyFeedbackTimer = new PauseTransition(Duration.seconds(1.6));
        copyFeedbackTimer.setOnFinished(e -> copyStatusLabel.setText(""));
        copyFeedbackTimer.play();
    }

    private void showTab(boolean liveThreads) {
        liveThreadsPane.setVisible(liveThreads);
        liveThreadsPane.setManaged(liveThreads);
        solutionsPane.setVisible(!liveThreads);
        solutionsPane.setManaged(!liveThreads);

        liveThreadsTabBtn.getStyleClass().setAll(liveThreads ? "tab-btn-active" : "tab-btn");
        solutionsTabBtn.getStyleClass().setAll(liveThreads ? "tab-btn" : "tab-btn-active");
    }

    private void resetWorkspaceForNewRun() {
        workerBoards.clear();
        earlyWorkerFrames.clear();
        activeWorkerIds.clear();
        discoveredSolutions.clear();
        discoveredSolutionHashes.clear();

        boardsFlowPane.getChildren().clear();
        threadsEmptyState.setVisible(true);
        threadsEmptyState.setManaged(true);

        solutionsFlowPane.getChildren().clear();
        solutionsEmptyState.setVisible(true);
        solutionsEmptyState.setManaged(true);
        solutionsEmptyTitleLabel.setText("Searching...");
        solutionsEmptySubLabel.setText("Discovered unique 4x4 solutions will appear here in real time.");
        solutionsSummaryLabel.setText("Searching for unique solutions...");
        solutionsTextArea.setText("");
        copyStatusLabel.setText("");

        activeWorkersLabel.setText("0");
        solutionsCountLabel.setText("0");
        solutionsTabBtn.setText("Solutions (0)");
    }

    private void setRunningState(boolean isRunning) {
        this.running = isRunning;
        startBtn.setDisable(isRunning);
        stopBtn.setDisable(!isRunning);
        clearPiecesBtn.setDisable(isRunning);
        loadFileBtn.setDisable(isRunning);
        usePresetsBtn.setDisable(isRunning);
        allowFlipCheckBox.setDisable(isRunning);
        delaySlider.setDisable(isRunning);

        for (PieceType type : PieceType.values()) {
            refreshStepperRow(type, tetrisCounts.getOrDefault(type, 0));
        }
    }

    private void setSearchState(String labelText, String dotStyleClass) {
        searchStateLabel.setText(labelText);
        stateIndicatorDot.getStyleClass().setAll(dotStyleClass);
    }

    private void updateElapsedDisplay(long elapsedNanos) {
        long safeNanos = Math.max(0L, elapsedNanos);
        long totalTenths = safeNanos / 100_000_000L;
        if (totalTenths == lastDisplayedTenths) {
            return;
        }
        lastDisplayedTenths = totalTenths;
        long minutes = totalTenths / 600L;
        long seconds = (totalTenths % 600L) / 10L;
        long tenths = totalTenths % 10L;
        elapsedTimeLabel.setText(String.format("%02d:%02d.%d", minutes, seconds, tenths));
    }

    // =========================================================================
    // SolverObserver Implementation (Thread-Safe & Stale-Run Protected)
    // =========================================================================

    private SolverObserver createGenerationObserver(long expectedGen) {
        return new SolverObserver() {
            @Override
            public void onWorkerStarted(int workerId, String title) {
                handleWorkerStarted(expectedGen, workerId, title);
            }

            @Override
            public void onBoardUpdated(int workerId, int[][] snapshot, WorkerStatus status) {
                handleBoardUpdated(expectedGen, workerId, snapshot, status);
            }

            @Override
            public void onSolutionFound(int workerId, Solution solution) {
                handleSolutionFound(expectedGen, workerId, solution);
            }

            @Override
            public void onWorkerFinished(int workerId, WorkerStatus status) {
                handleWorkerFinished(expectedGen, workerId, status);
            }

            @Override
            public void onAllFinished(List<Solution> solutions, boolean cancelled) {
                handleAllFinished(expectedGen, solutions, cancelled);
            }

            @Override
            public void onValidationFailed(List<String> errors) {
                handleValidationFailed(expectedGen, errors);
            }
        };
    }

    @Override
    public void onWorkerStarted(int workerId, String title) {
        handleWorkerStarted(runGeneration.get(), workerId, title);
    }

    @Override
    public void onBoardUpdated(int workerId, int[][] snapshot, WorkerStatus status) {
        handleBoardUpdated(runGeneration.get(), workerId, snapshot, status);
    }

    @Override
    public void onSolutionFound(int workerId, Solution solution) {
        handleSolutionFound(runGeneration.get(), workerId, solution);
    }

    @Override
    public void onWorkerFinished(int workerId, WorkerStatus status) {
        handleWorkerFinished(runGeneration.get(), workerId, status);
    }

    @Override
    public void onAllFinished(List<Solution> solutions, boolean cancelled) {
        handleAllFinished(runGeneration.get(), solutions, cancelled);
    }

    @Override
    public void onValidationFailed(List<String> errors) {
        handleValidationFailed(runGeneration.get(), errors);
    }

    private void handleWorkerStarted(long gen, int workerId, String title) {
        runOnFxThread(gen, () -> {
            BoardView card = new BoardView(workerId, title, activePieceColors);
            workerBoards.put(workerId, card);

            boardsFlowPane.getChildren().add(card);
            threadsEmptyState.setVisible(false);
            threadsEmptyState.setManaged(false);

            activeWorkerIds.add(workerId);
            activeWorkersLabel.setText(Integer.toString(activeWorkerIds.size()));

            AtomicReference<BoardView.PendingFrame> earlyRef = earlyWorkerFrames.remove(workerId);
            if (earlyRef != null) {
                BoardView.PendingFrame pending = earlyRef.getAndSet(null);
                if (pending != null) {
                    card.render(pending.snapshot(), pending.status());
                }
            }
        });
    }

    private void handleBoardUpdated(long gen, int workerId, int[][] snapshot, WorkerStatus status) {
        if (shuttingDown.get() || gen != runGeneration.get()) {
            return;
        }
        BoardView card = workerBoards.get(workerId);
        if (card != null) {
            // Coalesces directly inside BoardView before scheduling Platform.runLater.
            card.render(snapshot, status);
            return;
        }

        // Worker reported a board frame before onWorkerStarted's FX task created the BoardView.
        // Coalesce lock-free into earlyWorkerFrames without queuing Platform.runLater tasks.
        earlyWorkerFrames
                .computeIfAbsent(workerId, id -> new AtomicReference<>())
                .set(new BoardView.PendingFrame(snapshot, status));

        // Re-check in case onWorkerStarted finished concurrently just before our set().
        BoardView raceCard = workerBoards.get(workerId);
        if (raceCard != null) {
            AtomicReference<BoardView.PendingFrame> earlyRef = earlyWorkerFrames.remove(workerId);
            if (earlyRef != null) {
                BoardView.PendingFrame pending = earlyRef.getAndSet(null);
                if (pending != null) {
                    raceCard.render(pending.snapshot(), pending.status());
                }
            }
        }
    }

    private void handleSolutionFound(long gen, int workerId, Solution solution) {
        if (solution == null) {
            return;
        }
        runOnFxThread(gen, () -> appendSolutionOnFxThread(solution));
    }

    private void handleWorkerFinished(long gen, int workerId, WorkerStatus status) {
        runOnFxThread(gen, () -> {
            activeWorkerIds.remove(workerId);
            activeWorkersLabel.setText(Integer.toString(activeWorkerIds.size()));
            BoardView card = workerBoards.get(workerId);
            if (card != null && status != null) {
                card.updateStatus(status);
            }
        });
    }

    private void handleAllFinished(long gen, List<Solution> solutions, boolean cancelled) {
        runOnFxThread(gen, () -> {
            if (elapsedTimer != null) {
                elapsedTimer.stop();
            }
            updateElapsedDisplay(System.nanoTime() - searchStartNanos);

            if (solutions != null) {
                for (Solution solution : solutions) {
                    if (solution != null) {
                        appendSolutionOnFxThread(solution);
                    }
                }
            }

            activeWorkerIds.clear();
            activeWorkersLabel.setText("0");
            setRunningState(false);

            if (cancelled) {
                setSearchState("Cancelled", "state-dot-cancelled");
            } else {
                setSearchState("Completed", "state-dot-completed");
            }

            if (discoveredSolutions.isEmpty()) {
                String noSol = solutionFormatter.formatNoSolution();
                solutionsTextArea.setText(noSol);
                solutionsEmptyState.setVisible(true);
                solutionsEmptyState.setManaged(true);
                if (cancelled) {
                    solutionsEmptyTitleLabel.setText("Search Cancelled");
                    solutionsEmptySubLabel.setText("Search was stopped before any solution was discovered.");
                    solutionsSummaryLabel.setText("Search cancelled — 0 solutions found");
                } else {
                    solutionsEmptyTitleLabel.setText(noSol);
                    solutionsEmptySubLabel.setText("No valid arrangement of these pieces forms a 4x4 square.");
                    solutionsSummaryLabel.setText(noSol);
                }
            } else {
                solutionsTextArea.setText(solutionFormatter.formatAll(discoveredSolutions));
                int count = discoveredSolutions.size();
                solutionsSummaryLabel.setText(
                        count + (count == 1 ? " unique solution discovered" : " unique solutions discovered")
                                + (cancelled ? " (stopped early)" : ""));
            }
        });
    }

    private void handleValidationFailed(long gen, List<String> errors) {
        runOnFxThread(gen, () -> {
            if (elapsedTimer != null) {
                elapsedTimer.stop();
            }
            setRunningState(false);
            showValidationErrors(errors);
        });
    }

    private void appendSolutionOnFxThread(Solution solution) {
        if (!discoveredSolutionHashes.add(solution.getHash())) {
            return;
        }
        discoveredSolutions.add(solution);
        int count = discoveredSolutions.size();

        solutionsCountLabel.setText(Integer.toString(count));
        solutionsTabBtn.setText("Solutions (" + count + ")");
        solutionsSummaryLabel.setText(
                count + (count == 1 ? " unique solution discovered" : " unique solutions discovered"));

        solutionsEmptyState.setVisible(false);
        solutionsEmptyState.setManaged(false);

        BoardView solutionCard = BoardView.createSolutionCard(
                count,
                solution.getGridCopy(),
                activePieceColors);
        solutionsFlowPane.getChildren().add(solutionCard);
        solutionsTextArea.setText(solutionFormatter.formatAll(discoveredSolutions));
    }

    private void runOnFxThread(long expectedGen, Runnable task) {
        if (shuttingDown.get() || expectedGen != runGeneration.get()) {
            return;
        }
        Platform.runLater(() -> {
            if (shuttingDown.get() || expectedGen != runGeneration.get()) {
                return;
            }
            task.run();
        });
    }
}
