package chess.model;

import chess.pieces.Piece;

/**
 * Snapshot of a fast in-place move execution for O(1) unmake during tree search.
 */
public record MoveUndo(
        Move move,
        Piece movedPiece,
        boolean movedPieceHadMoved,
        Piece capturedPiece,
        Position capturedSquare,
        Piece castledRook,
        boolean castledRookHadMoved,
        Position rookFrom,
        Position rookTo,
        Position previousEnPassantTarget,
        Move previousLastMove) {
}
