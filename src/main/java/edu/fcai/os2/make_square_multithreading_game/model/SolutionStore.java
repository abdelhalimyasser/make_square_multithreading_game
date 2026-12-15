package edu.fcai.os2.make_square_multithreading_game.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;


public class SolutionStore {
    private final ConcurrentMap<String, Solution> solutionsByHash;

    
    public SolutionStore() {
        this.solutionsByHash = new ConcurrentHashMap<String, Solution>();
    }

    public boolean addIfUnique(Solution solution) {
        if (solution == null) {
            throw new IllegalArgumentException("Solution cannot be null.");
        }
        return this.solutionsByHash.putIfAbsent(solution.getHash(), solution) == null;
    }

    public List<Solution> getAllSolutions() {
        return Collections.unmodifiableList(new ArrayList<Solution>(this.solutionsByHash.values()));
    }

    public int count() {
        return this.solutionsByHash.size();
    }

    public void clear() {
        this.solutionsByHash.clear();
    }
}
