package chess.puzzle;

import java.util.List;
import java.util.Optional;

/**
 * Repositori statis berisi 10 level tantangan skakmat (Easy, Medium, Hard).
 */
public final class PuzzleRepository {

    private static final List<PuzzleLevel> LEVELS = List.of(
            new PuzzleLevel(1, PuzzleCategory.EASY, "Checkmate", 1, 2, 6,
                    "6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1",
                    "White to move - checkmate in 1 move"),
            new PuzzleLevel(2, PuzzleCategory.EASY, "Checkmate", 1, 2, 6,
                    "6rk/6pp/8/6N1/8/8/8/6K1 w - - 0 1",
                    "White to move - checkmate in 1 move"),
            new PuzzleLevel(3, PuzzleCategory.EASY, "Checkmate", 1, 2, 9,
                    "6k1/5ppp/8/8/8/8/5PPP/3Q2K1 w - - 0 1",
                    "White to move - checkmate in 1 move"),
            new PuzzleLevel(4, PuzzleCategory.EASY, "Checkmate", 2, 2, 4,
                    "6k1/8/8/8/8/8/1R6/R3K3 w - - 0 1",
                    "White to move - checkmate in 2 moves"),
            new PuzzleLevel(5, PuzzleCategory.MEDIUM, "Checkmate", 2, 3, 6,
                    "8/3p4/6Q1/8/2K3p1/8/3R4/4k3 w - - 0 1",
                    "White to move - checkmate in 2 moves"),
            new PuzzleLevel(6, PuzzleCategory.MEDIUM, "Checkmate", 2, 3, 7,
                    "8/7p/k7/2R4K/2P4p/8/2Q5/8 w - - 0 1",
                    "White to move - checkmate in 2 moves"),
            new PuzzleLevel(7, PuzzleCategory.MEDIUM, "Checkmate", 2, 3, 8,
                    "8/7p/3K4/4Bk2/P6p/8/1Q6/7R w - - 0 1",
                    "White to move - checkmate in 2 moves"),
            new PuzzleLevel(8, PuzzleCategory.HARD, "Checkmate", 3, 4, 6,
                    "K7/8/p1p4k/8/6Q1/8/8/3N4 w - - 0 1",
                    "White to move - checkmate in 3 moves"),
            new PuzzleLevel(9, PuzzleCategory.HARD, "Checkmate", 3, 4, 7,
                    "8/2p3R1/7K/Q7/5p2/8/2P5/2k5 w - - 0 1",
                    "White to move - checkmate in 3 moves"),
            new PuzzleLevel(10, PuzzleCategory.HARD, "Checkmate", 3, 4, 9,
                    "2R3N1/1p2p3/1pR5/7k/8/4K2B/8/8 w - - 0 1",
                    "White to move - checkmate in 3 moves")
    );

    private PuzzleRepository() {
    }

    public static List<PuzzleLevel> getAll() {
        return LEVELS;
    }

    public static Optional<PuzzleLevel> getByLevel(int level) {
        if (level < 1 || level > LEVELS.size()) {
            return Optional.empty();
        }
        return Optional.of(LEVELS.get(level - 1));
    }

    public static int totalLevels() {
        return LEVELS.size();
    }
}
