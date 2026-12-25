package com.killer.sudoku.algorithm.csp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.killer.sudoku.algorithm.BacktrackingCageGenerator;
import com.killer.sudoku.algorithm.PuzzleGenerator;
import com.killer.sudoku.model.Board;
import com.killer.sudoku.model.Cage;
import com.killer.sudoku.model.Difficulty;
import com.killer.sudoku.model.Position;
import java.util.List;
import org.junit.jupiter.api.Test;

class Ac3PropagatorTest {

    @Test
    void assignedDigitLeavesEveryPeer() {
        int[][] grid = new int[9][9];
        grid[4][4] = 5;
        KillerSudokuCsp csp = KillerSudokuCsp.of(grid, List.of());
        Ac3Propagator propagator = new Ac3Propagator(csp);
        assertTrue(propagator.propagate(csp));
        for (int peer : csp.neighbors(40)) {
            assertEquals(mask(1, 2, 3, 4, 6, 7, 8, 9), csp.domain(peer));
        }
        assertEquals(KillerSudokuCsp.ALL_DIGITS, csp.domain(0));
        assertEquals(20, propagator.removedValues());
    }

    @Test
    void cageKeepsOnlyDigitsThatCompleteTheSum() {
        KillerSudokuCsp csp = KillerSudokuCsp.of(new int[9][9], List.of(cage(10, 0, 1)));
        csp.setDomain(0, mask(1, 2, 9));
        // 5 lies between the smallest and largest digit the sum allows, but its partner 5 is not available.
        csp.setDomain(1, mask(1, 5, 8));
        assertTrue(new Ac3Propagator(csp).propagate(csp));
        assertEquals(mask(2, 9), csp.domain(0));
        assertEquals(mask(1, 8), csp.domain(1));
    }

    @Test
    void changesChainThroughCagesAndPeers() {
        // Cell 0 = 1 forces cell 1 = 2 (sum 3); that takes 2 from cell 28 below it, leaving 4 + 5 for the second cage.
        KillerSudokuCsp csp = KillerSudokuCsp.of(new int[9][9], List.of(cage(3, 0, 1), cage(9, 28, 29)));
        csp.setDomain(28, mask(2, 4));
        csp.setDomain(29, mask(5, 7));
        Ac3Propagator propagator = new Ac3Propagator(csp);
        assertTrue(propagator.propagate(csp));
        assertEquals(mask(2, 4), csp.domain(28));

        KillerSudokuCsp next = csp.copy();
        next.setDomain(0, mask(1));
        assertTrue(propagator.propagateFrom(next, 0));
        assertEquals(2, next.valueOf(1));
        assertEquals(4, next.valueOf(28));
        assertEquals(5, next.valueOf(29));
        assertEquals(mask(1, 2), csp.domain(0));
    }

    @Test
    void reportsContradictionsAndStaysUsable() {
        KillerSudokuCsp csp = KillerSudokuCsp.of(new int[9][9], List.of(cage(3, 0, 1)));
        Ac3Propagator propagator = new Ac3Propagator(csp);
        KillerSudokuCsp broken = csp.copy();
        broken.setDomain(0, mask(9));
        assertFalse(propagator.propagate(broken));
        assertTrue(propagator.propagate(csp));

        int[][] duplicate = new int[9][9];
        duplicate[0][0] = 5;
        duplicate[0][8] = 5;
        KillerSudokuCsp clash = KillerSudokuCsp.of(duplicate, List.of());
        assertFalse(new Ac3Propagator(clash).propagate(clash));

        KillerSudokuCsp unreachable = KillerSudokuCsp.of(new int[9][9], List.of(cage(5, 0, 1, 2)));
        assertFalse(new Ac3Propagator(unreachable).propagate(unreachable));
    }

    @Test
    void neverRemovesADigitOfTheSolution() {
        PuzzleGenerator generator = new PuzzleGenerator(new BacktrackingCageGenerator());
        for (int i = 0; i < 10; i++) {
            Board board = generator.generate(Difficulty.HARD, "ac3-" + i);
            KillerSudokuCsp csp = KillerSudokuCsp.of(new int[9][9], board.getCages());
            assertTrue(new Ac3Propagator(csp).propagate(csp));
            for (int cell = 0; cell < KillerSudokuCsp.CELLS; cell++) {
                int digit = board.getCell(cell / 9, cell % 9).getSolutionValue();
                assertTrue((csp.domain(cell) & mask(digit)) != 0, "cell " + cell + " lost " + digit);
            }
        }
    }

    private static Cage cage(int sum, int... cells) {
        return new Cage(cells[0], java.util.Arrays.stream(cells).mapToObj(c -> new Position(c / 9, c % 9)).toList(), sum);
    }

    private static int mask(int... digits) {
        int mask = 0;
        for (int digit : digits) {
            mask |= KillerSudokuCsp.bit(digit);
        }
        return mask;
    }
}
