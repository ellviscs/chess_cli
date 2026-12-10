package chess.engine.api;

import chess.Board;
import chess.engine.model.AttackGraph;
import chess.model.Color;

/**
 * Kontrak Tim 2 — Evaluasi Statis Posisi.
 */
public interface BoardEvaluator {
    /** Mengembalikan skor dari sudut pandang perspective (positif = unggul). */
    int evaluate(Board board, Color perspective);

    /** Evaluasi cepat dengan memanfaatkan AttackGraph yang sudah dibangun. */
    int evaluate(Board board, AttackGraph graph, Color perspective);
}
