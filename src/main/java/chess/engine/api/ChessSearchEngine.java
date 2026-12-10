package chess.engine.api;

import chess.Board;
import chess.engine.model.PuzzleMoveEvaluation;
import chess.engine.model.SearchConfig;
import chess.engine.model.SearchResult;
import chess.model.Color;
import chess.model.Move;

import java.util.List;
import java.util.Optional;

/**
 * Kontrak Tim 4 — Core Game Tree Search & Puzzle Solver (Facade Utama).
 */
public interface ChessSearchEngine {
    /** Cari langkah terbaik & garis PV dari posisi board saat ini. */
    SearchResult searchBestMove(Board board, Color sideToMove, SearchConfig config);

    /** Evaluasi langkah pemain di puzzle: beri grade, CPL, & balasan/refutation terbaik lawan. */
    PuzzleMoveEvaluation evaluatePlayerMove(Board board, Color playerColor, Move playerMove, SearchConfig config);

    /** Cari paksaan skakmat dalam maksimal maxMoves langkah (mis. Mate in 2 -> maxPlies = 3). */
    Optional<List<Move>> findForcedMate(Board board, Color attacker, int maxMoves);
}
