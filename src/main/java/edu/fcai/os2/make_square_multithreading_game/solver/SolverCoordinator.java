package edu.fcai.os2.make_square_multithreading_game.solver;

import edu.fcai.os2.make_square_multithreading_game.model.Piece;
import edu.fcai.os2.make_square_multithreading_game.model.PieceOrientation;
import edu.fcai.os2.make_square_multithreading_game.model.SolutionStore;
import edu.fcai.os2.make_square_multithreading_game.model.SolverConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

public class SolverCoordinator {

    private final ExecutorService coordinatorExecutor;
    private final ExecutorService workerExecutor;
    private final Semaphore concurrencyPermits;
    private final List<Future<?>> activeWorkerTasks;
    private final SolutionStore solutionStore;
    private final SolverObserver observer;
    private final AtomicInteger workerIdSequence;
    private final AtomicBoolean shutdownFlag;

    private final ReentrantLock pauseLock = new ReentrantLock();
    private final Condition notPaused = pauseLock.newCondition();
    private final AtomicBoolean pauseFlag = new AtomicBoolean(false);

    private volatile AtomicBoolean cancelFlag;
    private Future<?> activeSearchTask;

    public SolverCoordinator(SolverObserver observer) {
        this.observer = Objects.requireNonNull(
                observer, "observer must not be null");

        int maxConcurrentWorkers = Math.max(2, Runtime.getRuntime().availableProcessors() - 1);
        this.concurrencyPermits = new Semaphore(maxConcurrentWorkers, true);

        this.coordinatorExecutor = Executors.newSingleThreadExecutor(
                daemonThreadFactory("solver-coordinator", Thread.NORM_PRIORITY));

        this.workerExecutor = Executors.newFixedThreadPool(
                maxConcurrentWorkers,
                daemonThreadFactory("solver-worker", Thread.MIN_PRIORITY));

        this.activeWorkerTasks = new CopyOnWriteArrayList<>();
        this.solutionStore = new SolutionStore();
        this.cancelFlag = new AtomicBoolean(false);
        this.workerIdSequence = new AtomicInteger(0);
        this.shutdownFlag = new AtomicBoolean(false);
    }

    /**
     * Validates the provided configuration and starts a new parallel search asynchronously.
     * If a previous search is still active, it is cancelled before the new run begins.
     *
     * @param config puzzle pieces, animation delay, and flipping rules
     * @throws IllegalStateException if {@link #shutdown()} has already been called
     */
    public synchronized void start(SolverConfig config) {
        if (shutdownFlag.get()) {
            throw new IllegalStateException("SolverCoordinator has already been shut down.");
        }

        if (config == null) {
            observer.onValidationFailed(List.of("Solver configuration must not be null."));
            return;
        }

        List<String> errors = config.getValidationErrors();
        if (!errors.isEmpty()) {
            observer.onValidationFailed(errors);
            return;
        }

        stop();

        // Allocate an isolated cancel token for this run so an old cancelling run
        // cannot interfere with the newly submitted search.
        AtomicBoolean runCancelFlag = new AtomicBoolean(false);
        this.cancelFlag = runCancelFlag;
        this.activeSearchTask = coordinatorExecutor.submit(() -> executeSearch(config, runCancelFlag));
    }

    /**
     * Pauses all running solver workers using the shared condition variable.
     */
    public void pause() {
        pauseLock.lock();
        try {
            pauseFlag.set(true);
        } finally {
            pauseLock.unlock();
        }
    }

    /**
     * Resumes all paused solver workers by signaling the condition variable.
     */
    public void resume() {
        pauseLock.lock();
        try {
            pauseFlag.set(false);
            notPaused.signalAll();
        } finally {
            pauseLock.unlock();
        }
    }

    /**
     * Toggles between paused and running states.
     *
     * @return {@code true} if the solver is now paused; {@code false} if resumed
     */
    public boolean togglePause() {
        pauseLock.lock();
        try {
            boolean nowPaused = !pauseFlag.get();
            pauseFlag.set(nowPaused);
            if (!nowPaused) {
                notPaused.signalAll();
            }
            return nowPaused;
        } finally {
            pauseLock.unlock();
        }
    }

    public boolean isPaused() {
        return pauseFlag.get();
    }

    /**
     * Requests immediate cancellation of any currently running search and its worker tasks.
     */
    public synchronized void stop() {
        cancelFlag.set(true);
        // Unblock any paused workers so they observe cancellation immediately without deadlock.
        resume();

        for (Future<?> task : activeWorkerTasks) {
            task.cancel(true);
        }

        activeWorkerTasks.clear();

        if (activeSearchTask != null) {
            activeSearchTask.cancel(true);
        }
    }

    /**
     * Stops any active search and permanently shuts down all internal executor pools.
     * Should be invoked when the application exits.
     */
    public synchronized void shutdown() {
        if (shutdownFlag.compareAndSet(false, true)) {
            stop();
            workerExecutor.shutdownNow();
            coordinatorExecutor.shutdownNow();
        }
    }

    // private helper methods for search execution follow
    private void executeSearch(SolverConfig config) {
        executeSearch(config, this.cancelFlag);
    }

    private void executeSearch(SolverConfig config, AtomicBoolean runCancelFlag) {
        solutionStore.clear();
        workerIdSequence.set(0);

        List<Piece> pieces = config.getPieces();
        try {
            for (int i = 0; i < pieces.size(); i++) {
                if (runCancelFlag.get() || Thread.currentThread().isInterrupted()) {
                    break;
                }

                Piece anchor = pieces.get(i);
                List<Piece> remaining = buildRemainingPieces(pieces, i);

                boolean foundSolution = runPieceBatch(anchor, remaining, config, runCancelFlag);
                if (foundSolution) {
                    break;
                }
            }
        } finally {
            boolean cancelled = runCancelFlag.get() || Thread.currentThread().isInterrupted();
            observer.onAllFinished(solutionStore.getAllSolutions(), cancelled);
        }
    }

    /**
     * Spawns one worker per unique orientation of {@code anchor} and waits until all finish.
     *
     * @param anchor    selected anchor piece
     * @param remaining all pieces except {@code anchor}
     * @param config    solver execution settings
     * @return {@code true} if this batch discovered at least one new solution
     */
    private boolean runPieceBatch(Piece anchor, List<Piece> remaining, SolverConfig config) {
        return runPieceBatch(anchor, remaining, config, this.cancelFlag);
    }

    private boolean runPieceBatch(
            Piece anchor,
            List<Piece> remaining,
            SolverConfig config,
            AtomicBoolean runCancelFlag) {

        List<PieceOrientation> orientations = anchor.getOrientations(config.allowsFlip());
        int solutionsBefore = solutionStore.count();
        CountDownLatch batchLatch = new CountDownLatch(orientations.size());
        List<Future<?>> batchTasks = new ArrayList<>(orientations.size());

        for (PieceOrientation orientation : orientations) {
            if (runCancelFlag.get() || Thread.currentThread().isInterrupted()) {
                batchLatch.countDown();
                continue;
            }

            int workerId = workerIdSequence.incrementAndGet();
            SolverWorker worker = new SolverWorker(
                    workerId,
                    anchor,
                    orientation,
                    remaining,
                    observer,
                    solutionStore,
                    runCancelFlag,
                    pauseFlag,
                    pauseLock,
                    notPaused,
                    concurrencyPermits,
                    batchLatch,
                    config.getAnimationDelayMs(),
                    config.allowsFlip());

            try {
                Future<?> future = workerExecutor.submit(worker);
                batchTasks.add(future);
                activeWorkerTasks.add(future);
            } catch (RejectedExecutionException ex) {
                batchLatch.countDown();
            }
        }

        try {
            awaitBatchCompletion(batchLatch, batchTasks, runCancelFlag);
        } finally {
            activeWorkerTasks.removeAll(batchTasks);
        }

        return solutionStore.count() > solutionsBefore;
    }

    /**
     * Blocks the coordinator thread until all submitted worker tasks in the current batch complete.
     *
     * @param batchLatch latch tracking remaining workers in the current batch
     * @param tasks      futures representing the active worker batch
     * @param runCancelFlag cancellation token for the current search run
     */
    private void awaitBatchCompletion(
            CountDownLatch batchLatch,
            List<Future<?>> tasks,
            AtomicBoolean runCancelFlag) {

        if (runCancelFlag.get()) {
            cancelBatch(tasks);
            return;
        }

        try {
            batchLatch.await();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            cancelBatch(tasks);
        }
    }

    private static void cancelBatch(List<Future<?>> tasks) {
        for (Future<?> task : tasks) {
            task.cancel(true);
        }
    }

    private static List<Piece> buildRemainingPieces(List<Piece> allPieces, int anchorIndex) {
        List<Piece> remaining = new ArrayList<>(allPieces.size() - 1);
        for (int i = 0; i < allPieces.size(); i++) {
            if (i != anchorIndex) {
                remaining.add(allPieces.get(i));
            }
        }

        return remaining;
    }

    private static ThreadFactory daemonThreadFactory(String prefix, int priority) {
        AtomicInteger counter = new AtomicInteger(1);
        return runnable -> {
            Thread thread = new Thread(runnable, prefix + "-" + counter.getAndIncrement());
            thread.setDaemon(true);
            thread.setPriority(priority);
            return thread;
        };
    }
}