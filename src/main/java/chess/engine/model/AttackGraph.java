package chess.engine.model;

import chess.model.Position;

import java.util.Map;
import java.util.Set;

/**
 * Representasi Directed Graph serang/lindungi antar petak di papan.
 */
public record AttackGraph(
        Map<Position, Set<Position>> attacksFrom,
        Map<Position, Set<Position>> attackedBy,
        Map<Position, Set<Position>> defendedBy,
        Set<Position> pinnedPieces,
        Set<Position> hangingPieces,
        Map<Position, Set<Position>> forkTargets) {
}
