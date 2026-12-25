package com.killer.sudoku.algorithm.csp;

import com.killer.sudoku.model.Cage;
import com.killer.sudoku.model.Position;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Killer Sudoku as a constraint satisfaction problem.
 *
 * <ul>
 *   <li><b>Variables:</b> the 81 cells, indexed {@code row * 9 + col}.</li>
 *   <li><b>Domains:</b> a 9-bit mask per cell (bit {@code d - 1} set = digit {@code d} still possible).</li>
 *   <li><b>Constraints:</b> binary {@code ≠} between every pair of peers (same row, column, box or cage), kept as a
 *       neighbour list per cell, plus one n-ary {@link CageSumConstraint} per cage.</li>
 * </ul>
 *
 * Construction applies node consistency only: filled cells get a singleton domain and cells in a cage keep just the
 * digits that appear in some valid combination for that cage's size and sum. Propagation between cells is AC-3's job.
 * The constraint graph (neighbours, cages) is shared between copies; only the domains are copied.
 */
public final class KillerSudokuCsp {

    public static final int SIZE = 9;
    public static final int BOX = 3;
    public static final int CELLS = SIZE * SIZE;
    public static final int ALL_DIGITS = (1 << SIZE) - 1;

    private final int[] domains;
    private final int[][] neighbors;
    private final List<CageSumConstraint> cages;
    private final int[] cageOf;

    private KillerSudokuCsp(int[] domains, int[][] neighbors, List<CageSumConstraint> cages, int[] cageOf) {
        this.domains = domains;
        this.neighbors = neighbors;
        this.cages = cages;
        this.cageOf = cageOf;
    }

    /**
     * Builds the CSP for a 9x9 grid ({@code 0} = empty) and its cages. Cells outside every cage are plain Sudoku cells.
     *
     * @throws IllegalArgumentException if the grid is not 9x9, holds a value outside 0-9, or two cages share a cell
     */
    public static KillerSudokuCsp of(int[][] grid, List<Cage> cages) {
        if (grid == null || grid.length != SIZE) {
            throw new IllegalArgumentException("Grid must be 9x9");
        }
        int[] cageOf = new int[CELLS];
        Arrays.fill(cageOf, -1);
        List<CageSumConstraint> constraints = new ArrayList<>();
        for (Cage cage : cages == null ? List.<Cage>of() : cages) {
            int[] cells = new int[cage.size()];
            for (int i = 0; i < cells.length; i++) {
                int idx = index(cage.cells().get(i));
                if (cageOf[idx] != -1) {
                    throw new IllegalArgumentException("Cell " + idx + " is in more than one cage");
                }
                cageOf[idx] = constraints.size();
                cells[i] = idx;
            }
            constraints.add(new CageSumConstraint(cage.id(), cells, cage.targetSum()));
        }

        int[][] neighbors = new int[CELLS][];
        for (int idx = 0; idx < CELLS; idx++) {
            Set<Integer> peers = new LinkedHashSet<>();
            int row = idx / SIZE;
            int col = idx % SIZE;
            int boxRow = row / BOX * BOX;
            int boxCol = col / BOX * BOX;
            for (int k = 0; k < SIZE; k++) {
                peers.add(row * SIZE + k);
                peers.add(k * SIZE + col);
                peers.add((boxRow + k / BOX) * SIZE + boxCol + k % BOX);
            }
            if (cageOf[idx] != -1) {
                for (int mate : constraints.get(cageOf[idx]).cells()) {
                    peers.add(mate);
                }
            }
            peers.remove(idx);
            neighbors[idx] = peers.stream().mapToInt(Integer::intValue).toArray();
        }

        int[] domains = new int[CELLS];
        for (int row = 0; row < SIZE; row++) {
            if (grid[row] == null || grid[row].length != SIZE) {
                throw new IllegalArgumentException("Grid must be 9x9");
            }
            for (int col = 0; col < SIZE; col++) {
                int value = grid[row][col];
                if (value < 0 || value > SIZE) {
                    throw new IllegalArgumentException("Cell value out of range: " + value);
                }
                int idx = row * SIZE + col;
                if (value != 0) {
                    domains[idx] = bit(value);
                } else if (cageOf[idx] != -1) {
                    domains[idx] = ALL_DIGITS & constraints.get(cageOf[idx]).possibleDigits();
                } else {
                    domains[idx] = ALL_DIGITS;
                }
            }
        }
        return new KillerSudokuCsp(domains, neighbors, Collections.unmodifiableList(constraints), cageOf);
    }

    /** A copy with its own domains; the constraint graph is shared (it never changes). */
    public KillerSudokuCsp copy() {
        return new KillerSudokuCsp(domains.clone(), neighbors, cages, cageOf);
    }

    public int domain(int cell) {
        return domains[cell];
    }

    /** Replaces a cell's domain. Callers (AC-3, search) only ever narrow it. */
    public void setDomain(int cell, int mask) {
        domains[cell] = mask & ALL_DIGITS;
    }

    public int domainSize(int cell) {
        return Integer.bitCount(domains[cell]);
    }

    public boolean isAssigned(int cell) {
        return Integer.bitCount(domains[cell]) == 1;
    }

    /** The cell's digit if its domain is a singleton, otherwise 0. */
    public int valueOf(int cell) {
        return isAssigned(cell) ? Integer.numberOfTrailingZeros(domains[cell]) + 1 : 0;
    }

    public boolean hasEmptyDomain() {
        for (int domain : domains) {
            if (domain == 0) {
                return true;
            }
        }
        return false;
    }

    /** True when every domain is a singleton (it says nothing about consistency). */
    public boolean isComplete() {
        for (int idx = 0; idx < CELLS; idx++) {
            if (!isAssigned(idx)) {
                return false;
            }
        }
        return true;
    }

    /** Peers of a cell: every other cell in its row, column, box and cage (no duplicates). */
    public int[] neighbors(int cell) {
        return neighbors[cell].clone();
    }

    public List<CageSumConstraint> cages() {
        return cages;
    }

    /** The cage constraint containing the cell, or {@code null} if it is in no cage. */
    public CageSumConstraint cageOf(int cell) {
        return cageOf[cell] == -1 ? null : cages.get(cageOf[cell]);
    }

    /** The grid of assigned digits; unassigned cells are 0. */
    public int[][] toGrid() {
        int[][] grid = new int[SIZE][SIZE];
        for (int idx = 0; idx < CELLS; idx++) {
            grid[idx / SIZE][idx % SIZE] = valueOf(idx);
        }
        return grid;
    }

    public static int index(Position position) {
        return position.row() * SIZE + position.col();
    }

    public static int bit(int digit) {
        return 1 << (digit - 1);
    }

    /** The digits in a mask, ascending. */
    public static int[] digits(int mask) {
        int[] result = new int[Integer.bitCount(mask)];
        int n = 0;
        for (int d = 1; d <= SIZE; d++) {
            if ((mask & bit(d)) != 0) {
                result[n++] = d;
            }
        }
        return result;
    }
}
