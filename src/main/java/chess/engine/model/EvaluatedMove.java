package chess.engine.model;

import chess.model.Move;

import java.util.List;

/**
 * Hasil evaluasi untuk 1 kandidat langkah.
 */
public record EvaluatedMove(
        Move move,
        String san,
        EvaluationScore score,
        List<Move> principalVariation) {
}
