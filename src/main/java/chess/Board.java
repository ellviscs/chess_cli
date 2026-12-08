package chess;

import chess.model.Color;
import chess.model.GameStatus;
import chess.model.Move;
import chess.model.MoveUndo;
import chess.model.Position;
import chess.notation.FenCodec;
import chess.pieces.*;
import chess.rules.MoveGenerator;
import chess.ui.BoardRenderer;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Board {

    private static final Pattern COORD_LOWER_PATTERN = Pattern.compile("^[a-h][1-8]\\s*[a-h][1-8]\\s*[qrbn]?$");
    private static final Pattern COORD_UPPER_PATTERN = Pattern.compile("^[A-H][1-8]\\s*[A-H][1-8]\\s*[QRBN]?$");
    private static final Pattern SAN_PIECE_PATTERN = Pattern.compile("^([KQRBNkqrn])([a-h])?([1-8])?(x)?([a-h][1-8])$");
    private static final Pattern SAN_PAWN_PATTERN = Pattern.compile("^([a-h])?(x)?([a-h][1-8])(?:=?([QRBNqrbn]))?$");

    public record MoveResolution(Move move, String error) {
        public boolean isSuccess() {
            return move != null && error == null;
        }

        public static MoveResolution ok(Move move) {
            return new MoveResolution(move, null);
        }

        public static MoveResolution error(String message) {
            return new MoveResolution(null, message);
        }
    }

    private final Piece[][] board = new Piece[8][8];
    private Position enPassantTarget;
    private Move lastMove;
    private final List<Piece> capturedByWhite = new ArrayList<>();
    private final List<Piece> capturedByBlack = new ArrayList<>();
    private final List<String> moveHistory = new ArrayList<>();

    public Board() {
        resetBoard();
    }

    public Position getEnPassantTarget() {
        return enPassantTarget;
    }

    public Move getLastMove() {
        return lastMove;
    }

    public List<Piece> getCapturedPieces(Color capturer) {
        return capturer == Color.WHITE
                ? List.copyOf(capturedByWhite)
                : List.copyOf(capturedByBlack);
    }

    public List<String> getMoveHistory() {
        return List.copyOf(moveHistory);
    }

    public int getMaterialBalance(Color color) {
        int balance = 0;
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                Piece piece = board[row][col];
                if (piece == null) {
                    continue;
                }
                if (piece.getColor() == color) {
                    balance += piece.getMaterialValue();
                } else {
                    balance -= piece.getMaterialValue();
                }
            }
        }
        return balance;
    }

    public void clearBoard() {
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                board[row][col] = null;
            }
        }
        enPassantTarget = null;
        lastMove = null;
        capturedByWhite.clear();
        capturedByBlack.clear();
        moveHistory.clear();
    }

    public void setPiece(Position pos, Piece piece) {
        if (pos == null || !pos.isValid()) {
            throw new IllegalArgumentException("Invalid board position: " + pos);
        }
        board[pos.row()][pos.col()] = piece;
    }

    public Piece getPiece(Position pos) {
        if (pos == null || !pos.isValid()) {
            return null;
        }
        return board[pos.row()][pos.col()];
    }

    public Piece getPiece(int row, int col) {
        if (row < 0 || row >= 8 || col < 0 || col >= 8) {
            return null;
        }
        return board[row][col];
    }

    public void resetBoard() {
        clearBoard();
        setupBackRank(0, Color.BLACK);
        setupPawnRank(1, Color.BLACK);
        setupPawnRank(6, Color.WHITE);
        setupBackRank(7, Color.WHITE);
    }

    public void setEnPassantTarget(Position target) {
        enPassantTarget = target;
    }

    public static FenCodec.FenPosition fromFen(String fen) {
        return FenCodec.parse(fen);
    }

    public String toFen(Color sideToMove) {
        return FenCodec.toFen(this, sideToMove);
    }

    public Board copy() {
        Board copy = new Board();
        copy.clearBoard();
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                Piece piece = board[row][col];
                if (piece != null) {
                    Piece copiedPiece = piece.copy();
                    copiedPiece.setHasMoved(piece.hasMoved());
                    copy.board[row][col] = copiedPiece;
                }
            }
        }
        copy.enPassantTarget = enPassantTarget;
        copy.lastMove = lastMove;
        copy.capturedByWhite.addAll(capturedByWhite.stream().map(Piece::copy).toList());
        copy.capturedByBlack.addAll(capturedByBlack.stream().map(Piece::copy).toList());
        copy.moveHistory.addAll(moveHistory);
        return copy;
    }

    public Board copyForSearch() {
        return copy();
    }

    public List<Move> getLegalMoves(Color color) {
        return MoveGenerator.generateLegalMoves(this, color);
    }

    public List<Move> getCaptureAndCheckMoves(Color color) {
        return MoveGenerator.generateCaptureAndCheckMoves(this, color);
    }

    public boolean isLegalMove(Move move, Color color) {
        return validateMove(move, color).isEmpty();
    }

    public boolean isCaptureMove(Move move) {
        if (move == null) {
            return false;
        }
        Piece movingPiece = getPiece(move.from());
        return movingPiece != null
                && (getPiece(move.to()) != null || isEnPassantCapture(move, movingPiece));
    }

    public boolean isEnPassantMove(Move move) {
        if (move == null) {
            return false;
        }
        Piece piece = getPiece(move.from());
        return isEnPassantCapture(move, piece);
    }

    public boolean isCastlingMove(Move move) {
        if (move == null) {
            return false;
        }
        Piece piece = getPiece(move.from());
        return piece != null && isCastlingAttempt(move, piece);
    }

    public boolean canCastleKingside(Color color) {
        int homeRow = color == Color.WHITE ? 7 : 0;
        Piece king = getPiece(homeRow, 4);
        Piece rook = getPiece(homeRow, 7);
        return king instanceof King && !king.hasMoved()
                && rook instanceof Rook && !rook.hasMoved()
                && rook.getColor() == color && king.getColor() == color;
    }

    public boolean canCastleQueenside(Color color) {
        int homeRow = color == Color.WHITE ? 7 : 0;
        Piece king = getPiece(homeRow, 4);
        Piece rook = getPiece(homeRow, 0);
        return king instanceof King && !king.hasMoved()
                && rook instanceof Rook && !rook.hasMoved()
                && rook.getColor() == color && king.getColor() == color;
    }

    public int getCastlingRightsMask() {
        int mask = 0;
        if (canCastleKingside(Color.WHITE)) mask |= 1;
        if (canCastleQueenside(Color.WHITE)) mask |= 2;
        if (canCastleKingside(Color.BLACK)) mask |= 4;
        if (canCastleQueenside(Color.BLACK)) mask |= 8;
        return mask;
    }

    private void setupBackRank(int row, Color color) {
        board[row][0] = new Rook(color);
        board[row][1] = new Knight(color);
        board[row][2] = new Bishop(color);
        board[row][3] = new Queen(color);
        board[row][4] = new King(color);
        board[row][5] = new Bishop(color);
        board[row][6] = new Knight(color);
        board[row][7] = new Rook(color);
    }

    private void setupPawnRank(int row, Color color) {
        for (int col = 0; col < 8; col++) {
            board[row][col] = new Pawn(color);
        }
    }

    public void printBoard(Color perspective) {
        System.out.print(BoardRenderer.render(this, perspective, null, false, false));
    }

    public MoveResolution resolveMove(String rawInput, Color currentTurn) {
        if (rawInput == null || rawInput.trim().isEmpty()) {
            return MoveResolution.error("Please enter a move.");
        }

        String trimmed = rawInput.trim();
        String compactNoCheck = trimmed.replaceAll("\\s+", "").replaceAll("[+#!?]+$", "");
        String castlingLower = compactNoCheck.toLowerCase();
        if (castlingLower.equals("o-o") || castlingLower.equals("0-0")
                || castlingLower.equals("o-o-o") || castlingLower.equals("0-0-0")) {
            Move castleMove = Move.parse(castlingLower, currentTurn).orElseThrow();
            Optional<String> validation = validateMove(castleMove, currentTurn);
            return validation.map(MoveResolution::error).orElseGet(() -> MoveResolution.ok(castleMove));
        }

        String coordCandidate = trimmed.replaceAll("[+#!?]+$", "").trim();
        if (COORD_LOWER_PATTERN.matcher(coordCandidate).matches()
                || COORD_UPPER_PATTERN.matcher(coordCandidate).matches()) {
            Optional<Move> parsed = Move.parse(coordCandidate);
            if (parsed.isPresent()) {
                Move move = parsed.get();
                Optional<String> validation = validateMove(move, currentTurn);
                return validation.map(MoveResolution::error).orElseGet(() -> MoveResolution.ok(move));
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

            return resolveSanCandidates(pieceClass, fileHint, rankHint, captureMarked, target, null, currentTurn, trimmed);
        }

        Matcher pawnMatcher = SAN_PAWN_PATTERN.matcher(compactNoCheck);
        if (pawnMatcher.matches()) {
            Character sourceFile = pawnMatcher.group(1) == null ? null : pawnMatcher.group(1).charAt(0);
            boolean captureMarked = pawnMatcher.group(2) != null;
            Position target = Position.fromNotation(pawnMatcher.group(3)).orElseThrow();
            Character promotion = pawnMatcher.group(4) == null
                    ? null
                    : Character.toLowerCase(pawnMatcher.group(4).charAt(0));

            MoveResolution pawnResolution = resolveSanCandidates(
                    Pawn.class, sourceFile, null, captureMarked, target, promotion, currentTurn, trimmed);
            if (!pawnResolution.isSuccess()
                    && Character.valueOf('b').equals(sourceFile)
                    && !captureMarked
                    && promotion == null) {
                MoveResolution bishopFallback = resolveSanCandidates(
                        Bishop.class, null, null, false, target, null, currentTurn, trimmed);
                if (bishopFallback.isSuccess()) {
                    return bishopFallback;
                }
            }
            return pawnResolution;
        }

        return MoveResolution.error("Invalid format. Examples: e4, Nf3, Bxc4, exd5, O-O, e8=Q, or e2e4.");
    }

    private MoveResolution resolveSanCandidates(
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
                Piece piece = board[row][col];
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

                Position from = new Position(row, col);
                Move candidate = new Move(from, target, promotion);
                if (captureMarked && getPiece(target) == null && !isEnPassantCapture(candidate, piece)) {
                    continue;
                }
                if (validateMove(candidate, currentTurn).isEmpty()) {
                    matches.add(candidate);
                }
            }
        }

        if (matches.size() == 1) {
            return MoveResolution.ok(matches.get(0));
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
            return MoveResolution.error(
                    "Ambiguous move '" + originalInput + "'. Specify source file or rank (candidates: "
                            + candidates + ").");
        }

        if (captureMarked && getPiece(target) == null
                && (pieceClass != Pawn.class || enPassantTarget == null || !target.equals(enPassantTarget))) {
            return MoveResolution.error("No piece to capture on " + target.toNotation() + ".");
        }
        return MoveResolution.error("No legal move matches '" + originalInput + "'.");
    }

    public String toSan(Move move, Color moverColor) {
        Piece piece = getPiece(move.from());
        if (piece == null) {
            return move.from().toNotation() + move.to().toNotation();
        }

        if (isCastlingAttempt(move, piece)) {
            return move.to().col() == 6 ? "O-O" : "O-O-O";
        }

        boolean isCapture = getPiece(move.to()) != null || isEnPassantCapture(move, piece);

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

        String pieceLetter = piece.getTypeCode().toUpperCase();
        String disambiguation = computeDisambiguation(piece, move.from(), move.to(), moverColor);
        return pieceLetter + disambiguation + (isCapture ? "x" : "") + move.to().toNotation();
    }

    private String computeDisambiguation(Piece piece, Position from, Position to, Color moverColor) {
        List<Position> otherOrigins = new ArrayList<>();
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                if (row == from.row() && col == from.col()) {
                    continue;
                }
                Piece other = board[row][col];
                if (other != null && other.getColor() == moverColor && other.getClass() == piece.getClass()) {
                    Position otherPos = new Position(row, col);
                    if (validateMove(new Move(otherPos, to), moverColor).isEmpty()) {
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

    public List<String> getLegalSanMoves(Color color) {
        Set<String> sanMoves = new TreeSet<>();
        char[] promoOptions = {'q', 'r', 'b', 'n'};

        for (int fromRow = 0; fromRow < 8; fromRow++) {
            for (int fromCol = 0; fromCol < 8; fromCol++) {
                Piece piece = board[fromRow][fromCol];
                if (piece == null || piece.getColor() != color) {
                    continue;
                }
                Position from = new Position(fromRow, fromCol);
                for (int toRow = 0; toRow < 8; toRow++) {
                    for (int toCol = 0; toCol < 8; toCol++) {
                        Position to = new Position(toRow, toCol);
                        Move move = new Move(from, to);
                        if (validateMove(move, color).isEmpty()) {
                            if (isPromotionMove(move, color)) {
                                for (char promo : promoOptions) {
                                    sanMoves.add(toSan(new Move(from, to, promo), color));
                                }
                            } else {
                                sanMoves.add(toSan(move, color));
                            }
                        }
                    }
                }
            }
        }
        return new ArrayList<>(sanMoves);
    }

    public Optional<String> validateMove(Move move, Color currentTurn) {
        if (move == null || move.from() == null || move.to() == null
                || !move.from().isValid() || !move.to().isValid()) {
            return Optional.of("Move coordinates are out of bounds.");
        }

        Position from = move.from();
        Position to = move.to();

        if (from.equals(to)) {
            return Optional.of("Source and destination squares cannot be the same.");
        }

        Piece piece = getPiece(from);
        if (piece == null) {
            return Optional.of("No piece at " + from.toNotation() + ".");
        }

        if (piece.getColor() != currentTurn) {
            return Optional.of("You can only move " + currentTurn.displayName() + " pieces.");
        }

        Piece target = getPiece(to);
        if (target != null && target.getColor() == currentTurn) {
            return Optional.of("Destination square is occupied by your own piece.");
        }

        if (isCastlingAttempt(move, piece)) {
            return validateCastling(move, piece, currentTurn);
        }

        if (!piece.isValidMove(from, to)) {
            return Optional.of("Illegal movement pattern for that piece.");
        }

        if (piece instanceof Pawn) {
            if (from.col() == to.col()) {
                if (target != null) {
                    return Optional.of("Pawns cannot capture straight ahead.");
                }
            } else if (target == null && !isEnPassantCapture(move, piece)) {
                return Optional.of("Pawns can only move diagonally when capturing.");
            }
        }

        if (!piece.canJump() && !isPathClear(from, to)) {
            return Optional.of("Path between " + from.toNotation() + " and " + to.toNotation() + " is blocked.");
        }

        if (leavesKingInCheck(move, currentTurn)) {
            return Optional.of("Move leaves your King in check.");
        }

        return Optional.empty();
    }

    public boolean isPathClear(Position from, Position to) {
        int stepRow = Integer.signum(to.row() - from.row());
        int stepCol = Integer.signum(to.col() - from.col());

        int currentRow = from.row() + stepRow;
        int currentCol = from.col() + stepCol;

        while (currentRow != to.row() || currentCol != to.col()) {
            if (board[currentRow][currentCol] != null) {
                return false;
            }
            currentRow += stepRow;
            currentCol += stepCol;
        }

        return true;
    }

    public boolean isSquareAttacked(Position target, Color byColor) {
        if (target == null || !target.isValid()) {
            return false;
        }

        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                Piece attacker = board[row][col];
                if (attacker == null || attacker.getColor() != byColor) {
                    continue;
                }
                Position pos = new Position(row, col);
                if (pos.equals(target)) {
                    continue;
                }

                if (attacker instanceof Pawn pawn) {
                    int diffRow = target.row() - pos.row();
                    int diffCol = Math.abs(target.col() - pos.col());
                    if (diffRow == pawn.getForwardDirection() && diffCol == 1) {
                        return true;
                    }
                } else if (attacker.isValidMove(pos, target)
                        && (attacker.canJump() || isPathClear(pos, target))) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean isInCheck(Color color) {
        Position kingPos = findKingPosition(color);
        if (kingPos == null) {
            return false;
        }
        return isSquareAttacked(kingPos, color.opposite());
    }

    public Position findKingPosition(Color color) {
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                Piece piece = board[row][col];
                if (piece instanceof King && piece.getColor() == color) {
                    return new Position(row, col);
                }
            }
        }
        return null;
    }

    private boolean isEnPassantCapture(Move move, Piece movingPiece) {
        if (!(movingPiece instanceof Pawn) || enPassantTarget == null || !move.to().equals(enPassantTarget)) {
            return false;
        }
        if (Math.abs(move.to().col() - move.from().col()) != 1 || getPiece(move.to()) != null) {
            return false;
        }
        Position capturedPawnPos = new Position(move.from().row(), move.to().col());
        Piece captured = getPiece(capturedPawnPos);
        return captured instanceof Pawn && captured.getColor() != movingPiece.getColor();
    }

    public boolean leavesKingInCheck(Move move, Color moverColor) {
        Piece movingPiece = getPiece(move.from());
        Piece capturedPiece = getPiece(move.to());
        boolean enPassant = isEnPassantCapture(move, movingPiece);
        Position enPassantCapturedPos = enPassant ? new Position(move.from().row(), move.to().col()) : null;
        Piece enPassantCapturedPiece = enPassant ? getPiece(enPassantCapturedPos) : null;

        board[move.to().row()][move.to().col()] = movingPiece;
        board[move.from().row()][move.from().col()] = null;
        if (enPassant) {
            board[enPassantCapturedPos.row()][enPassantCapturedPos.col()] = null;
        }
        try {
            return isInCheck(moverColor);
        } finally {
            board[move.from().row()][move.from().col()] = movingPiece;
            board[move.to().row()][move.to().col()] = capturedPiece;
            if (enPassant) {
                board[enPassantCapturedPos.row()][enPassantCapturedPos.col()] = enPassantCapturedPiece;
            }
        }
    }

    private boolean isCastlingAttempt(Move move, Piece piece) {
        return piece instanceof King
                && move.from().row() == move.to().row()
                && Math.abs(move.to().col() - move.from().col()) == 2;
    }

    private Optional<String> validateCastling(Move move, Piece king, Color currentTurn) {
        int homeRow = currentTurn == Color.WHITE ? 7 : 0;
        if (move.from().row() != homeRow || move.from().col() != 4 || king.hasMoved()) {
            return Optional.of("Cannot castle: King has already moved or is not on its starting square.");
        }

        boolean kingside = move.to().col() == 6;
        Position rookFrom = new Position(homeRow, kingside ? 7 : 0);
        int step = kingside ? 1 : -1;

        Piece rook = getPiece(rookFrom);
        if (!(rook instanceof Rook) || rook.getColor() != currentTurn || rook.hasMoved()) {
            return Optional.of("Cannot castle: Rook is missing or has already moved.");
        }

        if (!isPathClear(move.from(), rookFrom)) {
            return Optional.of("Cannot castle: squares between King and Rook must be empty.");
        }

        Color enemy = currentTurn.opposite();
        if (isSquareAttacked(move.from(), enemy)) {
            return Optional.of("Cannot castle while in check.");
        }
        if (isSquareAttacked(new Position(homeRow, move.from().col() + step), enemy)) {
            return Optional.of("Cannot castle through an attacked square.");
        }
        if (isSquareAttacked(move.to(), enemy)) {
            return Optional.of("Cannot castle into check.");
        }

        return Optional.empty();
    }

    public boolean isPromotionMove(Move move, Color currentTurn) {
        if (move == null || move.from() == null || move.to() == null
                || !move.from().isValid() || !move.to().isValid()) {
            return false;
        }
        Piece piece = getPiece(move.from());
        return piece instanceof Pawn pawn
                && pawn.getColor() == currentTurn
                && move.to().row() == pawn.getPromotionRow();
    }

    public Optional<String> makeMove(Move move, Color currentTurn) {
        Optional<String> error = validateMove(move, currentTurn);
        if (error.isPresent()) {
            return error;
        }

        Piece piece = getPiece(move.from());
        boolean enPassant = isEnPassantCapture(move, piece);
        boolean castling = isCastlingAttempt(move, piece);
        String baseSan = toSan(move, currentTurn);

        Piece captured = enPassant
                ? getPiece(new Position(move.from().row(), move.to().col()))
                : getPiece(move.to());
        if (captured != null) {
            if (currentTurn == Color.WHITE) {
                capturedByWhite.add(captured);
            } else {
                capturedByBlack.add(captured);
            }
        }

        board[move.to().row()][move.to().col()] = piece;
        board[move.from().row()][move.from().col()] = null;
        piece.markMoved();

        if (enPassant) {
            board[move.from().row()][move.to().col()] = null;
        }

        if (castling) {
            int homeRow = move.from().row();
            boolean kingside = move.to().col() == 6;
            int rookFromCol = kingside ? 7 : 0;
            int rookToCol = kingside ? 5 : 3;
            Piece rook = board[homeRow][rookFromCol];
            board[homeRow][rookToCol] = rook;
            board[homeRow][rookFromCol] = null;
            rook.markMoved();
        }

        if (piece instanceof Pawn pawn && move.to().row() == pawn.getPromotionRow()) {
            board[move.to().row()][move.to().col()] = createPromotedPiece(currentTurn, move.promotion());
        }

        if (piece instanceof Pawn && Math.abs(move.to().row() - move.from().row()) == 2) {
            enPassantTarget = new Position((move.from().row() + move.to().row()) / 2, move.from().col());
        } else {
            enPassantTarget = null;
        }

        lastMove = move;

        Color opponent = currentTurn.opposite();
        String suffix = "";
        if (isCheckmate(opponent)) {
            suffix = "#";
        } else if (isInCheck(opponent)) {
            suffix = "+";
        }
        moveHistory.add(baseSan + suffix);

        return Optional.empty();
    }

    private Piece createPromotedPiece(Color color, Character promotionCode) {
        char code = promotionCode == null ? 'q' : Character.toLowerCase(promotionCode);
        return switch (code) {
            case 'r' -> new Rook(color);
            case 'b' -> new Bishop(color);
            case 'n' -> new Knight(color);
            default -> new Queen(color);
        };
    }

    public MoveUndo makeMoveFast(Move move, Color currentTurn) {
        Piece movedPiece = getPiece(move.from());
        boolean movedPieceHadMoved = movedPiece != null && movedPiece.hasMoved();
        boolean enPassant = isEnPassantCapture(move, movedPiece);
        Piece capturedPiece = enPassant
                ? getPiece(move.from().row(), move.to().col())
                : getPiece(move.to());
        Position capturedSquare = enPassant
                ? new Position(move.from().row(), move.to().col())
                : move.to();

        Piece castledRook = null;
        boolean castledRookHadMoved = false;
        Position rookFrom = null;
        Position rookTo = null;
        boolean castling = isCastlingAttempt(move, movedPiece);
        if (castling) {
            int homeRow = move.from().row();
            boolean kingside = move.to().col() == 6;
            rookFrom = new Position(homeRow, kingside ? 7 : 0);
            rookTo = new Position(homeRow, kingside ? 5 : 3);
            castledRook = getPiece(rookFrom);
            castledRookHadMoved = castledRook != null && castledRook.hasMoved();
        }

        Position previousEnPassantTarget = enPassantTarget;
        Move previousLastMove = lastMove;

        board[move.to().row()][move.to().col()] = movedPiece;
        board[move.from().row()][move.from().col()] = null;
        if (movedPiece != null) {
            movedPiece.markMoved();
        }
        if (enPassant) {
            board[capturedSquare.row()][capturedSquare.col()] = null;
        }
        if (castling && castledRook != null) {
            board[rookTo.row()][rookTo.col()] = castledRook;
            board[rookFrom.row()][rookFrom.col()] = null;
            castledRook.markMoved();
        }
        if (movedPiece instanceof Pawn pawn && move.to().row() == pawn.getPromotionRow()) {
            board[move.to().row()][move.to().col()] = createPromotedPiece(currentTurn, move.promotion());
        }
        if (movedPiece instanceof Pawn && Math.abs(move.to().row() - move.from().row()) == 2) {
            enPassantTarget = new Position((move.from().row() + move.to().row()) / 2, move.from().col());
        } else {
            enPassantTarget = null;
        }
        lastMove = move;

        return new MoveUndo(
                move,
                movedPiece,
                movedPieceHadMoved,
                capturedPiece,
                capturedSquare,
                castledRook,
                castledRookHadMoved,
                rookFrom,
                rookTo,
                previousEnPassantTarget,
                previousLastMove);
    }

    public void unmakeMove(MoveUndo undo) {
        Move move = undo.move();
        board[move.from().row()][move.from().col()] = undo.movedPiece();

        boolean enPassant = undo.capturedSquare() != null
                && !undo.capturedSquare().equals(move.to());
        if (enPassant) {
            board[move.to().row()][move.to().col()] = null;
            board[undo.capturedSquare().row()][undo.capturedSquare().col()] = undo.capturedPiece();
        } else {
            board[move.to().row()][move.to().col()] = undo.capturedPiece();
        }
        if (undo.movedPiece() != null) {
            undo.movedPiece().setHasMoved(undo.movedPieceHadMoved());
        }
        if (undo.castledRook() != null) {
            board[undo.rookFrom().row()][undo.rookFrom().col()] = undo.castledRook();
            board[undo.rookTo().row()][undo.rookTo().col()] = null;
            undo.castledRook().setHasMoved(undo.castledRookHadMoved());
        }
        enPassantTarget = undo.previousEnPassantTarget();
        lastMove = undo.previousLastMove();
    }

    public boolean hasAnyLegalMove(Color color) {
        for (int fromRow = 0; fromRow < 8; fromRow++) {
            for (int fromCol = 0; fromCol < 8; fromCol++) {
                Piece piece = board[fromRow][fromCol];
                if (piece == null || piece.getColor() != color) {
                    continue;
                }
                Position from = new Position(fromRow, fromCol);
                for (int toRow = 0; toRow < 8; toRow++) {
                    for (int toCol = 0; toCol < 8; toCol++) {
                        Position to = new Position(toRow, toCol);
                        if (validateMove(new Move(from, to), color).isEmpty()) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    public boolean isCheckmate(Color color) {
        return isInCheck(color) && !hasAnyLegalMove(color);
    }

    public boolean isStalemate(Color color) {
        return !isInCheck(color) && !hasAnyLegalMove(color);
    }

    public GameStatus getGameStatus(Color color) {
        if (isCheckmate(color)) {
            return GameStatus.CHECKMATE;
        }
        if (isStalemate(color)) {
            return GameStatus.STALEMATE;
        }
        if (isInCheck(color)) {
            return GameStatus.CHECK;
        }
        return GameStatus.ONGOING;
    }
}
