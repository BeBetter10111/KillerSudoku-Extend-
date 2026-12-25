package com.killer.sudoku.algorithm;

import com.killer.sudoku.algorithm.csp.Ac3Propagator;
import com.killer.sudoku.algorithm.csp.KillerSudokuCsp;
import com.killer.sudoku.model.AlgorithmMetrics;
import com.killer.sudoku.model.Cage;
import com.killer.sudoku.model.SolverStrategyType;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Backtracking with MRV that maintains arc consistency (AC-3 plus cage sums) after every assignment. */
public final class Ac3BacktrackingSolver implements SudokuSolver {

    private final long maxNodes;

    public Ac3BacktrackingSolver() {
        this(Long.MAX_VALUE);
    }

    public Ac3BacktrackingSolver(long maxNodes) {
        if (maxNodes < 1) {
            throw new IllegalArgumentException("maxNodes must be at least 1: " + maxNodes);
        }
        this.maxNodes = maxNodes;
    }

    @Override
    public SolverStrategyType strategy() {
        return SolverStrategyType.AC3_MAC;
    }

    @Override
    public SolveResult solve(int[][] grid, List<Cage> cages) {
        return solve(grid, cages, null);
    }

    @Override
    public SolveResult solve(int[][] grid, List<Cage> cages, Random rng) {
        return toSolveResult(execute(grid, cages, 1, null, rng));
    }

    @Override
    public CountResult countSolutions(int[][] grid, List<Cage> cages, int limit) {
        if (limit < 1) {
            throw new IllegalArgumentException("limit must be at least 1: " + limit);
        }
        Outcome outcome = execute(grid, cages, limit, null, null);
        return new CountResult(outcome.found, outcome.completed, outcome.metrics);
    }

    @Override
    public SolveResult findAlternativeSolution(int[][] grid, List<Cage> cages, int[][] knownSolution) {
        return toSolveResult(execute(grid, cages, 1, knownSolution, null));
    }

    private Outcome execute(int[][] grid, List<Cage> cages, int limit, int[][] excluded, Random rng) {
        ResourceMeter.Reading reading = ResourceMeter.start();
        KillerSudokuCsp root = KillerSudokuCsp.of(grid, cages);
        Search search = new Search(new Ac3Propagator(root), limit, excluded, rng, maxNodes);
        search.run(root);
        ResourceMeter.Measurement measurement = ResourceMeter.stop(reading);
        AlgorithmMetrics metrics = new AlgorithmMetrics(SolverStrategyType.AC3_MAC, AlgorithmMetrics.SOLVE,
                measurement.millis(), search.nodes, search.propagator.removedValues(), 0, measurement.bytes(), false);
        return new Outcome(search.found, !search.aborted, search.firstSolution, metrics);
    }

    private static SolveResult toSolveResult(Outcome outcome) {
        return new SolveResult(outcome.found > 0, outcome.solution, outcome.metrics);
    }

    private record Outcome(int found, boolean completed, int[][] solution, AlgorithmMetrics metrics) {
    }

    private static final class Search {

        private final Ac3Propagator propagator;
        private final int limit;
        private final int[][] excluded;
        private final Random rng;
        private final long maxNodes;
        private long nodes;
        private int found;
        private boolean aborted;
        private int[][] firstSolution;

        Search(Ac3Propagator propagator, int limit, int[][] excluded, Random rng, long maxNodes) {
            this.propagator = propagator;
            this.limit = limit;
            this.excluded = excluded;
            this.rng = rng;
            this.maxNodes = maxNodes;
        }

        void run(KillerSudokuCsp root) {
            if (propagator.propagate(root)) {
                dfs(root);
            }
        }

        /** Searches below an arc-consistent state. Returns {@code true} when the whole search should stop. */
        private boolean dfs(KillerSudokuCsp csp) {
            int cell = smallestOpenDomain(csp);
            if (cell < 0) {
                return onSolution(csp);
            }
            int[] values = KillerSudokuCsp.digits(csp.domain(cell));
            if (rng != null) {
                Randoms.shuffle(values, values.length, rng);
            }
            for (int value : values) {
                nodes++;
                if (nodes > maxNodes) {
                    aborted = true;
                    return true;
                }
                KillerSudokuCsp next = csp.copy();
                next.setDomain(cell, KillerSudokuCsp.bit(value));
                if (propagator.propagateFrom(next, cell) && dfs(next)) {
                    return true;
                }
            }
            return false;
        }

        /** The unassigned cell with the fewest digits left, or -1 when every cell is assigned. */
        private static int smallestOpenDomain(KillerSudokuCsp csp) {
            int best = -1;
            int bestSize = KillerSudokuCsp.SIZE + 1;
            for (int cell = 0; cell < KillerSudokuCsp.CELLS; cell++) {
                int size = csp.domainSize(cell);
                if (size > 1 && size < bestSize) {
                    best = cell;
                    bestSize = size;
                    if (size == 2) {
                        break;
                    }
                }
            }
            return best;
        }

        /** Every domain is a singleton and arc-consistent, so all {@code ≠} and cage constraints hold. */
        private boolean onSolution(KillerSudokuCsp csp) {
            int[][] solution = csp.toGrid();
            if (excluded != null && Arrays.deepEquals(solution, excluded)) {
                return false;
            }
            found++;
            if (firstSolution == null) {
                firstSolution = solution;
            }
            return found >= limit;
        }
    }
}
