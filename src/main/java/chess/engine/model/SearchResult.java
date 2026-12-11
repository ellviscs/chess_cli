package chess.engine.model;

import chess.model.Move;

import java.util.List;

/**
 * Output utama Game Tree Search.
 */
public record SearchResult(
        Move bestMove,
        String bestMoveSan,
        EvaluationScore bestScore,
        List<Move> principalVariation,
        List<EvaluatedMove> rankedMoves,
        int depthReached,
        long nodesVisited,
        long alphaBetaCutoffs,
        long transpositionHits,
        long elapsedMs) {
}
