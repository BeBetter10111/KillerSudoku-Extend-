package com.killer.sudoku.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import static org.junit.jupiter.api.Assertions.assertTrue;
import com.killer.sudoku.model.SolverStrategyType;
import com.killer.sudoku.model.AlgorithmMetrics;
import com.killer.sudoku.algorithm.SolverFactory;
import com.killer.sudoku.algorithm.SudokuSolver;
import com.killer.sudoku.model.Board;
import com.killer.sudoku.model.Cage;
import com.killer.sudoku.model.Difficulty;
import com.killer.sudoku.model.GameMode;
import com.killer.sudoku.model.Position;
import com.killer.sudoku.support.TestSessions;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GameSessionFactoryTest {

    private final GameSessionFactory factory = TestSessions.factory();

    @Test
    void sameSeedReproducesBoardAndBotPlacement() {
        GameSession a = factory.create("a", GameMode.BOT_CHALLENGE, Difficulty.HARD, "daily-2026-11-15", "x");
        GameSession b = factory.create("b", GameMode.BOT_CHALLENGE, Difficulty.HARD, "daily-2026-11-15", "y");
        a.start();
        b.start();

        assertEquals(a.getBoard().getCages(), b.getBoard().getCages());
        assertEquals(a.getBot().orElseThrow().getPosition(), b.getBot().orElseThrow().getPosition());
        assertEquals(a.getBoard().getEmptyCells(), b.getBoard().getEmptyCells());
    }

    @Test
    void differentSeedsGiveDifferentPuzzles() {
        GameSession a = factory.create("a", GameMode.CLASSIC, Difficulty.MEDIUM, "seed-one", null);
        GameSession b = factory.create("b", GameMode.CLASSIC, Difficulty.MEDIUM, "seed-two", null);
        assertNotEquals(a.getBoard().getCages(), b.getBoard().getCages());
    }

    @Test
    void exposesCreationParameters() {
        GameSession session = factory.create("sid", GameMode.CLASSIC, Difficulty.EASY, "s", "Frog");
        assertEquals("sid", session.getSessionId());
        assertEquals(GameMode.CLASSIC, session.getGameMode());
        assertEquals(Difficulty.EASY, session.getDifficulty());
        assertEquals("s", session.getSeed());
        assertEquals("Frog", session.getPlayerName());
        assertEquals(3, session.getPlayerHealth().getMaxHp());
    }

    @Test
    void recordsSolverStrategyAndPuzzleGenerationMetrics() {
        for (SolverStrategyType strategy : SolverStrategyType.values()) {
            GameSession session =
                    factory.create("sid-" + strategy, GameMode.CLASSIC, Difficulty.MEDIUM, strategy, "metrics-seed", null);
            AlgorithmMetrics metrics = session.getLatestMetrics().orElseThrow();
            assertEquals(strategy, session.getSolverStrategy());
            assertEquals(strategy, metrics.strategyUsed());
            assertEquals(AlgorithmMetrics.PUZZLE_GEN, metrics.operationType());
            assertTrue(metrics.oracleVerified());
            assertTrue(metrics.unionFindOps() > 0);
        }
    }

    @Test
    void sameSeedAndStrategyIsDeterministicAndLegacyCreateUsesOptimized() {
        GameSession a = factory.create("a", GameMode.CLASSIC, Difficulty.HARD, SolverStrategyType.NAIVE_ORACLE, "det", null);
        GameSession b = factory.create("b", GameMode.CLASSIC, Difficulty.HARD, SolverStrategyType.NAIVE_ORACLE, "det", null);
        assertEquals(a.getBoard().getCages(), b.getBoard().getCages());
        assertEquals(a.getBoard().getEmptyCells(), b.getBoard().getEmptyCells());

        GameSession legacy = factory.create("c", GameMode.CLASSIC, Difficulty.HARD, "det", null);
        GameSession explicit =
                factory.create("d", GameMode.CLASSIC, Difficulty.HARD, SolverStrategyType.OPTIMIZED_MRV_PRUNING, "det", null);
        assertEquals(SolverStrategyType.OPTIMIZED_MRV_PRUNING, legacy.getSolverStrategy());
        assertEquals(explicit.getBoard().getCages(), legacy.getBoard().getCages());
    }

    @Test
    void hardBoardsHaveNoGivensAndExactlyOneSolution() {
        SudokuSolver solver = SolverFactory.forStrategy(SolverStrategyType.OPTIMIZED_MRV_PRUNING);
        for (int i = 0; i < 15; i++) {
            String seed = "unique-hard-" + i;
            Board board = factory.create("hard-" + i, GameMode.CLASSIC, Difficulty.HARD, seed, null).getBoard();

            assertEquals(81, board.getEmptyCellsCount());
            Set<Position> covered = new HashSet<>();
            for (Cage cage : board.getCages()) {
                int sum = 0;
                for (Position position : cage.cells()) {
                    assertTrue(covered.add(position));
                    sum += board.getCell(position).getSolutionValue();
                }
                assertEquals(sum, cage.targetSum());
            }
            assertEquals(81, covered.size());
            assertTrue(solver.hasUniqueSolution(new int[9][9], board.getCages()), seed);
        }
    }
}
