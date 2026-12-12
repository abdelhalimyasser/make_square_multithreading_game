```mermaid
classDiagram
    direction TB

    %% MODEL LAYER
    %% Responsible for puzzle data and board representation.
    namespace model {

        %% Seven predefined standard Tetris piece types.
        class PieceType {
            <<enumeration>>
            I
            O
            T
            L
            J
            S
            Z
            +getBaseShape() int[][]
            +getColorHex() String
        }

        %% Represents one valid orientation of a piece.
        %% A piece can have rotations and optionally flipped orientations.
        class PieceOrientation {
            -int[][] shape
            -int rotationDegrees
            -boolean flippedHorizontally
            +getShapeCopy() int[][]
            +getRotationDegrees() int
            +isFlippedHorizontally() boolean
        }

        %% Represents one physical puzzle piece.
        %% type is optional: null means the piece came from a custom input file.
        class Piece {
            -int id
            -String name
            -PieceType type
            -int[][] baseShape
            -List~PieceOrientation~ allUniqueOrientations
            +Piece(int id, PieceType type)
            +Piece(int id, String name, int[][] baseShape)
            +getId() int
            +getName() String
            +getType() PieceType
            +getCellCount() int
            +getBaseShapeCopy() int[][]
            +getOrientations(boolean allowFlip) List~PieceOrientation~
            -generateAllUniqueOrientations() List~PieceOrientation~
        }

        %% Represents the fixed 4x4 puzzle board.
        %% Zero means empty; positive values represent piece IDs.
        class Board {
            -int SIZE = 4
            -int[][] grid
            +Board()
            +canPlace(PieceOrientation orientation, int row, int col) boolean
            +place(PieceOrientation orientation, int row, int col, int pieceId) void
            +remove(PieceOrientation orientation, int row, int col) void
            +isFull() boolean
            +snapshot() int[][]
            +clear() void
        }

        %% Holds all input data required for one puzzle execution.
        class SolverConfig {
            -List~Piece~ pieces
            -int animationDelayMs
            -boolean allowFlip
            +SolverConfig(List~Piece~ pieces, int delayMs, boolean allowFlip)
            +getPieces() List~Piece~
            +getAnimationDelayMs() int
            +allowsFlip() boolean
            +getTotalCellCount() int
            +hasExactBoardArea() boolean
            +validate() boolean
            +getValidationErrors() List~String~
            +fromTetrisCounts(Map~PieceType, Integer~ counts, int delayMs, boolean allowFlip)$ SolverConfig
        }

        %% Stores an immutable snapshot of a completed solution.
        class Solution {
            -int[][] grid
            -String hash
            +Solution(int[][] grid)
            +getGridCopy() int[][]
            +getHash() String
        }

        %% A solution store shared by all workers.
        %% The map guarantees thread-safe insertion and deduplication.
        class SolutionStore {
            -ConcurrentMap~String, Solution~ solutionsByHash
            +addIfUnique(Solution solution) boolean
            +getAllSolutions() List~Solution~
            +count() int
            +clear() void
        }

        %% Represents the execution state of a worker.
        class WorkerStatus {
            <<enumeration>>
            RUNNING
            COMPLETED
            CANCELLED
            FAILED
        }

        %% Converts solutions into the exact textual output format.
        class SolutionFormatter {
            +formatAll(List~Solution~ solutions) String
            +formatNoSolution() String
        }

        %% Reads puzzle definitions from text input files.
        %% Supports the rows/columns/0-1 shape format in the assignment.
        class PuzzleInputParser {
            +parse(File file) List~Piece~
            +parse(Reader reader) List~Piece~
            +validateFormat(File file) boolean
        }
    }

    %% SOLVER LAYER
    %% Responsible for parallel execution and backtracking.
    namespace solver {

        %% Communication contract between the solver and the GUI.
        %% Callbacks can originate from background threads.
        class SolverObserver {
            <<interface>>
            +onWorkerStarted(int workerId, String title) void
            +onBoardUpdated(int workerId, int[][] snapshot, WorkerStatus status) void
            +onSolutionFound(int workerId, Solution solution) void
            +onWorkerFinished(int workerId, WorkerStatus status) void
            +onAllFinished(List~Solution~ solutions, boolean cancelled) void
            +onValidationFailed(List~String~ errors) void
        }

        %% Coordinates the entire parallel search process.
        %% A separate coordinator executor prevents blocking the JavaFX thread.
        class SolverCoordinator {
            -ExecutorService coordinatorExecutor
            -ExecutorService workerExecutor
            -List~Future~ activeWorkerTasks
            -SolutionStore solutionStore
            -SolverObserver observer
            -AtomicBoolean cancelFlag
            +SolverCoordinator(SolverObserver observer)
            +start(SolverConfig config) void
            +stop() void
            +shutdown() void
            -executeSearch(SolverConfig config) void
            -runPieceBatch(Piece anchor, List~Piece~ remaining, SolverConfig config) boolean
            -awaitBatchCompletion(List~Future~ tasks) void
        }

        %% Each worker searches using exactly one fixed orientation
        %% of the selected anchor piece.
        %% Every worker owns an independent 4x4 board.
        class SolverWorker {
            -int workerId
            -Piece anchorPiece
            -PieceOrientation fixedAnchorOrientation
            -List~Piece~ remainingPieces
            -Board localBoard
            -SolverObserver observer
            -SolutionStore solutionStore
            -AtomicBoolean cancelFlag
            -int delayMs
            -boolean allowFlip
            +SolverWorker(int workerId, Piece anchor, PieceOrientation orientation, List~Piece~ remaining)
            +run() void
            -placeAnchorAtEveryPosition() void
            -backtrack(int pieceIndex) void
            -tryPlacePieceAtEveryPosition(Piece piece, int nextIndex) void
            -notifyBoard(WorkerStatus status) void
        }
    }

    %% UI LAYER
    %% Responsible for input, visualization and interaction.
    namespace ui {

        %% Application entry point.
        class MainApp {
            +start(Stage primaryStage) void
            +main(String[] args) void
        }

        %% Implements SolverObserver to receive live solver updates.
        %% All JavaFX modifications must run on the JavaFX Application Thread.
        class MainController {
            -SolverCoordinator coordinator
            -Map~Integer, BoardView~ workerBoards
            -Map~PieceType, Spinner~ pieceCountInputs
            -GridPane boardsContainer
            -Slider speedSlider
            +onStartClicked() void
            +onStopClicked() void
            +onWorkerStarted(int workerId, String title) void
            +onBoardUpdated(int workerId, int[][] snapshot, WorkerStatus status) void
            +onSolutionFound(int workerId, Solution solution) void
            +onWorkerFinished(int workerId, WorkerStatus status) void
            +onAllFinished(List~Solution~ solutions, boolean cancelled) void
            +onValidationFailed(List~String~ errors) void
            -buildSolverConfig() SolverConfig
            -runOnFxThread(Runnable task) void
        }

        %% Displays one worker's isolated board.
        class BoardView {
            -int workerId
            -Label titleLabel
            -Label statusLabel
            -Rectangle[][] cells
            +BoardView(int workerId, String title)
            +render(int[][] snapshot, WorkerStatus status) void
        }
    }


    %% A piece can be either a predefined Tetris type or a custom shape.
    Piece --> PieceType : optional preset type

    %% Each piece stores its unique generated orientations.
    Piece *-- PieceOrientation : contains

    %% The configuration owns the pieces used in the puzzle.
    SolverConfig *-- Piece : contains

    %% The GUI's Tetris counts are converted into Piece instances.
    SolverConfig ..> PieceType : builds presets from

    %% Custom input files are converted into Piece instances.
    PuzzleInputParser ..> Piece : creates

    %% The board uses orientations to check and perform placements.
    Board ..> PieceOrientation : checks placement

    %% Solutions are stored independently of the workers' boards.
    SolutionStore o-- Solution : stores

    %% Formats the final solutions for the required output.
    SolutionFormatter ..> Solution : formats

    %% The coordinator owns the shared solution store.
    SolverCoordinator *-- SolutionStore : manages

    %% The coordinator reports execution events through the observer.
    SolverCoordinator --> SolverObserver : notifies

    %% The coordinator creates workers for different orientations.
    SolverCoordinator ..> SolverWorker : submits

    %% The coordinator reads the user's puzzle configuration.
    SolverCoordinator ..> SolverConfig : executes

    %% Every worker owns an independent board copy.
    SolverWorker *-- Board : owns isolated board

    %% Workers place the anchor and remaining pieces.
    SolverWorker --> Piece : searches

    %% Each worker is assigned one fixed anchor orientation.
    SolverWorker --> PieceOrientation : uses

    %% Workers submit solutions to the thread-safe store.
    SolverWorker --> SolutionStore : submits solutions

    %% Workers report real-time execution events.
    SolverWorker --> SolverObserver : reports updates

    %% Workers report their execution status.
    SolverWorker --> WorkerStatus : reports

    MainApp --> MainController : loads

    %% The controller implements the observer interface.
    MainController ..|> SolverObserver : implements

    %% The controller starts and stops the parallel solver.
    MainController --> SolverCoordinator : controls

    %% A separate BoardView is managed for every worker.
    MainController *-- BoardView : manages

    %% The controller builds configurations from GUI selections.
    MainController ..> SolverConfig : creates

    %% BoardView displays worker execution states.
    BoardView ..> WorkerStatus : displays

    %% The controller can optionally use the file parser.
    MainController ..> PuzzleInputParser : loads input files
```