package chess.engine.model;

/**
 * Konfigurasi batas pencarian Tree Search.
 */
public record SearchConfig(
        int maxDepth,
        long timeLimitMs,
        boolean useQuiescence,
        boolean useTransposition) {

    public static SearchConfig defaultPuzzle() {
        return new SearchConfig(4, 2000L, true, true);
    }
}
