package com.killer.sudoku.algorithm.csp;

import java.util.List;

/**
 * AC-3 over a {@link KillerSudokuCsp}: re-checks the constraints around every changed cell until nothing changes.
 *
 * <ul>
 *   <li><b>{@code ≠} arcs:</b> a digit loses its support in a peer only when it is that peer's last digit, so a cell's
 *       arcs are revised together, once its domain is a singleton.</li>
 *   <li><b>Cage sums (generalised arc consistency):</b> a cell keeps a digit only if the other cells of the cage can
 *       complete it, from their current domains, with distinct digits and the exact sum.</li>
 * </ul>
 *
 * Holds reusable work buffers, so an instance serves one search on one thread. It accepts the CSP it was built from and
 * any {@link KillerSudokuCsp#copy() copy} of it.
 */
public final class Ac3Propagator {

    private static final int CELLS = KillerSudokuCsp.CELLS;

    private final int[][] neighbors = new int[CELLS][];
    private final int[] cageOf = new int[CELLS];
    private final int[][] cageCells;
    private final int[] cageTarget;

    private final IndexQueue changedCells = new IndexQueue(CELLS);
    private final IndexQueue dirtyCages;

    /** State of the cage being revised; see {@link #canComplete}. */
    private final int[] cageDomains = new int[KillerSudokuCsp.SIZE];
    private final int[] support = new int[KillerSudokuCsp.SIZE];
    private final int[] minRest = new int[KillerSudokuCsp.SIZE + 1];
    private final int[] maxRest = new int[KillerSudokuCsp.SIZE + 1];
    private final int[] memoStamp = new int[KillerSudokuCsp.ALL_DIGITS + 1];
    private final boolean[] memo = new boolean[KillerSudokuCsp.ALL_DIGITS + 1];
    private int stamp;

    private long removedValues;

    public Ac3Propagator(KillerSudokuCsp csp) {
        List<CageSumConstraint> cages = csp.cages();
        cageCells = new int[cages.size()][];
        cageTarget = new int[cages.size()];
        dirtyCages = new IndexQueue(cages.size());
        for (int cell = 0; cell < CELLS; cell++) {
            neighbors[cell] = csp.neighbors(cell);
            cageOf[cell] = -1;
        }
        for (int k = 0; k < cageCells.length; k++) {
            cageCells[k] = cages.get(k).cells();
            cageTarget[k] = cages.get(k).targetSum();
            for (int cell : cageCells[k]) {
                cageOf[cell] = k;
            }
        }
    }

    /** Propagates every constraint. Returns {@code false} if some cell has no digit left. */
    public boolean propagate(KillerSudokuCsp csp) {
        if (csp.hasEmptyDomain()) {
            return false;
        }
        for (int cell = 0; cell < CELLS; cell++) {
            changedCells.add(cell);
        }
        for (int k = 0; k < cageCells.length; k++) {
            dirtyCages.add(k);
        }
        return run(csp);
    }

    /** Propagates a change to one cell of an otherwise consistent CSP. Returns {@code false} on a contradiction. */
    public boolean propagateFrom(KillerSudokuCsp csp, int cell) {
        if (csp.domain(cell) == 0) {
            return false;
        }
        markChanged(cell);
        return run(csp);
    }

    /** Digits removed from domains by this instance so far. */
    public long removedValues() {
        return removedValues;
    }

    private boolean run(KillerSudokuCsp csp) {
        while (true) {
            boolean consistent;
            // The cheap constraints first: cage revisions then start from smaller domains.
            if (!changedCells.isEmpty()) {
                consistent = reviseNeighbors(csp, changedCells.remove());
            } else if (!dirtyCages.isEmpty()) {
                consistent = reviseCage(csp, dirtyCages.remove());
            } else {
                return true;
            }
            if (!consistent) {
                changedCells.clear();
                dirtyCages.clear();
                return false;
            }
        }
    }

    private boolean reviseNeighbors(KillerSudokuCsp csp, int cell) {
        if (!csp.isAssigned(cell)) {
            return true;
        }
        int digit = csp.domain(cell);
        for (int neighbor : neighbors[cell]) {
            if (!narrow(csp, neighbor, csp.domain(neighbor) & ~digit)) {
                return false;
            }
        }
        return true;
    }

    private boolean reviseCage(KillerSudokuCsp csp, int cage) {
        int[] cells = cageCells[cage];
        minRest[cells.length] = 0;
        maxRest[cells.length] = 0;
        for (int i = cells.length - 1; i >= 0; i--) {
            int domain = csp.domain(cells[i]);
            cageDomains[i] = domain;
            support[i] = 0;
            minRest[i] = minRest[i + 1] + Integer.numberOfTrailingZeros(domain) + 1;
            maxRest[i] = maxRest[i + 1] + Integer.SIZE - Integer.numberOfLeadingZeros(domain);
        }
        stamp++;
        if (!canComplete(0, 0, cageTarget[cage], cells.length)) {
            return false;
        }
        for (int i = 0; i < cells.length; i++) {
            if (!narrow(csp, cells[i], support[i])) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whether cells {@code i..size-1} can take distinct unused digits that sum to {@code remaining}, recording every
     * digit that takes part in a solution in {@link #support}. The used digits determine both {@code i} and
     * {@code remaining}, so each set of used digits is explored once: at most 512 states per cage.
     */
    private boolean canComplete(int i, int used, int remaining, int size) {
        if (i == size) {
            return remaining == 0;
        }
        if (remaining < minRest[i] || remaining > maxRest[i]) {
            return false;
        }
        if (memoStamp[used] == stamp) {
            return memo[used];
        }
        boolean possible = false;
        for (int m = cageDomains[i] & ~used; m != 0; m &= m - 1) {
            int bit = m & -m;
            int digit = Integer.numberOfTrailingZeros(bit) + 1;
            if (canComplete(i + 1, used | bit, remaining - digit, size)) {
                support[i] |= bit;
                possible = true;
            }
        }
        memoStamp[used] = stamp;
        memo[used] = possible;
        return possible;
    }

    private boolean narrow(KillerSudokuCsp csp, int cell, int mask) {
        int before = csp.domain(cell);
        if (mask == before) {
            return true;
        }
        removedValues += Integer.bitCount(before) - Integer.bitCount(mask);
        csp.setDomain(cell, mask);
        if (mask == 0) {
            return false;
        }
        markChanged(cell);
        return true;
    }

    private void markChanged(int cell) {
        changedCells.add(cell);
        if (cageOf[cell] != -1) {
            dirtyCages.add(cageOf[cell]);
        }
    }

    /** FIFO of distinct indexes below a fixed capacity. */
    private static final class IndexQueue {

        private final int[] items;
        private final boolean[] queued;
        private int head;
        private int size;

        IndexQueue(int capacity) {
            items = new int[capacity];
            queued = new boolean[capacity];
        }

        boolean isEmpty() {
            return size == 0;
        }

        void add(int index) {
            if (!queued[index]) {
                queued[index] = true;
                items[(head + size++) % items.length] = index;
            }
        }

        int remove() {
            int index = items[head];
            head = (head + 1) % items.length;
            size--;
            queued[index] = false;
            return index;
        }

        void clear() {
            while (size > 0) {
                remove();
            }
        }
    }
}
