package chess.puzzle;

import chess.notation.FenCodec;

/**
 * Definisi satu level tantangan pada mode puzzle catur.
 */
public record PuzzleLevel(
        int level,
        PuzzleCategory category,
        String mission,
        int maxMoves,
        int minimaxDepth,
        int pieceCount,
        String fen,
        String description) {

    /**
     * Memuat posisi papan awal puzzle dari string FEN.
     */
    public FenCodec.FenPosition loadPosition() {
        return FenCodec.parse(fen);
    }
}
