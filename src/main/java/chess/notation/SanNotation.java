package chess.notation;

import chess.Board;
import chess.model.Color;
import chess.model.Move;
import chess.model.PieceType;
import chess.model.Position;
import chess.pieces.Bishop;
import chess.pieces.King;
import chess.pieces.Knight;
import chess.pieces.Pawn;
import chess.pieces.Piece;
import chess.pieces.Queen;
import chess.pieces.Rook;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Standard Algebraic Notation (SAN) and coordinate-notation parser and formatter.
 */
public final class SanNotation {

    private static final Pattern COORD_LOWER_PATTERN = Pattern.compile("^[a-h][1-8]\\s*[a-h][1-8]\\s*[qrbn]?$");
    private static final Pattern COORD_UPPER_PATTERN = Pattern.compile("^[A-H][1-8]\\s*[A-H][1-8]\\s*[QRBN]?$");
    private static final Pattern SAN_PIECE_PATTERN = Pattern.compile("^([KQRBNkqrn])([a-h])?([1-8])?(x)?([a-h][1-8])$");
    private static final Pattern SAN_PAWN_PATTERN = Pattern.compile("^([a-h])?(x)?([a-h][1-8])(?:=?([QRBNqrbn]))?$");

    private SanNotation() {
    }

    public static Board.MoveResolution resolveMove(Board board, String rawInput, Color currentTurn) {
        if (rawInput == null || rawInput.trim().isEmpty()) {
            return Board.MoveResolution.error("Please enter a move.");
        }

        String trimmed = rawInput.trim();
        String compactNoCheck = trimmed.replaceAll("\\s+", "").replaceAll("[+#!?]+$", "");
        String castlingLower = compactNoCheck.toLowerCase();
        if (castlingLower.equals("o-o") || castlingLower.equals("0-0")
                || castlingLower.equals("o-o-o") || castlingLower.equals("0-0-0")) {
            Move castleMove = Move.parse(castlingLower, currentTurn).orElseThrow();
            Optional<String> validation = board.validateMove(castleMove, currentTurn);
            return validation.map(Board.MoveResolution::error)
                    .orElseGet(() -> Board.MoveResolution.ok(castleMove));
        }

        String coordCandidate = trimmed.replaceAll("[+#!?]+$", "").trim();
        if (COORD_LOWER_PATTERN.matcher(coordCandidate).matches()
                || COORD_UPPER_PATTERN.matcher(coordCandidate).matches()) {
            Optional<Move> parsed = Move.parse(coordCandidate);
            if (parsed.isPresent()) {
                Move move = parsed.get();
                Optional<String> validation = board.validateMove(move, currentTurn);
                return validation.map(Board.MoveResolution::error)
                        .orElseGet(() -> Board.MoveResolution.ok(move));
            }
        }

        Matcher pieceMatcher = SAN_PIECE_PATTERN.matcher(compactNoCheck);
        if (pieceMatcher.matches()) {
            char pieceCode = Character.toUpperCase(pieceMatcher.group(1).charAt(0));
            Class<? extends Piece> pieceClass = switch (pieceCode) {
                case 'K' -> King.class;
                case 'Q' -> Queen.class;
                case 'R' -> Rook.class;
                case 'B' -> Bishop.class;
                case 'N' -> Knight.class;
                default -> throw new IllegalStateException("Unexpected piece code: " + pieceCode);
            };
            Character fileHint = pieceMatcher.group(2) == null ? null : pieceMatcher.group(2).charAt(0);
            Character rankHint = pieceMatcher.group(3) == null ? null : pieceMatcher.group(3).charAt(0);
            boolean captureMarked = pieceMatcher.group(4) != null;
            Position target = Position.fromNotation(pieceMatcher.group(5)).orElseThrow();

            return resolveSanCandidates(
                    board, pieceClass, fileHint, rankHint, captureMarked, target, null, currentTurn, trimmed);
        }

        Matcher pawnMatcher = SAN_PAWN_PATTERN.matcher(compactNoCheck);
        if (pawnMatcher.matches()) {
            Character sourceFile = pawnMatcher.group(1) == null ? null : pawnMatcher.group(1).charAt(0);
            boolean captureMarked = pawnMatcher.group(2) != null;
            Position target = Position.fromNotation(pawnMatcher.group(3)).orElseThrow();
            Character promotion = pawnMatcher.group(4) == null
                    ? null
                    : Character.toLowerCase(pawnMatcher.group(4).charAt(0));

            Board.MoveResolution pawnResolution = resolveSanCandidates(
                    board, Pawn.class, sourceFile, null, captureMarked, target, promotion, currentTurn, trimmed);
            if (!pawnResolution.isSuccess()
                    && Character.valueOf('b').equals(sourceFile)
                    && !captureMarked
                    && promotion == null) {
                Board.MoveResolution bishopFallback = resolveSanCandidates(
                        board, Bishop.class, null, null, false, target, null, currentTurn, trimmed);
                if (bishopFallback.isSuccess()) {
                    return bishopFallback;
                }
            }
            return pawnResolution;
        }

        return Board.MoveResolution.error(
                "Invalid format. Examples: e4, Nf3, Bxc4, exd5, O-O, e8=Q, or e2e4.");
    }

    private static Board.MoveResolution resolveSanCandidates(
            Board board,
            Class<? extends Piece> pieceClass,
            Character fileHint,
            Character rankHint,
            boolean captureMarked,
            Position target,
            Character promotion,
            Color currentTurn,
            String originalInput) {
        List<Move> matches = new ArrayList<>();

        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                Piece piece = board.getPiece(row, col);
                if (piece == null || piece.getColor() != currentTurn || !pieceClass.isInstance(piece)) {
                    continue;
                }
                if (fileHint != null && col != (fileHint - 'a')) {
                    continue;
                }
                if (rankHint != null && row != (8 - (rankHint - '0'))) {
                    continue;
                }
                if (pieceClass == Pawn.class && fileHint == null && col != target.col()) {
                    continue;
                }

                Position from = Position.of(row, col);
                Move candidate = new Move(from, target, promotion);
                if (captureMarked && board.getPiece(target) == null && !board.isEnPassantMove(candidate)) {
                    continue;
                }
                if (board.isLegalMove(candidate, currentTurn)) {
                    matches.add(candidate);
                }
            }
        }

        if (matches.size() == 1) {
            return Board.MoveResolution.ok(matches.get(0));
        }
        if (matches.size() > 1) {
            StringBuilder candidates = new StringBuilder();
            for (int i = 0; i < matches.size(); i++) {
                if (i > 0) {
                    candidates.append(", ");
                }
                Move m = matches.get(i);
                candidates.append(m.from().toNotation()).append(m.to().toNotation());
            }
            return Board.MoveResolution.error(
                    "Ambiguous move '" + originalInput + "'. Specify source file or rank (candidates: "
                            + candidates + ").");
        }

        Position enPassantTarget = board.getEnPassantTarget();
        if (captureMarked && board.getPiece(target) == null
                && (pieceClass != Pawn.class || enPassantTarget == null || !target.equals(enPassantTarget))) {
            return Board.MoveResolution.error("No piece to capture on " + target.toNotation() + ".");
        }
        return Board.MoveResolution.error("No legal move matches '" + originalInput + "'.");
    }

    public static String toSan(Board board, Move move, Color moverColor) {
        Piece piece = board.getPiece(move.from());
        if (piece == null) {
            return move.from().toNotation() + move.to().toNotation();
        }

        if (board.isCastlingMove(move)) {
            return move.to().col() == 6 ? "O-O" : "O-O-O";
        }

        boolean isCapture = board.getPiece(move.to()) != null || board.isEnPassantMove(move);

        if (piece instanceof Pawn pawn) {
            StringBuilder sb = new StringBuilder();
            if (isCapture) {
                sb.append((char) ('a' + move.from().col())).append('x');
            }
            sb.append(move.to().toNotation());
            if (move.to().row() == pawn.getPromotionRow()) {
                char promo = move.promotion() == null ? 'Q' : Character.toUpperCase(move.promotion());
                sb.append('=').append(promo);
            }
            return sb.toString();
        }

        String pieceLetter = piece.getType().sanLetter();
        String disambiguation = computeDisambiguation(board, piece, move.from(), move.to(), moverColor);
        return pieceLetter + disambiguation + (isCapture ? "x" : "") + move.to().toNotation();
    }

    private static String computeDisambiguation(
            Board board,
            Piece piece,
            Position from,
            Position to,
            Color moverColor) {
        List<Position> otherOrigins = new ArrayList<>();
        PieceType type = piece.getType();
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                if (row == from.row() && col == from.col()) {
                    continue;
                }
                Piece other = board.getPiece(row, col);
                if (other != null && other.getColor() == moverColor && other.getType() == type) {
                    Position otherPos = Position.of(row, col);
                    if (board.isLegalMove(new Move(otherPos, to), moverColor)) {
                        otherOrigins.add(otherPos);
                    }
                }
            }
        }

        if (otherOrigins.isEmpty()) {
            return "";
        }

        boolean sameFile = false;
        boolean sameRank = false;
        for (Position other : otherOrigins) {
            if (other.col() == from.col()) {
                sameFile = true;
            }
            if (other.row() == from.row()) {
                sameRank = true;
            }
        }

        if (!sameFile) {
            return String.valueOf((char) ('a' + from.col()));
        }
        if (!sameRank) {
            return String.valueOf(8 - from.row());
        }
        return from.toNotation();
    }

    public static List<String> getLegalSanMoves(Board board, Color color) {
        Set<String> sanMoves = new TreeSet<>();
        for (Move move : board.getLegalMoves(color)) {
            sanMoves.add(toSan(board, move, color));
        }
        return new ArrayList<>(sanMoves);
    }
}
