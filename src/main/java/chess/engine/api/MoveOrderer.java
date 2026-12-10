package chess.engine.api;

import chess.Board;
import chess.engine.model.EvaluatedMove;
import chess.model.Color;
import chess.model.Move;

import java.util.List;

/**
 * Kontrak Tim 3 — Move Ordering & Sorting untuk Optimasi Alpha-Beta.
 */
public interface MoveOrderer {
    /** Mengurutkan langkah kandidat terbaik lebih dulu (MVV-LVA, TT move, Killer, History). */
    List<Move> orderMoves(Board board, List<Move> legalMoves, Color turn, Move ttBestMove, int ply);

    /** Mencatat Killer Move & History score ketika terjadi beta-cutoff di Tree Search. */
    void recordCutoff(Move move, int ply, int depth);

    void clearHeuristics();

    /** Mengurutkan hasil akhir evaluasi langkah dari skor tertinggi ke terendah. */
    List<EvaluatedMove> sortEvaluatedMoves(List<EvaluatedMove> moves);
}
