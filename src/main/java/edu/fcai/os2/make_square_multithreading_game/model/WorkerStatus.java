package edu.fcai.os2.make_square_multithreading_game.model;

/**
 * Represents the execution state of a solver worker.
 */
public enum WorkerStatus {
    RUNNING,
    COMPLETED,
    CANCELLED,
    FAILED
}
