package com.killer.sudoku.model;

public enum SolverStrategyType {
    NAIVE_ORACLE,
    OPTIMIZED_MRV_PRUNING,
    /** For solver comparisons only; games never run on it (see SingleGameController.resolveStrategy). */
    AC3_MAC
}
