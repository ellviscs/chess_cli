package chess.engine.model;

/**
 * Skor evaluasi dalam satuan centipawn (100 = 1 pion; ±100_000 = skakmat).
 */
public record EvaluationScore(
        int centipawns,
        Integer mateInPlies) {

    public static final int MATE_SCORE = 100_000;

    public boolean isMate() {
        return mateInPlies != null;
    }

    public static EvaluationScore ofCentipawns(int centipawns) {
        return new EvaluationScore(centipawns, null);
    }

    public static EvaluationScore mateIn(int plies) {
        int score = plies >= 0 ? MATE_SCORE - plies : -(MATE_SCORE + plies);
        return new EvaluationScore(score, plies);
    }
}
