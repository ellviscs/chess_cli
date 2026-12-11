package chess.engine.api;

import chess.engine.model.EvaluationScore;
import chess.engine.model.MoveGrade;

/**
 * Kontrak Tim 2 — Penilaian Kualitas Langkah Puzzle.
 */
public interface MoveQualityGrader {
    MoveGrade classify(EvaluationScore bestScore, EvaluationScore playerScore);

    int computeCentipawnLoss(EvaluationScore bestScore, EvaluationScore playerScore);
}
