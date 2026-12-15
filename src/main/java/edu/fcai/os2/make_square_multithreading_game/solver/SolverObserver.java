package edu.fcai.os2.make_square_multithreading_game.solver;

import edu.fcai.os2.make_square_multithreading_game.model.Solution;
import edu.fcai.os2.make_square_multithreading_game.model.WorkerStatus;
import java.util.List;

/**
 * Callback interface for observing real-time progress and lifecycle events
 * emitted by the parallel puzzle solver.
 *
 * <p><strong>Threading contract:</strong> Methods on this interface may be invoked
 * concurrently from background worker threads and the coordinator thread.
 * Implementations—especially GUI controllers—must be thread-safe and marshal
 * any UI updates onto the UI thread (e.g., via {@code Platform.runLater}).
 */
public interface SolverObserver {

    /**
     * Called when a solver worker starts searching a specific anchor orientation.
     *
     * @param workerId unique identifier of the worker thread/task
     * @param title    human-readable label describing the worker's assigned piece and orientation
     */
    void onWorkerStarted(int workerId, String title);

    /**
     * Called when a worker updates its isolated board state during backtracking.
     *
     * @param workerId unique identifier of the reporting worker
     * @param snapshot defensive 4x4 grid copy representing the worker's current board state
     *                 ({@code 0} for empty cells, positive piece IDs for occupied cells)
     * @param status   current execution status of the worker
     */
    void onBoardUpdated(int workerId, int[][] snapshot, WorkerStatus status);

    /**
     * Called immediately when a worker discovers a valid, unique solution.
     *
     * @param workerId unique identifier of the worker that found the solution
     * @param solution immutable snapshot of the completed 4x4 solution
     */
    void onSolutionFound(int workerId, Solution solution);

    /**
     * Called once a worker finishes its assigned search space, is cancelled, or fails.
     *
     * @param workerId unique identifier of the finished worker
     * @param status   terminal execution status of the worker
     */
    void onWorkerFinished(int workerId, WorkerStatus status);

    /**
     * Called once the entire search across all batches and workers has terminated.
     *
     * @param solutions unmodifiable list of all unique solutions discovered (empty if none found)
     * @param cancelled {@code true} if the search was stopped early by user cancellation;
     *                  {@code false} if it ran to completion
     */
    void onAllFinished(List<Solution> solutions, boolean cancelled);

    /**
     * Called before launching any workers if the provided solver configuration fails validation.
     *
     * @param errors non-empty list of human-readable validation error messages
     */
    void onValidationFailed(List<String> errors);
}