package chess.notation;

import chess.Board;
import chess.model.Color;
import chess.model.PieceType;
import chess.model.Position;
import chess.pieces.Bishop;
import chess.pieces.King;
import chess.pieces.Knight;
import chess.pieces.Pawn;
import chess.pieces.Piece;
import chess.pieces.Queen;
import chess.pieces.Rook;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Standard Forsyth-Edwards Notation (FEN) parser and serializer.
 */
public final class FenCodec {

    public static final String INITIAL_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    public record FenPosition(
            Board board,
            Color sideToMove,
            int halfMoveClock,
            int fullMoveNumber) {
    }

    private FenCodec() {
    }

    public static FenPosition parse(String fen) {
        if (fen == null || fen.isBlank()) {
            throw new IllegalArgumentException("FEN string cannot be null or blank.");
        }

        String[] parts = fen.trim().split("\\s+");
        if (parts.length != 4 && parts.length != 6) {
            throw new IllegalArgumentException("FEN must have 4 or 6 fields, found " + parts.length + ": " + fen);
        }

        Board board = new Board();
        board.clearBoard();

        parsePiecePlacement(parts[0], board);
        Color sideToMove = parseSideToMove(parts[1]);
        parseCastlingRights(parts[2], board);
        Position epTarget = parseEnPassant(parts[3]);
        board.setEnPassantTarget(epTarget);

        int halfMoveClock = 0;
        int fullMoveNumber = 1;
        if (parts.length == 6) {
            halfMoveClock = parseNonNegativeInt(parts[4], "halfmove clock");
            fullMoveNumber = parsePositiveInt(parts[5], "fullmove number");
        }

        return new FenPosition(board, sideToMove, halfMoveClock, fullMoveNumber);
    }

    public static String toFen(Board board, Color sideToMove) {
        return toFen(board, sideToMove, 0, 1);
    }

    public static String toFen(Board board, Color sideToMove, int halfMoveClock, int fullMoveNumber) {
        StringBuilder sb = new StringBuilder(64);

        for (int row = 0; row < 8; row++) {
            if (row > 0) {
                sb.append('/');
            }
            int emptyCount = 0;
            for (int col = 0; col < 8; col++) {
                Piece piece = board.getPiece(row, col);
                if (piece == null) {
                    emptyCount++;
                } else {
                    if (emptyCount > 0) {
                        sb.append(emptyCount);
                        emptyCount = 0;
                    }
                    sb.append(piece.getTypeCode());
                }
            }
            if (emptyCount > 0) {
                sb.append(emptyCount);
            }
        }

        sb.append(' ').append(sideToMove == Color.WHITE ? 'w' : 'b').append(' ');

        StringBuilder castling = new StringBuilder(4);
        if (board.canCastleKingside(Color.WHITE)) {
            castling.append('K');
        }
        if (board.canCastleQueenside(Color.WHITE)) {
            castling.append('Q');
        }
        if (board.canCastleKingside(Color.BLACK)) {
            castling.append('k');
        }
        if (board.canCastleQueenside(Color.BLACK)) {
            castling.append('q');
        }
        sb.append(castling.isEmpty() ? "-" : castling);

        sb.append(' ');
        Position ep = board.getEnPassantTarget();
        sb.append(ep != null ? ep.toNotation() : "-");

        sb.append(' ').append(Math.max(0, halfMoveClock));
        sb.append(' ').append(Math.max(1, fullMoveNumber));

        return sb.toString();
    }

    private static void parsePiecePlacement(String placement, Board board) {
        String[] ranks = placement.split("/", -1);
        if (ranks.length != 8) {
            throw new IllegalArgumentException("FEN piece placement must have 8 ranks, found " + ranks.length);
        }

        for (int row = 0; row < 8; row++) {
            String rank = ranks[row];
            int col = 0;
            for (int i = 0; i < rank.length(); i++) {
                char c = rank.charAt(i);
                if (c >= '1' && c <= '8') {
                    col += c - '0';
                } else {
                    if (col >= 8) {
                        throw new IllegalArgumentException("FEN rank " + (8 - row) + " overflows 8 files.");
                    }
                    Piece piece = createPieceFromFenChar(c);
                    // Mark Kings and Rooks as moved initially; parseCastlingRights re-enables eligible ones.
                    if (piece.getType() == PieceType.KING || piece.getType() == PieceType.ROOK) {
                        piece.setHasMoved(true);
                    }
                    board.setPiece(Position.of(row, col), piece);
                    col++;
                }
            }
            if (col != 8) {
                throw new IllegalArgumentException("FEN rank " + (8 - row) + " has " + col + " squares instead of 8.");
            }
        }
    }

    private static Piece createPieceFromFenChar(char c) {
        Color color = Character.isUpperCase(c) ? Color.WHITE : Color.BLACK;
        return switch (Character.toLowerCase(c)) {
            case 'p' -> new Pawn(color);
            case 'n' -> new Knight(color);
            case 'b' -> new Bishop(color);
            case 'r' -> new Rook(color);
            case 'q' -> new Queen(color);
            case 'k' -> new King(color);
            default -> throw new IllegalArgumentException("Invalid FEN piece character: '" + c + "'");
        };
    }

    private static Color parseSideToMove(String side) {
        return switch (side) {
            case "w" -> Color.WHITE;
            case "b" -> Color.BLACK;
            default -> throw new IllegalArgumentException("Invalid FEN side to move: '" + side + "'");
        };
    }

    private static void parseCastlingRights(String castling, Board board) {
        if (castling.equals("-")) {
            return;
        }
        Set<Character> seen = new HashSet<>();
        for (int i = 0; i < castling.length(); i++) {
            char right = castling.charAt(i);
            if (!seen.add(right)) {
                throw new IllegalArgumentException("Duplicate FEN castling right: '" + right + "'");
            }
            switch (right) {
                case 'K' -> enableCastling(board, 7, 7, Color.WHITE, 'K');
                case 'Q' -> enableCastling(board, 7, 0, Color.WHITE, 'Q');
                case 'k' -> enableCastling(board, 0, 7, Color.BLACK, 'k');
                case 'q' -> enableCastling(board, 0, 0, Color.BLACK, 'q');
                default -> throw new IllegalArgumentException("Invalid FEN castling right: '" + right + "'");
            }
        }
    }

    private static void enableCastling(Board board, int homeRow, int rookCol, Color color, char right) {
        Piece king = board.getPiece(homeRow, 4);
        Piece rook = board.getPiece(homeRow, rookCol);
        if (king == null || king.getColor() != color || king.getType() != PieceType.KING
                || rook == null || rook.getColor() != color || rook.getType() != PieceType.ROOK) {
            throw new IllegalArgumentException(
                    "FEN castling right '" + right + "' is incompatible with piece placement.");
        }
        king.setHasMoved(false);
        rook.setHasMoved(false);
    }

    private static Position parseEnPassant(String epField) {
        if (epField.equals("-")) {
            return null;
        }
        Optional<Position> pos = Position.fromNotation(epField);
        if (pos.isEmpty()) {
            throw new IllegalArgumentException("Invalid FEN en passant square: '" + epField + "'");
        }
        Position target = pos.get();
        if (target.row() != 2 && target.row() != 5) {
            throw new IllegalArgumentException("FEN en passant square must be on rank 3 or 6: '" + epField + "'");
        }
        return target;
    }

    private static int parseNonNegativeInt(String value, String label) {
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < 0) {
                throw new IllegalArgumentException("FEN " + label + " must be >= 0: " + value);
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid FEN " + label + ": '" + value + "'", e);
        }
    }

    private static int parsePositiveInt(String value, String label) {
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < 1) {
                throw new IllegalArgumentException("FEN " + label + " must be >= 1: " + value);
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid FEN " + label + ": '" + value + "'", e);
        }
    }
}
