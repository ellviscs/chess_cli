package chess.engine.model;

import chess.model.Move;

/**
 * Entri cache untuk Game DAG (Transposition Table).
 */
public record TranspositionEntry(
        long zobristKey,
        int depth,
        int score,
        BoundType boundType,
        Move bestMove) {
}
