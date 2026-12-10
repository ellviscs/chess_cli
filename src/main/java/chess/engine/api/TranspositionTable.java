package chess.engine.api;

import chess.engine.model.TranspositionEntry;

import java.util.Optional;

/**
 * Kontrak Tim 1 — Transposition Table untuk caching posisi Game DAG.
 */
public interface TranspositionTable {
    Optional<TranspositionEntry> probe(long zobristKey);

    void store(TranspositionEntry entry);

    void clear();

    int size();
}
