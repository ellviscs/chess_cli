package chess.engine.model;

import chess.model.Move;

import java.util.List;

/**
 * Hasil evaluasi engine atas langkah yang dicoba pemain di puzzle.
 */
public record PuzzleMoveEvaluation(
        Move playerMove,
        String playerMoveSan,
        MoveGrade grade,
        boolean solvesStep,
        int centipawnLoss,
        EvaluationScore beforeScore,
        EvaluationScore afterScore,
        Move bestMove,
        String bestMoveSan,
        Move bestOpponentReply,
        String bestOpponentReplySan,
        List<Move> refutationLine) {
}
