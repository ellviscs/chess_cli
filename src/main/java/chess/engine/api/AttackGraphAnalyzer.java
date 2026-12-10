package chess.engine.api;

import chess.Board;
import chess.engine.model.AttackGraph;
import chess.model.Color;
import chess.model.Position;

/**
 * Kontrak Tim 1 — Graph Taktik, BFS Jarak & Transposition DAG.
 */
public interface AttackGraphAnalyzer {
    AttackGraph build(Board board);

    int knightShortestPath(Position from, Position to);

    int kingZoneAttackWeight(AttackGraph graph, Board board, Color defender);

    int staticExchangeEval(AttackGraph graph, Board board, Position targetSquare, Color attacker);
}
