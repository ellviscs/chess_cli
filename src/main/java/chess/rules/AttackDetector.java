package chess.rules;

import chess.Board;
import chess.model.Color;
import chess.model.PieceType;
import chess.model.Position;
import chess.pieces.Piece;

/**
 * Zero-allocation attack and ray-clearance detection for chess rules and engine evaluation.
 */
public final class AttackDetector {

    private static final int[][] KNIGHT_DELTAS = {
            {-2, -1}, {-2, 1}, {-1, -2}, {-1, 2},
            {1, -2}, {1, 2}, {2, -1}, {2, 1}
    };

    private static final int[][] ORTHOGONAL_DIRS = {
            {-1, 0}, {1, 0}, {0, -1}, {0, 1}
    };

    private static final int[][] DIAGONAL_DIRS = {
            {-1, -1}, {-1, 1}, {1, -1}, {1, 1}
    };

    private static final int[][] ALL_DIRS = {
            {-1, 0}, {1, 0}, {0, -1}, {0, 1},
            {-1, -1}, {-1, 1}, {1, -1}, {1, 1}
    };

    private AttackDetector() {
    }

    public static boolean isPathClear(Board board, Position from, Position to) {
        int stepRow = Integer.signum(to.row() - from.row());
        int stepCol = Integer.signum(to.col() - from.col());

        int currentRow = from.row() + stepRow;
        int currentCol = from.col() + stepCol;

        while (currentRow != to.row() || currentCol != to.col()) {
            if (board.getPiece(currentRow, currentCol) != null) {
                return false;
            }
            currentRow += stepRow;
            currentCol += stepCol;
        }
        return true;
    }

    public static boolean isSquareAttacked(Board board, Position target, Color byColor) {
        if (target == null || !target.isValid() || byColor == null) {
            return false;
        }

        int targetRow = target.row();
        int targetCol = target.col();

        // Pawn attacks: a White pawn attacking target stands one row below (row + 1);
        // a Black pawn stands one row above (row - 1).
        int pawnRow = targetRow + (byColor == Color.WHITE ? 1 : -1);
        if (pawnRow >= 0 && pawnRow < 8) {
            if (isEnemyPiece(board, pawnRow, targetCol - 1, byColor, PieceType.PAWN)
                    || isEnemyPiece(board, pawnRow, targetCol + 1, byColor, PieceType.PAWN)) {
                return true;
            }
        }

        // Knight attacks
        for (int[] d : KNIGHT_DELTAS) {
            int r = targetRow + d[0];
            int c = targetCol + d[1];
            if (r >= 0 && r < 8 && c >= 0 && c < 8
                    && isEnemyPiece(board, r, c, byColor, PieceType.KNIGHT)) {
                return true;
            }
        }

        // King attacks
        for (int[] d : ALL_DIRS) {
            int r = targetRow + d[0];
            int c = targetCol + d[1];
            if (r >= 0 && r < 8 && c >= 0 && c < 8
                    && isEnemyPiece(board, r, c, byColor, PieceType.KING)) {
                return true;
            }
        }

        // Orthogonal rays (Rook / Queen)
        if (isAttackedAlongRays(board, targetRow, targetCol, byColor, ORTHOGONAL_DIRS, PieceType.ROOK)) {
            return true;
        }

        // Diagonal rays (Bishop / Queen)
        return isAttackedAlongRays(board, targetRow, targetCol, byColor, DIAGONAL_DIRS, PieceType.BISHOP);
    }

    private static boolean isAttackedAlongRays(
            Board board,
            int startRow,
            int startCol,
            Color byColor,
            int[][] dirs,
            PieceType primarySlider) {
        for (int[] d : dirs) {
            int r = startRow + d[0];
            int c = startCol + d[1];
            while (r >= 0 && r < 8 && c >= 0 && c < 8) {
                Piece piece = board.getPiece(r, c);
                if (piece != null) {
                    if (piece.getColor() == byColor) {
                        PieceType type = piece.getType();
                        if (type == primarySlider || type == PieceType.QUEEN) {
                            return true;
                        }
                    }
                    break;
                }
                r += d[0];
                c += d[1];
            }
        }
        return false;
    }

    private static boolean isEnemyPiece(Board board, int row, int col, Color byColor, PieceType expectedType) {
        if (col < 0 || col >= 8) {
            return false;
        }
        Piece piece = board.getPiece(row, col);
        return piece != null && piece.getColor() == byColor && piece.getType() == expectedType;
    }
}
