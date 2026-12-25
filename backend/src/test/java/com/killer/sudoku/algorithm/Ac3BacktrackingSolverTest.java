package com.killer.sudoku.algorithm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.killer.sudoku.model.SolverStrategyType;
import java.util.List;
import org.junit.jupiter.api.Test;

class Ac3BacktrackingSolverTest extends SudokuSolverTest {

    @Override
    SudokuSolver createSolver() {
        return new Ac3BacktrackingSolver();
    }

    @Override
    SolverStrategyType expectedStrategy() {
        return SolverStrategyType.AC3_MAC;
    }

    /** Propagation alone may solve it without a single guess. */
    @Override
    int minimumNodesForClassicPuzzle() {
        return 0;
    }

    @Test
    void stopsWhenTheNodeBudgetRunsOut() {
        SudokuSolver.CountResult result = new Ac3BacktrackingSolver(3).countSolutions(new int[9][9], List.of(), 2);
        assertFalse(result.completed());
        assertFalse(result.unique());
        assertEquals(4, result.metrics().nodesVisited());
    }

    @Test
    void rejectsNonPositiveBudget() {
        assertThrows(IllegalArgumentException.class, () -> new Ac3BacktrackingSolver(0));
    }
}
