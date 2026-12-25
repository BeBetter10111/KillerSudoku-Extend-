package com.killer.sudoku.algorithm;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.killer.sudoku.model.Board;
import com.killer.sudoku.model.Cell;
import com.killer.sudoku.model.Difficulty;
import com.killer.sudoku.model.GameMode;
import com.killer.sudoku.support.TestSessions;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

/** Prints nodes and time of both solvers proving uniqueness of the same puzzles; asserts only that they agree. */
class Ac3VersusForwardCheckingTest {

    private static final int PUZZLES = 12;
    private static final int WARMUP_ROUNDS = 3;

    @Test
    void agreeOnPuzzlesOfEveryDifficulty() {
        SudokuSolver forwardChecking = new OptimizedBacktrackingSolver();
        SudokuSolver ac3 = new Ac3BacktrackingSolver();
        for (Difficulty difficulty : Difficulty.values()) {
            List<Board> boards = new ArrayList<>();
            for (int i = 0; i < PUZZLES; i++) {
                boards.add(TestSessions.factory()
                        .create("s", GameMode.CLASSIC, difficulty, "versus-" + i, null).getBoard());
            }
            for (int round = 0; round < WARMUP_ROUNDS; round++) {
                measure(forwardChecking, boards);
                measure(ac3, boards);
            }
            report(difficulty, "FC", measure(forwardChecking, boards));
            report(difficulty, "AC3", measure(ac3, boards));
        }
    }

    private record Run(List<Double> millis, List<Double> nodes) {
    }

    private static Run measure(SudokuSolver solver, List<Board> boards) {
        Run run = new Run(new ArrayList<>(), new ArrayList<>());
        for (Board board : boards) {
            int[][] givens = new int[9][9];
            int[][] solution = new int[9][9];
            for (int cell = 0; cell < 81; cell++) {
                Cell c = board.getCell(cell / 9, cell % 9);
                solution[cell / 9][cell % 9] = c.getSolutionValue();
                givens[cell / 9][cell % 9] = c.isGiven() ? c.getSolutionValue() : 0;
            }
            assertArrayEquals(solution, solver.solve(givens, board.getCages()).solution());
            SudokuSolver.CountResult count = solver.countSolutions(givens, board.getCages(), 2);
            assertTrue(count.unique());
            run.millis.add(count.metrics().executionTimeMs());
            run.nodes.add((double) count.metrics().nodesVisited());
        }
        return run;
    }

    private static void report(Difficulty difficulty, String name, Run run) {
        System.out.printf(Locale.ROOT, "[versus] %-6s %-3s nodes p50=%.0f p95=%.0f avg=%.1f | ms p50=%.3f p95=%.3f avg=%.3f%n",
                difficulty, name, percentile(run.nodes, 0.5), percentile(run.nodes, 0.95), average(run.nodes),
                percentile(run.millis, 0.5), percentile(run.millis, 0.95), average(run.millis));
    }

    private static double percentile(List<Double> values, double fraction) {
        List<Double> sorted = values.stream().sorted().toList();
        return sorted.get((int) Math.ceil(fraction * sorted.size()) - 1);
    }

    private static double average(List<Double> values) {
        return values.stream().mapToDouble(Double::doubleValue).average().orElse(0);
    }
}
