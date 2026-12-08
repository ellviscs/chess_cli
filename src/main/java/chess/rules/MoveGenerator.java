package chess.rules;

import chess.Board;
import chess.model.Color;
import chess.model.Move;
import chess.model.MoveUndo;
import chess.model.PieceType;
import chess.model.Position;
import chess.pieces.Piece;

import java.util.ArrayList;
import java.util.List;

/**
 * Fast piece-based legal move generator supporting full search, early exit for check/stalemate,
 * and capture/promotion/check filtering for quiescence search.
 */
public final class MoveGenerator {

    private static final char[] PROMOTION_PIECES = {'q', 'r', 'b', 'n'};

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

    private MoveGenerator() {
    }

    public static List<Move> generateLegalMoves(Board board, Color color) {
        List<Move> moves = new ArrayList<>(40);
        collectLegalMoves(board, color, moves, false);
        return moves;
    }

    public static boolean hasAnyLegalMove(Board board, Color color) {
        return collectLegalMoves(board, color, null, true);
    }

    public static List<Move> generateCaptureAndCheckMoves(Board board, Color color) {
        List<Move> legalMoves = generateLegalMoves(board, color);
        List<Move> forcing = new ArrayList<>();
        Color opponent = color.opposite();

        for (Move move : legalMoves) {
            if (board.isCaptureMove(move) || move.isPromotion()) {
                forcing.add(move);
                continue;
            }
            MoveUndo undo = board.makeMoveFast(move, color);
            try {
                if (board.isInCheck(opponent)) {
                    forcing.add(move);
                }
            } finally {
                board.unmakeMove(undo);
            }
        }
        return forcing;
    }

    private static boolean collectLegalMoves(Board board, Color color, List<Move> out, boolean stopOnFirst) {
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                Piece piece = board.getPiece(row, col);
                if (piece == null || piece.getColor() != color) {
                    continue;
                }
                Position from = Position.of(row, col);
                boolean found = switch (piece.getType()) {
                    case PAWN -> collectPawnMoves(board, from, color, out, stopOnFirst);
                    case KNIGHT -> collectJumpMoves(board, from, color, KNIGHT_DELTAS, out, stopOnFirst);
                    case BISHOP -> collectSlidingMoves(board, from, color, DIAGONAL_DIRS, out, stopOnFirst);
                    case ROOK -> collectSlidingMoves(board, from, color, ORTHOGONAL_DIRS, out, stopOnFirst);
                    case QUEEN -> collectSlidingMoves(board, from, color, ALL_DIRS, out, stopOnFirst);
                    case KING -> collectKingMoves(board, from, color, out, stopOnFirst);
                };
                if (stopOnFirst && found) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean collectPawnMoves(
            Board board,
            Position from,
            Color color,
            List<Move> out,
            boolean stopOnFirst) {
        int dir = color == Color.WHITE ? -1 : 1;
        int startRow = color == Color.WHITE ? 6 : 1;
        int promoRow = color == Color.WHITE ? 0 : 7;
        int row = from.row();
        int col = from.col();
        int nextRow = row + dir;

        if (nextRow < 0 || nextRow >= 8) {
            return false;
        }

        // Single push
        if (board.getPiece(nextRow, col) == null) {
            if (tryAddPawnMove(board, from, Position.of(nextRow, col), nextRow == promoRow, color, out, stopOnFirst)) {
                return true;
            }
            // Double push from starting rank
            if (row == startRow) {
                int twoRow = row + 2 * dir;
                if (board.getPiece(twoRow, col) == null) {
                    if (tryAddLegalMove(board, new Move(from, Position.of(twoRow, col)), color, out, stopOnFirst)) {
                        return true;
                    }
                }
            }
        }

        // Diagonal captures & en passant
        Position epTarget = board.getEnPassantTarget();
        for (int dc = -1; dc <= 1; dc += 2) {
            int nextCol = col + dc;
            if (nextCol < 0 || nextCol >= 8) {
                continue;
            }
            Position to = Position.of(nextRow, nextCol);
            Piece target = board.getPiece(nextRow, nextCol);
            boolean isCapture = target != null && target.getColor() != color;
            boolean isEnPassant = false;
            if (!isCapture && target == null && epTarget != null && to.equals(epTarget)) {
                Piece adjacentPawn = board.getPiece(row, nextCol);
                isEnPassant = adjacentPawn != null
                        && adjacentPawn.getType() == PieceType.PAWN
                        && adjacentPawn.getColor() != color;
            }

            if (isCapture || isEnPassant) {
                if (tryAddPawnMove(board, from, to, nextRow == promoRow, color, out, stopOnFirst)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean tryAddPawnMove(
            Board board,
            Position from,
            Position to,
            boolean isPromotion,
            Color color,
            List<Move> out,
            boolean stopOnFirst) {
        if (!isPromotion) {
            return tryAddLegalMove(board, new Move(from, to), color, out, stopOnFirst);
        }
        if (stopOnFirst) {
            return tryAddLegalMove(board, new Move(from, to, 'q'), color, out, true);
        }
        Move probe = new Move(from, to, 'q');
        if (!board.leavesKingInCheck(probe, color)) {
            for (char promo : PROMOTION_PIECES) {
                out.add(new Move(from, to, promo));
            }
        }
        return false;
    }

    private static boolean collectJumpMoves(
            Board board,
            Position from,
            Color color,
            int[][] deltas,
            List<Move> out,
            boolean stopOnFirst) {
        for (int[] d : deltas) {
            int r = from.row() + d[0];
            int c = from.col() + d[1];
            if (r < 0 || r >= 8 || c < 0 || c >= 8) {
                continue;
            }
            Piece target = board.getPiece(r, c);
            if (target == null || target.getColor() != color) {
                if (tryAddLegalMove(board, new Move(from, Position.of(r, c)), color, out, stopOnFirst)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean collectSlidingMoves(
            Board board,
            Position from,
            Color color,
            int[][] dirs,
            List<Move> out,
            boolean stopOnFirst) {
        for (int[] d : dirs) {
            int r = from.row() + d[0];
            int c = from.col() + d[1];
            while (r >= 0 && r < 8 && c >= 0 && c < 8) {
                Piece target = board.getPiece(r, c);
                if (target == null) {
                    if (tryAddLegalMove(board, new Move(from, Position.of(r, c)), color, out, stopOnFirst)) {
                        return true;
                    }
                } else {
                    if (target.getColor() != color) {
                        if (tryAddLegalMove(board, new Move(from, Position.of(r, c)), color, out, stopOnFirst)) {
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

    private static boolean collectKingMoves(
            Board board,
            Position from,
            Color color,
            List<Move> out,
            boolean stopOnFirst) {
        if (collectJumpMoves(board, from, color, ALL_DIRS, out, stopOnFirst)) {
            return true;
        }

        int homeRow = color == Color.WHITE ? 7 : 0;
        if (from.row() != homeRow || from.col() != 4) {
            return false;
        }

        Color enemy = color.opposite();
        if (AttackDetector.isSquareAttacked(board, from, enemy)) {
            return false;
        }

        // Kingside castling
        if (board.canCastleKingside(color)
                && board.getPiece(homeRow, 5) == null
                && board.getPiece(homeRow, 6) == null
                && !AttackDetector.isSquareAttacked(board, Position.of(homeRow, 5), enemy)
                && !AttackDetector.isSquareAttacked(board, Position.of(homeRow, 6), enemy)) {
            if (stopOnFirst) {
                return true;
            }
            out.add(new Move(from, Position.of(homeRow, 6)));
        }

        // Queenside castling (b-file square must be empty, but need not be unattacked)
        if (board.canCastleQueenside(color)
                && board.getPiece(homeRow, 3) == null
                && board.getPiece(homeRow, 2) == null
                && board.getPiece(homeRow, 1) == null
                && !AttackDetector.isSquareAttacked(board, Position.of(homeRow, 3), enemy)
                && !AttackDetector.isSquareAttacked(board, Position.of(homeRow, 2), enemy)) {
            if (stopOnFirst) {
                return true;
            }
            out.add(new Move(from, Position.of(homeRow, 2)));
        }

        return false;
    }

    private static boolean tryAddLegalMove(
            Board board,
            Move move,
            Color color,
            List<Move> out,
            boolean stopOnFirst) {
        if (board.leavesKingInCheck(move, color)) {
            return false;
        }
        if (stopOnFirst) {
            return true;
        }
        out.add(move);
        return false;
    }
}
