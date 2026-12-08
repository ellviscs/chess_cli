package chess;

import chess.model.Color;
import chess.model.GameStatus;
import chess.model.Move;
import chess.model.MoveUndo;
import chess.model.PieceType;
import chess.model.Position;
import chess.notation.FenCodec;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class EngineFoundationTest {

    @Test
    void testPerftInitialPosition() {
        Board board = new Board();
        assertEquals(20L, perftMakeUnmake(board, Color.WHITE, 1));
        assertEquals(400L, perftMakeUnmake(board, Color.WHITE, 2));
        assertEquals(8902L, perftMakeUnmake(board, Color.WHITE, 3));

        // Also verify copyForSearch produces identical node counts without mutating root
        assertEquals(400L, perftCopy(board, Color.WHITE, 2));
        assertEquals(FenCodec.INITIAL_FEN, board.toFen(Color.WHITE));
    }

    @Test
    void testPerftKiwipetePosition() {
        String kiwipete = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1";
        FenCodec.FenPosition pos = Board.fromFen(kiwipete);

        assertEquals(48L, perftMakeUnmake(pos.board(), pos.sideToMove(), 1));
        assertEquals(2039L, perftMakeUnmake(pos.board(), pos.sideToMove(), 2));
        assertEquals(kiwipete, pos.board().toFen(pos.sideToMove()));
    }

    @Test
    void testPerftEnPassantAndPromotionEdgeCases() {
        String pos3 = "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1";
        FenCodec.FenPosition parsed = Board.fromFen(pos3);

        assertEquals(14L, perftMakeUnmake(parsed.board(), parsed.sideToMove(), 1));
        assertEquals(191L, perftMakeUnmake(parsed.board(), parsed.sideToMove(), 2));
        assertEquals(2812L, perftMakeUnmake(parsed.board(), parsed.sideToMove(), 3));
        assertEquals(pos3, parsed.board().toFen(parsed.sideToMove()));
    }

    @Test
    void testBoardCopyIsolation() {
        Board original = new Board();
        assertTrue(original.makeMove(Move.parse("e2e4").orElseThrow(), Color.WHITE).isEmpty());
        assertTrue(original.makeMove(Move.parse("e7e5").orElseThrow(), Color.BLACK).isEmpty());
        assertTrue(original.makeMove(Move.parse("g1f3").orElseThrow(), Color.WHITE).isEmpty());

        String originalFenBefore = original.toFen(Color.BLACK);
        Move originalLastMove = original.getLastMove();
        int originalHistorySize = original.getMoveHistory().size();

        Board copy = original.copy();
        assertEquals(originalFenBefore, copy.toFen(Color.BLACK));
        assertEquals(originalLastMove, copy.getLastMove());
        assertEquals(originalHistorySize, copy.getMoveHistory().size());

        // Mutate the copy extensively
        assertTrue(copy.makeMove(Move.parse("b8c6").orElseThrow(), Color.BLACK).isEmpty());
        assertTrue(copy.makeMove(Move.parse("f1b5").orElseThrow(), Color.WHITE).isEmpty());
        assertTrue(copy.makeMove(Move.parse("a7a6").orElseThrow(), Color.BLACK).isEmpty());
        assertTrue(copy.makeMove(Move.parse("b5c6").orElseThrow(), Color.WHITE).isEmpty());

        assertEquals(originalFenBefore, original.toFen(Color.BLACK));
        assertEquals(originalLastMove, original.getLastMove());
        assertEquals(originalHistorySize, original.getMoveHistory().size());
        assertEquals(0, original.getCapturedPieces(Color.WHITE).size());
        assertNotNull(original.getPiece(Position.fromNotation("c6").orElseThrow()) == null
                ? original.getPiece(Position.fromNotation("f3").orElseThrow())
                : null);
    }

    @Test
    void testMakeMoveFastAndUnmakeMoveRestoresExactState() {
        // 1. Quiet double pawn push + en passant target restoration
        Board board = new Board();
        String startFen = board.toFen(Color.WHITE);
        Move e2e4 = Move.parse("e2e4").orElseThrow();
        MoveUndo undo1 = board.makeMoveFast(e2e4, Color.WHITE);
        assertEquals(Position.fromNotation("e3").orElseThrow(), board.getEnPassantTarget());
        assertEquals(e2e4, board.getLastMove());
        assertTrue(board.getPiece(Position.fromNotation("e4").orElseThrow()).hasMoved());
        board.unmakeMove(undo1);
        assertEquals(startFen, board.toFen(Color.WHITE));
        assertNull(board.getEnPassantTarget());
        assertNull(board.getLastMove());
        assertFalse(board.getPiece(Position.fromNotation("e2").orElseThrow()).hasMoved());

        // 2. En passant capture
        Board epBoard = Board.fromFen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1").board();
        String epFen = epBoard.toFen(Color.WHITE);
        Move epMove = Move.parse("e5d6").orElseThrow();
        MoveUndo epUndo = epBoard.makeMoveFast(epMove, Color.WHITE);
        assertNull(epBoard.getPiece(Position.fromNotation("d5").orElseThrow()));
        assertEquals("P", epBoard.getPiece(Position.fromNotation("d6").orElseThrow()).getTypeCode());
        epBoard.unmakeMove(epUndo);
        assertEquals(epFen, epBoard.toFen(Color.WHITE));
        assertEquals("p", epBoard.getPiece(Position.fromNotation("d5").orElseThrow()).getTypeCode());

        // 3. Kingside & Queenside castling
        Board castleBoard = Board.fromFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1").board();
        String castleFen = castleBoard.toFen(Color.WHITE);
        MoveUndo kCastleUndo = castleBoard.makeMoveFast(Move.parse("e1g1").orElseThrow(), Color.WHITE);
        assertEquals(12, castleBoard.getCastlingRightsMask());
        assertEquals("R", castleBoard.getPiece(Position.fromNotation("f1").orElseThrow()).getTypeCode());
        castleBoard.unmakeMove(kCastleUndo);
        assertEquals(castleFen, castleBoard.toFen(Color.WHITE));
        assertEquals(15, castleBoard.getCastlingRightsMask());

        MoveUndo qCastleUndo = castleBoard.makeMoveFast(Move.parse("e1c1").orElseThrow(), Color.WHITE);
        assertEquals(12, castleBoard.getCastlingRightsMask());
        assertEquals("R", castleBoard.getPiece(Position.fromNotation("d1").orElseThrow()).getTypeCode());
        castleBoard.unmakeMove(qCastleUndo);
        assertEquals(castleFen, castleBoard.toFen(Color.WHITE));
        assertEquals(15, castleBoard.getCastlingRightsMask());

        // 4. Capture + Promotion
        Board promoBoard = Board.fromFen("3qk3/4P3/8/8/8/8/8/4K3 w - - 0 1").board();
        String promoFen = promoBoard.toFen(Color.WHITE);
        Move promoCap = Move.parse("e7d8n").orElseThrow();
        MoveUndo promoUndo = promoBoard.makeMoveFast(promoCap, Color.WHITE);
        assertEquals("N", promoBoard.getPiece(Position.fromNotation("d8").orElseThrow()).getTypeCode());
        assertNull(promoBoard.getPiece(Position.fromNotation("e7").orElseThrow()));
        promoBoard.unmakeMove(promoUndo);
        assertEquals(promoFen, promoBoard.toFen(Color.WHITE));
        assertEquals("P", promoBoard.getPiece(Position.fromNotation("e7").orElseThrow()).getTypeCode());
        assertEquals("q", promoBoard.getPiece(Position.fromNotation("d8").orElseThrow()).getTypeCode());
    }

    @Test
    void testGetCaptureAndCheckMoves() {
        // Position with normal capture, en passant, promotion, quiet check, and castling check
        Board board = Board.fromFen("4k2r/2P5/8/3pP3/8/8/1q6/R3K2R w KQ d6 0 1").board();
        String fenBefore = board.toFen(Color.WHITE);

        List<Move> forcing = board.getCaptureAndCheckMoves(Color.WHITE);
        Set<String> uciMoves = new HashSet<>();
        for (Move move : forcing) {
            uciMoves.add(move.toUci());
        }

        assertTrue(uciMoves.contains("e5d6"), "En passant capture should be included");
        assertFalse(uciMoves.contains("a1b1"), "Quiet non-check a1b1 should be excluded");
        assertTrue(uciMoves.contains("c7c8q"));
        assertTrue(uciMoves.contains("c7c8r"));
        assertTrue(uciMoves.contains("c7c8b"));
        assertTrue(uciMoves.contains("c7c8n"));
        assertEquals(fenBefore, board.toFen(Color.WHITE));

        Board checkBoard = Board.fromFen("3k4/8/8/8/8/8/8/R3K2R w Q - 0 1").board();
        List<Move> checkForcing = checkBoard.getCaptureAndCheckMoves(Color.WHITE);
        Set<String> checkUci = new HashSet<>();
        for (Move m : checkForcing) {
            checkUci.add(m.toUci());
        }
        assertTrue(checkUci.contains("e1c1"), "Queenside castling delivering check on d-file should be included");
        assertTrue(checkUci.contains("a1d1"), "Quiet rook check a1d1 should be included");
        assertFalse(checkUci.contains("e1e2"), "Quiet non-checking king move should be excluded");
    }

    @Test
    void testCastlingRightsMaskTransitions() {
        Board board = new Board();
        assertEquals(15, board.getCastlingRightsMask());

        // Move White kingside rook -> loses bit 0 (1), mask becomes 14
        board.makeMoveFast(Move.parse("h1g1").orElseThrow(), Color.WHITE);
        assertEquals(14, board.getCastlingRightsMask());

        // Move White queenside rook -> loses bit 1 (2), mask becomes 12
        board.makeMoveFast(Move.parse("a1b1").orElseThrow(), Color.WHITE);
        assertEquals(12, board.getCastlingRightsMask());

        // Move Black kingside rook -> loses bit 2 (4), mask becomes 8
        board.makeMoveFast(Move.parse("h8g8").orElseThrow(), Color.BLACK);
        assertEquals(8, board.getCastlingRightsMask());

        // Move Black king -> loses remaining bit 3 (8), mask becomes 0
        board.makeMoveFast(Move.parse("e8d8").orElseThrow(), Color.BLACK);
        assertEquals(0, board.getCastlingRightsMask());
    }

    @Test
    void testPositionPieceTypeAndGameStatus() {
        Set<Integer> squareIndices = new HashSet<>();
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                Position p = Position.of(row, col);
                assertSame(p, Position.of(row, col));
                int idx = p.toSquareIndex();
                assertTrue(squareIndices.add(idx));
                assertEquals(p, Position.fromSquareIndex(idx));
            }
        }
        assertEquals(64, squareIndices.size());

        Set<Integer> zobristIndices = new HashSet<>();
        for (PieceType type : PieceType.values()) {
            assertTrue(zobristIndices.add(type.zobristIndex(Color.WHITE)));
            assertTrue(zobristIndices.add(type.zobristIndex(Color.BLACK)));
        }
        assertEquals(12, zobristIndices.size());

        Board initial = new Board();
        assertEquals(GameStatus.ONGOING, initial.getGameStatus(Color.WHITE));

        Board checkPos = Board.fromFen("4k3/8/8/8/8/8/4R3/4K3 b - - 0 1").board();
        assertEquals(GameStatus.CHECK, checkPos.getGameStatus(Color.BLACK));

        Board matePos = Board.fromFen("7k/6Q1/6K1/8/8/8/8/8 b - - 0 1").board();
        assertEquals(GameStatus.CHECKMATE, matePos.getGameStatus(Color.BLACK));

        Board stalematePos = Board.fromFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1").board();
        assertEquals(GameStatus.STALEMATE, stalematePos.getGameStatus(Color.BLACK));
    }

    @Test
    void testMovePromotionAndUciHelpers() {
        Move quiet = Move.parse("e2e4").orElseThrow();
        assertFalse(quiet.isPromotion());
        assertEquals("e2e4", quiet.toUci());

        Move promo = new Move(Position.fromNotation("e7").orElseThrow(), Position.fromNotation("e8").orElseThrow(), 'Q');
        assertTrue(promo.isPromotion());
        assertEquals("e7e8q", promo.toUci());
    }

    private static long perftMakeUnmake(Board board, Color turn, int depth) {
        if (depth == 0) {
            return 1L;
        }
        List<Move> moves = board.getLegalMoves(turn);
        if (depth == 1) {
            return moves.size();
        }
        long nodes = 0;
        Color next = turn.opposite();
        for (Move move : moves) {
            MoveUndo undo = board.makeMoveFast(move, turn);
            nodes += perftMakeUnmake(board, next, depth - 1);
            board.unmakeMove(undo);
        }
        return nodes;
    }

    private static long perftCopy(Board board, Color turn, int depth) {
        if (depth == 0) {
            return 1L;
        }
        List<Move> moves = board.getLegalMoves(turn);
        if (depth == 1) {
            return moves.size();
        }
        long nodes = 0;
        Color next = turn.opposite();
        for (Move move : moves) {
            Board child = board.copyForSearch();
            child.makeMoveFast(move, turn);
            nodes += perftCopy(child, next, depth - 1);
        }
        return nodes;
    }
}
