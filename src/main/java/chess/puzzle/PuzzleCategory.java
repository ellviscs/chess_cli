package chess.puzzle;

/**
 * Kategori tingkat kesulitan untuk mode puzzle.
 */
public enum PuzzleCategory {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard");

    private final String displayName;

    PuzzleCategory(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
