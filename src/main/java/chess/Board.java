package chess;

import chess.model.Color;
import chess.model.GameStatus;
import chess.model.Move;
import chess.model.MoveUndo;
import chess.model.PieceType;
import chess.model.Position;
import chess.notation.FenCodec;
import chess.notation.SanNotation;
import chess.pieces.Bishop;
import chess.pieces.King;
import chess.pieces.Knight;
import chess.pieces.Pawn;
import chess.pieces.Piece;
import chess.pieces.Queen;
import chess.pieces.Rook;
import chess.rules.AttackDetector;
import chess.rules.MoveGenerator;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Core chess board state and rule facade supporting interactive CLI play,
 * FEN/SAN notation, fast legal move generation, deep copying, and make/unmake search.
 */
public class Board {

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

    private Board(boolean initialize) {
        if (initialize) {
            resetBoard();
        }
    }

    public Position getEnPassantTarget() {
        return enPassantTarget;
    }

    public void setEnPassantTarget(Position enPassantTarget) {
        this.enPassantTarget = enPassantTarget;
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

    /**
     * Full deep copy including captured piece lists and SAN move history.
     */
    public Board copy() {
        Board clone = copyForSearch();
        for (Piece p : capturedByWhite) {
            clone.capturedByWhite.add(p.copy());
        }
        for (Piece p : capturedByBlack) {
            clone.capturedByBlack.add(p.copy());
        }
        clone.moveHistory.addAll(moveHistory);
        return clone;
    }

    /**
     * Lightweight deep copy of board squares, en passant state, and last move for tree search.
     */
    public Board copyForSearch() {
        Board clone = new Board(false);
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                Piece piece = board[row][col];
                if (piece != null) {
                    clone.board[row][col] = piece.copy();
                }
            }
        }
        clone.enPassantTarget = enPassantTarget;
        clone.lastMove = lastMove;
        return clone;
    }

    public boolean canCastleKingside(Color color) {
        return canCastle(color, 7);
    }

    public boolean canCastleQueenside(Color color) {
        return canCastle(color, 0);
    }

    private boolean canCastle(Color color, int rookCol) {
        int homeRow = color == Color.WHITE ? 7 : 0;
        Piece king = board[homeRow][4];
        if (king == null || king.getColor() != color || king.getType() != PieceType.KING || king.hasMoved()) {
            return false;
        }
        Piece rook = board[homeRow][rookCol];
        return rook != null && rook.getColor() == color && rook.getType() == PieceType.ROOK && !rook.hasMoved();
    }

    /**
     * 4-bit castling rights mask for Zobrist hashing:
     * bit 0 = White kingside (1), bit 1 = White queenside (2),
     * bit 2 = Black kingside (4), bit 3 = Black queenside (8).
     */
    public int getCastlingRightsMask() {
        int mask = 0;
        if (canCastleKingside(Color.WHITE)) {
            mask |= 1;
        }
        if (canCastleQueenside(Color.WHITE)) {
            mask |= 2;
        }
        if (canCastleKingside(Color.BLACK)) {
            mask |= 4;
        }
        if (canCastleQueenside(Color.BLACK)) {
            mask |= 8;
        }
        return mask;
    }

    public boolean isEnPassantMove(Move move) {
        if (move == null || move.from() == null || move.to() == null) {
            return false;
        }
        Piece piece = getPiece(move.from());
        return isEnPassantCapture(move, piece);
    }

    public boolean isCastlingMove(Move move) {
        if (move == null || move.from() == null || move.to() == null) {
            return false;
        }
        Piece piece = getPiece(move.from());
        return isCastlingAttempt(move, piece);
    }

    public boolean isCaptureMove(Move move) {
        if (move == null || move.from() == null || move.to() == null) {
            return false;
        }
        Piece piece = getPiece(move.from());
        if (piece == null) {
            return false;
        }
        Piece target = getPiece(move.to());
        if (target != null && target.getColor() != piece.getColor()) {
            return true;
        }
        return isEnPassantCapture(move, piece);
    }

    public MoveResolution resolveMove(String rawInput, Color currentTurn) {
        return SanNotation.resolveMove(this, rawInput, currentTurn);
    }

    public String toSan(Move move, Color moverColor) {
        return SanNotation.toSan(this, move, moverColor);
    }

    public List<String> getLegalSanMoves(Color color) {
        return SanNotation.getLegalSanMoves(this, color);
    }

    public List<Move> getLegalMoves(Color color) {
        return MoveGenerator.generateLegalMoves(this, color);
    }

    public List<Move> getCaptureAndCheckMoves(Color color) {
        return MoveGenerator.generateCaptureAndCheckMoves(this, color);
    }

    public String toFen(Color sideToMove) {
        return FenCodec.toFen(this, sideToMove);
    }

    public static FenCodec.FenPosition fromFen(String fen) {
        return FenCodec.parse(fen);
    }

    public boolean isLegalMove(Move move, Color currentTurn) {
        if (move == null || move.from() == null || move.to() == null
                || !move.from().isValid() || !move.to().isValid()) {
            return false;
        }
        Position from = move.from();
        Position to = move.to();
        if (from.equals(to)) {
            return false;
        }
        Piece piece = getPiece(from);
        if (piece == null || piece.getColor() != currentTurn) {
            return false;
        }
        Piece target = getPiece(to);
        if (target != null && target.getColor() == currentTurn) {
            return false;
        }
        if (isCastlingAttempt(move, piece)) {
            return validateCastling(move, piece, currentTurn).isEmpty();
        }
        if (!piece.isValidMove(from, to)) {
            return false;
        }
        if (piece instanceof Pawn) {
            if (from.col() == to.col()) {
                if (target != null) {
                    return false;
                }
            } else if (target == null && !isEnPassantCapture(move, piece)) {
                return false;
            }
        }
        if (!piece.canJump() && !isPathClear(from, to)) {
            return false;
        }
        return !leavesKingInCheck(move, currentTurn);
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
        return AttackDetector.isPathClear(this, from, to);
    }

    public boolean isSquareAttacked(Position target, Color byColor) {
        return AttackDetector.isSquareAttacked(this, target, byColor);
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
                if (piece != null && piece.getColor() == color && piece.getType() == PieceType.KING) {
                    return Position.of(row, col);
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
        Piece captured = getPiece(move.from().row(), move.to().col());
        return captured instanceof Pawn && captured.getColor() != movingPiece.getColor();
    }

    public boolean leavesKingInCheck(Move move, Color moverColor) {
        Piece movingPiece = getPiece(move.from());
        Piece capturedPiece = getPiece(move.to());
        boolean enPassant = isEnPassantCapture(move, movingPiece);
        int epRow = move.from().row();
        int epCol = move.to().col();
        Piece enPassantCapturedPiece = enPassant ? board[epRow][epCol] : null;

        board[move.to().row()][move.to().col()] = movingPiece;
        board[move.from().row()][move.from().col()] = null;
        if (enPassant) {
            board[epRow][epCol] = null;
        }
        try {
            return isInCheck(moverColor);
        } finally {
            board[move.from().row()][move.from().col()] = movingPiece;
            board[move.to().row()][move.to().col()] = capturedPiece;
            if (enPassant) {
                board[epRow][epCol] = enPassantCapturedPiece;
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
        Position rookFrom = Position.of(homeRow, kingside ? 7 : 0);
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
        if (isSquareAttacked(Position.of(homeRow, move.from().col() + step), enemy)) {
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
                ? getPiece(move.from().row(), move.to().col())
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
            enPassantTarget = Position.of((move.from().row() + move.to().row()) / 2, move.from().col());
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

    /**
     * Applies a pre-validated legal move in-place without SAN formatting or history bookkeeping.
     * Must be paired with {@link #unmakeMove(MoveUndo)} during tree search.
     */
    public MoveUndo makeMoveFast(Move move, Color currentTurn) {
        Position from = move.from();
        Position to = move.to();
        Piece movedPiece = board[from.row()][from.col()];
        boolean movedPieceHadMoved = movedPiece.hasMoved();

        boolean enPassant = isEnPassantCapture(move, movedPiece);
        boolean castling = isCastlingAttempt(move, movedPiece);

        Position capturedSquare = enPassant ? Position.of(from.row(), to.col()) : to;
        Piece capturedPiece = board[capturedSquare.row()][capturedSquare.col()];

        Position prevEp = enPassantTarget;
        Move prevLastMove = lastMove;

        board[to.row()][to.col()] = movedPiece;
        board[from.row()][from.col()] = null;
        movedPiece.markMoved();

        if (enPassant) {
            board[capturedSquare.row()][capturedSquare.col()] = null;
        }

        Piece castledRook = null;
        boolean castledRookHadMoved = false;
        Position rookFrom = null;
        Position rookTo = null;
        if (castling) {
            int homeRow = from.row();
            boolean kingside = to.col() == 6;
            int rookFromCol = kingside ? 7 : 0;
            int rookToCol = kingside ? 5 : 3;
            rookFrom = Position.of(homeRow, rookFromCol);
            rookTo = Position.of(homeRow, rookToCol);
            castledRook = board[homeRow][rookFromCol];
            castledRookHadMoved = castledRook.hasMoved();
            board[homeRow][rookToCol] = castledRook;
            board[homeRow][rookFromCol] = null;
            castledRook.markMoved();
        }

        if (movedPiece instanceof Pawn pawn && to.row() == pawn.getPromotionRow()) {
            board[to.row()][to.col()] = createPromotedPiece(currentTurn, move.promotion());
        }

        if (movedPiece instanceof Pawn && Math.abs(to.row() - from.row()) == 2) {
            enPassantTarget = Position.of((from.row() + to.row()) / 2, from.col());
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
                prevEp,
                prevLastMove);
    }

    /**
     * Reverts a move previously applied by {@link #makeMoveFast(Move, Color)}.
     */
    public void unmakeMove(MoveUndo undo) {
        Move move = undo.move();
        Position from = move.from();
        Position to = move.to();

        board[from.row()][from.col()] = undo.movedPiece();
        board[to.row()][to.col()] = null;
        undo.movedPiece().setHasMoved(undo.movedPieceHadMoved());

        if (undo.capturedPiece() != null) {
            Position capSq = undo.capturedSquare();
            board[capSq.row()][capSq.col()] = undo.capturedPiece();
        }

        if (undo.castledRook() != null) {
            Position rookFrom = undo.rookFrom();
            Position rookTo = undo.rookTo();
            board[rookFrom.row()][rookFrom.col()] = undo.castledRook();
            board[rookTo.row()][rookTo.col()] = null;
            undo.castledRook().setHasMoved(undo.castledRookHadMoved());
        }

        this.enPassantTarget = undo.previousEnPassantTarget();
        this.lastMove = undo.previousLastMove();
    }

    private Piece createPromotedPiece(Color color, Character promotionCode) {
        char code = promotionCode == null ? 'q' : Character.toLowerCase(promotionCode);
        Piece promoted = switch (code) {
            case 'r' -> new Rook(color);
            case 'b' -> new Bishop(color);
            case 'n' -> new Knight(color);
            default -> new Queen(color);
        };
        promoted.markMoved();
        return promoted;
    }

    public boolean hasAnyLegalMove(Color color) {
        return MoveGenerator.hasAnyLegalMove(this, color);
    }

    public boolean isCheckmate(Color color) {
        return isInCheck(color) && !hasAnyLegalMove(color);
    }

    public boolean isStalemate(Color color) {
        return !isInCheck(color) && !hasAnyLegalMove(color);
    }

    public GameStatus getGameStatus(Color sideToMove) {
        boolean inCheck = isInCheck(sideToMove);
        if (!hasAnyLegalMove(sideToMove)) {
            return inCheck ? GameStatus.CHECKMATE : GameStatus.STALEMATE;
        }
        return inCheck ? GameStatus.CHECK : GameStatus.ONGOING;
    }
}
