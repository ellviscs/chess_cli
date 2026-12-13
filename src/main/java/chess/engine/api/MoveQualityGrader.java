package chess.engine.api;

import chess.engine.model.EvaluationScore;
import chess.engine.model.MoveGrade;

/**
 * MoveQualityGrader
 */
public interface MoveQualityGrader {
    MoveGrade classify(EvaluationScore bestScore, EvaluationScore playerScore);
    int computeCentipawnLoss(EvaluationScore bestScore, EvaluationScore playerScore);
}
