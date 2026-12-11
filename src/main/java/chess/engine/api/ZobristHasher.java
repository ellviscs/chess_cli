package chess.engine.api;

import chess.Board;
import chess.model.Color;

/**
 * Kontrak Tim 1 — Zobrist Hashing 64-bit deterministik untuk Transposition DAG.
 */
public interface ZobristHasher {
    long hash(Board board, Color sideToMove);
}
