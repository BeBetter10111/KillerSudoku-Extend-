package com.killer.sudoku.algorithm.csp;

import java.util.Arrays;

/**
 * The n-ary cage constraint: the cells of one cage take pairwise distinct digits that add up to {@code targetSum}.
 * Cells are variable indexes ({@code row * 9 + col}).
 */
public record CageSumConstraint(int id, int[] cells, int targetSum) {

    /** {@code COMBO_DIGITS[size][sum]}: every digit used by some set of {@code size} distinct digits summing to {@code sum}. */
    private static final int[][] COMBO_DIGITS = new int[KillerSudokuCsp.SIZE + 1][46];

    static {
        for (int mask = 1; mask <= KillerSudokuCsp.ALL_DIGITS; mask++) {
            int size = Integer.bitCount(mask);
            int sum = 0;
            for (int d = 1; d <= KillerSudokuCsp.SIZE; d++) {
                if ((mask & KillerSudokuCsp.bit(d)) != 0) {
                    sum += d;
                }
            }
            COMBO_DIGITS[size][sum] |= mask;
        }
    }

    public CageSumConstraint {
        cells = cells.clone();
    }

    public int size() {
        return cells.length;
    }

    /** Digits that can appear in some valid combination for this cage's size and sum (unary pruning). */
    public int possibleDigits() {
        return possibleDigits(cells.length, targetSum);
    }

    /** Digits used by some set of {@code size} distinct digits 1-9 that sums to {@code sum}; 0 if there is none. */
    public static int possibleDigits(int size, int sum) {
        if (size < 1 || size > KillerSudokuCsp.SIZE || sum < 1 || sum >= COMBO_DIGITS[0].length) {
            return 0;
        }
        return COMBO_DIGITS[size][sum];
    }

    @Override
    public int[] cells() {
        return cells.clone();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof CageSumConstraint that
                && id == that.id && targetSum == that.targetSum && Arrays.equals(cells, that.cells);
    }

    @Override
    public int hashCode() {
        return 31 * (31 * id + targetSum) + Arrays.hashCode(cells);
    }

    @Override
    public String toString() {
        return "CageSumConstraint[id=" + id + ", cells=" + Arrays.toString(cells) + ", targetSum=" + targetSum + "]";
    }
}
