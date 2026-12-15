package edu.fcai.os2.make_square_multithreading_game.solver;

import edu.fcai.os2.make_square_multithreading_game.model.Board;
import edu.fcai.os2.make_square_multithreading_game.model.Piece;
import edu.fcai.os2.make_square_multithreading_game.model.PieceOrientation;
import edu.fcai.os2.make_square_multithreading_game.model.Solution;
import edu.fcai.os2.make_square_multithreading_game.model.SolutionStore;
import edu.fcai.os2.make_square_multithreading_game.model.WorkerStatus;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

public class SolverWorker implements Runnable {

    private static final long MIN_NOTIFY_INTERVAL_NS = 33_000_000L; // ~30 FPS cap when delayMs == 0

    private final int workerId;
    private final Piece anchorPiece;
    private final PieceOrientation fixedAnchorOrientation;
    private final List<Piece> remainingPieces;
    private final Board localBoard;
    private final SolverObserver observer;
    private final SolutionStore solutionStore;
    private final AtomicBoolean cancelFlag;
    private final AtomicBoolean pauseFlag;
    private final ReentrantLock pauseLock;
    private final Condition notPaused;
    private final Semaphore concurrencyPermits;
    private final CountDownLatch batchLatch;
    private final int delayMs;
    private final boolean allowFlip;
    private long lastNotifyTimeNs;

    /**
     * Creates a new worker bound to one anchor piece and one fixed orientation.
     *
     * @param workerId               unique identifier for this worker
     * @param anchorPiece            the piece fixed at the root of this worker's search tree
     * @param fixedAnchorOrientation the exact orientation assigned to this worker
     * @param remainingPieces        the other pieces to place via backtracking
     * @param observer               observer notified of live board and lifecycle events
     * @param solutionStore          shared thread-safe store for unique solutions
     * @param cancelFlag             shared cancellation flag checked during search
     * @param pauseFlag              shared atomic flag for fast-path pause checking
     * @param pauseLock              lock guarding the pause condition variable
     * @param notPaused              condition variable signaled when workers resume
     * @param concurrencyPermits     semaphore bounding the number of simultaneously active workers
     * @param batchLatch             latch decremented when this worker finishes its batch task
     * @param delayMs                delay in milliseconds between placement steps for visualization
     * @param allowFlip              whether remaining pieces may be horizontally flipped
     */
    public SolverWorker(
            int workerId,
            Piece anchorPiece,
            PieceOrientation fixedAnchorOrientation,
            List<Piece> remainingPieces,
            SolverObserver observer,
            SolutionStore solutionStore,
            AtomicBoolean cancelFlag,
            AtomicBoolean pauseFlag,
            ReentrantLock pauseLock,
            Condition notPaused,
            Semaphore concurrencyPermits,
            CountDownLatch batchLatch,
            int delayMs,
            boolean allowFlip) {

        this.workerId = workerId;
        this.anchorPiece = Objects.requireNonNull(anchorPiece, "anchorPiece must not be null");
        this.fixedAnchorOrientation = Objects.requireNonNull(
                fixedAnchorOrientation, "fixedAnchorOrientation must not be null");
        this.remainingPieces = List.copyOf(
                Objects.requireNonNull(remainingPieces, "remainingPieces must not be null"));
        this.localBoard = new Board();
        this.observer = Objects.requireNonNull(observer, "observer must not be null");
        this.solutionStore = Objects.requireNonNull(solutionStore, "solutionStore must not be null");
        this.cancelFlag = Objects.requireNonNull(cancelFlag, "cancelFlag must not be null");
        this.pauseFlag = Objects.requireNonNull(pauseFlag, "pauseFlag must not be null");
        this.pauseLock = Objects.requireNonNull(pauseLock, "pauseLock must not be null");
        this.notPaused = Objects.requireNonNull(notPaused, "notPaused must not be null");
        this.concurrencyPermits = Objects.requireNonNull(
                concurrencyPermits, "concurrencyPermits must not be null");
        this.batchLatch = Objects.requireNonNull(batchLatch, "batchLatch must not be null");
        this.delayMs = Math.max(0, delayMs);
        this.allowFlip = allowFlip;
    }

    @Override
    public void run() {
        String title = "Worker #" + workerId + " — " + anchorPiece.getName()
                + " (" + fixedAnchorOrientation + ")";
        observer.onWorkerStarted(workerId, title);

        boolean permitAcquired = false;
        try {
            concurrencyPermits.acquire();
            permitAcquired = true;

            if (isCancelled()) {
                notifyBoard(WorkerStatus.CANCELLED, true);
                observer.onWorkerFinished(workerId, WorkerStatus.CANCELLED);
                return;
            }

            notifyBoard(WorkerStatus.RUNNING, true);
            placeAnchorAtEveryPosition();

            WorkerStatus terminalStatus = isCancelled()
                    ? WorkerStatus.CANCELLED
                    : WorkerStatus.COMPLETED;

            notifyBoard(terminalStatus, true);
            observer.onWorkerFinished(workerId, terminalStatus);

        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            notifyBoard(WorkerStatus.CANCELLED, true);
            observer.onWorkerFinished(workerId, WorkerStatus.CANCELLED);
        } catch (RuntimeException ex) {
            notifyBoard(WorkerStatus.FAILED, true);
            observer.onWorkerFinished(workerId, WorkerStatus.FAILED);
            throw ex;
        } finally {
            if (permitAcquired) {
                concurrencyPermits.release();
            }
            batchLatch.countDown();
        }
    }

    // helper functions for backtracking search follow
    private void placeAnchorAtEveryPosition() {
        for (int row = 0; row < Board.SIZE; row++) {
            for (int col = 0; col < Board.SIZE; col++) {
                awaitIfPaused();
                if (isCancelled()) {
                    return;
                }

                if (localBoard.canPlace(fixedAnchorOrientation, row, col)) {
                    localBoard.place(fixedAnchorOrientation, row, col, anchorPiece.getId());
                    notifyBoard(WorkerStatus.RUNNING, false);
                    sleepIfNeeded();

                    backtrack(0);

                    localBoard.remove(fixedAnchorOrientation, row, col);
                    if (!isCancelled()) {
                        notifyBoard(WorkerStatus.RUNNING, false);
                    }
                }
            }
        }
    }

    private void backtrack(int pieceIndex) {
        awaitIfPaused();
        if (isCancelled()) {
            return;
        }

        if (pieceIndex == remainingPieces.size()) {
            if (localBoard.isFull()) {
                Solution solution = new Solution(localBoard.snapshot());
                if (solutionStore.addIfUnique(solution)) {
                    observer.onSolutionFound(workerId, solution);
                }
            }
            return;
        }

        tryPlacePieceAtEveryPosition(remainingPieces.get(pieceIndex), pieceIndex + 1);
    }

    private void tryPlacePieceAtEveryPosition(Piece piece, int nextIndex) {
        List<PieceOrientation> orientations = piece.getOrientations(allowFlip);
        for (PieceOrientation orientation : orientations) {
            for (int row = 0; row < Board.SIZE; row++) {
                for (int col = 0; col < Board.SIZE; col++) {
                    awaitIfPaused();
                    if (isCancelled()) {
                        return;
                    }

                    if (localBoard.canPlace(orientation, row, col)) {
                        localBoard.place(orientation, row, col, piece.getId());

                        notifyBoard(WorkerStatus.RUNNING, false);
                        sleepIfNeeded();
                        backtrack(nextIndex);

                        localBoard.remove(orientation, row, col);
                        if (!isCancelled()) {
                            notifyBoard(WorkerStatus.RUNNING, false);
                        }
                    }
                }
            }
        }
    }

    private void awaitIfPaused() {
        if (!pauseFlag.get()) {
            return;
        }

        pauseLock.lock();
        try {
            while (pauseFlag.get() && !isCancelled()) {
                notPaused.await();
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } finally {
            pauseLock.unlock();
        }
    }

    private void notifyBoard(WorkerStatus status, boolean force) {
        long now = System.nanoTime();
        if (!force && delayMs == 0 && (now - lastNotifyTimeNs) < MIN_NOTIFY_INTERVAL_NS) {
            return;
        }
        lastNotifyTimeNs = now;
        observer.onBoardUpdated(workerId, localBoard.snapshot(), status);
    }

    private void sleepIfNeeded() {
        if (delayMs <= 0 || isCancelled()) {
            return;
        }

        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private boolean isCancelled() {
        return cancelFlag.get() || Thread.currentThread().isInterrupted();
    }
}