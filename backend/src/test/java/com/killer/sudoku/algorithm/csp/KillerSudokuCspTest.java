package com.killer.sudoku.algorithm.csp;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.killer.sudoku.model.Cage;
import com.killer.sudoku.model.Position;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class KillerSudokuCspTest {

    private static Cage cage(int id, int sum, Position... cells) {
        return new Cage(id, List.of(cells), sum);
    }

    @Test
    void plainSudokuCellHasTwentyPeers() {
        KillerSudokuCsp csp = KillerSudokuCsp.of(new int[9][9], List.of());
        for (int idx = 0; idx < KillerSudokuCsp.CELLS; idx++) {
            assertEquals(20, csp.neighbors(idx).length);
            assertEquals(KillerSudokuCsp.ALL_DIGITS, csp.domain(idx));
            assertNull(csp.cageOf(idx));
        }
    }

    @Test
    void cageMatesOutsideRowColumnBoxAreAddedAsPeers() {
        // (0,2) and (0,3): same row already. (1,3): not in (0,2)'s row, column or box.
        KillerSudokuCsp csp = KillerSudokuCsp.of(new int[9][9],
                List.of(cage(1, 10, new Position(0, 2), new Position(0, 3), new Position(1, 3))));
        assertEquals(21, csp.neighbors(2).length);
        assertTrue(Arrays.stream(csp.neighbors(2)).anyMatch(n -> n == 12));
        assertFalse(Arrays.stream(csp.neighbors(2)).anyMatch(n -> n == 2));
    }

    @Test
    void cageSumRestrictsDomains() {
        KillerSudokuCsp csp = KillerSudokuCsp.of(new int[9][9], List.of(
                cage(1, 3, new Position(0, 0), new Position(0, 1)),
                cage(2, 17, new Position(8, 7), new Position(8, 8)),
                cage(3, 10, new Position(4, 4), new Position(4, 5))));
        assertArrayEquals(new int[] {1, 2}, KillerSudokuCsp.digits(csp.domain(0)));
        assertArrayEquals(new int[] {8, 9}, KillerSudokuCsp.digits(csp.domain(8 * 9 + 8)));
        // 10 in two cells: 1+9, 2+8, 3+7, 4+6 (5+5 is not distinct).
        assertArrayEquals(new int[] {1, 2, 3, 4, 6, 7, 8, 9}, KillerSudokuCsp.digits(csp.domain(4 * 9 + 4)));
    }

    @Test
    void unreachableCageSumGivesEmptyDomain() {
        KillerSudokuCsp csp = KillerSudokuCsp.of(new int[9][9],
                List.of(cage(1, 2, new Position(0, 0), new Position(0, 1))));
        assertEquals(0, csp.domain(0));
        assertTrue(csp.hasEmptyDomain());
    }

    @Test
    void filledCellsAreSingletons() {
        int[][] grid = new int[9][9];
        grid[3][5] = 7;
        KillerSudokuCsp csp = KillerSudokuCsp.of(grid, List.of());
        int idx = 3 * 9 + 5;
        assertTrue(csp.isAssigned(idx));
        assertEquals(7, csp.valueOf(idx));
        assertEquals(7, csp.toGrid()[3][5]);
        assertEquals(0, csp.toGrid()[0][0]);
        assertFalse(csp.isComplete());
    }

    @Test
    void copyHasIndependentDomainsAndSharedGraph() {
        KillerSudokuCsp csp = KillerSudokuCsp.of(new int[9][9],
                List.of(cage(1, 3, new Position(0, 0), new Position(0, 1))));
        KillerSudokuCsp copy = csp.copy();
        copy.setDomain(0, KillerSudokuCsp.bit(1));
        assertEquals(KillerSudokuCsp.bit(1) | KillerSudokuCsp.bit(2), csp.domain(0));
        assertEquals(1, copy.valueOf(0));
        assertSame(csp.cages(), copy.cages());
    }

    @Test
    void rejectsOverlappingCagesAndBadValues() {
        assertThrows(IllegalArgumentException.class, () -> KillerSudokuCsp.of(new int[9][9], List.of(
                cage(1, 3, new Position(0, 0), new Position(0, 1)),
                cage(2, 5, new Position(0, 1), new Position(0, 2)))));
        int[][] bad = new int[9][9];
        bad[0][0] = 10;
        assertThrows(IllegalArgumentException.class, () -> KillerSudokuCsp.of(bad, List.of()));
        assertThrows(IllegalArgumentException.class, () -> KillerSudokuCsp.of(new int[8][9], List.of()));
    }

    @Test
    void possibleDigitsTable() {
        assertEquals(KillerSudokuCsp.bit(5), CageSumConstraint.possibleDigits(1, 5));
        assertEquals(KillerSudokuCsp.ALL_DIGITS, CageSumConstraint.possibleDigits(9, 45));
        assertEquals(0, CageSumConstraint.possibleDigits(9, 44));
        assertEquals(0, CageSumConstraint.possibleDigits(2, 18));
        assertEquals(0, CageSumConstraint.possibleDigits(3, 100));
    }
}
