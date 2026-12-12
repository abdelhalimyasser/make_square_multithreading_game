package edu.fcai.os2.make_square_multithreading_game.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Thread-safe solution store shared across all solver workers.
 * Uses a {@link ConcurrentMap} keyed by solution hash for atomic insertion and deduplication.
 */
public class SolutionStore {
    private final ConcurrentMap<String, Solution> solutionsByHash;

    /**
     * Creates an empty thread-safe {@link SolutionStore}.
     */
    public SolutionStore() {
        this.solutionsByHash = new ConcurrentHashMap<String, Solution>();
    }

    /**
     * Atomically inserts the given solution if no solution with the same hash is already stored.
     *
     * @param solution completed solution to insert (must not be {@code null})
     * @return {@code true} if the solution was unique and added, {@code false} if a duplicate already existed
     * @throws IllegalArgumentException if {@code solution} is {@code null}
     */
    public boolean addIfUnique(Solution solution) {
        if (solution == null) {
            throw new IllegalArgumentException("Solution cannot be null.");
        }
        return this.solutionsByHash.putIfAbsent(solution.getHash(), solution) == null;
    }

    /**
     * Returns an unmodifiable snapshot list of all currently stored unique solutions.
     *
     * @return unmodifiable list of unique solutions
     */
    public List<Solution> getAllSolutions() {
        return Collections.unmodifiableList(new ArrayList<Solution>(this.solutionsByHash.values()));
    }

    /**
     * Returns the number of unique solutions currently stored.
     *
     * @return stored solution count
     */
    public int count() {
        return this.solutionsByHash.size();
    }

    /**
     * Removes all stored solutions from this store.
     */
    public void clear() {
        this.solutionsByHash.clear();
    }
}
