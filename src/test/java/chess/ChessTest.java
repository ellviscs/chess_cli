package chess;

import chess.model.Color;
import chess.model.Move;
import chess.model.Position;
import chess.pieces.*;
import chess.ui.BoardRenderer;
import chess.ui.PieceArt;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

public class ChessTest {

    @Test
    void testInitialBoardSetup() {
        Board board = new Board();
        assertEquals("K", board.getPiece(pos("e1")).getTypeCode());
        assertEquals("Q", board.getPiece(pos("d1")).getTypeCode());
        assertEquals("k", board.getPiece(pos("e8")).getTypeCode());
        assertEquals("q", board.getPiece(pos("d8")).getTypeCode());
        assertEquals("P", board.getPiece(pos("e2")).getTypeCode());
        assertEquals("p", board.getPiece(pos("e7")).getTypeCode());

        assertEquals("\u2654", board.getPiece(pos("e1")).getSymbol());
        assertEquals("\u2655", board.getPiece(pos("d1")).getSymbol());
        assertEquals("\u2656", board.getPiece(pos("a1")).getSymbol());
        assertEquals("\u2657", board.getPiece(pos("c1")).getSymbol());
        assertEquals("\u2658", board.getPiece(pos("b1")).getSymbol());
        assertEquals("\u2659", board.getPiece(pos("e2")).getSymbol());

        assertEquals("\u265A", board.getPiece(pos("e8")).getSymbol());
        assertEquals("\u265B", board.getPiece(pos("d8")).getSymbol());
        assertEquals("\u265C", board.getPiece(pos("a8")).getSymbol());
        assertEquals("\u265D", board.getPiece(pos("c8")).getSymbol());
        assertEquals("\u265E", board.getPiece(pos("b8")).getSymbol());
        assertEquals("\u265F\uFE0E", board.getPiece(pos("e7")).getSymbol());

        assertNull(board.getPiece(pos("e4")), "e4 should initially be empty");
    }

    @Test
    void testMoveAndPositionParsing() {
        assertTrue(Position.fromNotation("a1").isPresent());
        assertTrue(Position.fromNotation("H8").isPresent());
        assertTrue(Position.fromNotation("i1").isEmpty());
        assertTrue(Position.fromNotation("a9").isEmpty());
        assertTrue(Position.fromNotation("a").isEmpty());

        Optional<Move> standard = Move.parse("  E2 e4 ");
        assertTrue(standard.isPresent());
        assertEquals(pos("e2"), standard.get().from());
        assertEquals(pos("e4"), standard.get().to());
        assertNull(standard.get().promotion());

        Optional<Move> promo = Move.parse("e7e8N");
        assertTrue(promo.isPresent());
        assertEquals(Character.valueOf('n'), promo.get().promotion());

        String[] invalidInputs = {null, "", "e2", "e2e9", "z1a1", "1234", "e2e45", "e7e8k"};
        for (String bad : invalidInputs) {
            assertTrue(Move.parse(bad).isEmpty(), "Invalid input should return empty: " + bad);
        }
    }

    @Test
    void testTurnOwnershipAndBounds() {
        Board board = new Board();
        assertTrue(board.makeMove(move("e7e5"), Color.WHITE).isPresent());
        assertTrue(board.makeMove(move("e2e4"), Color.WHITE).isEmpty());
        assertTrue(board.makeMove(move("d2d4"), Color.BLACK).isPresent());

        Move outOfBounds = new Move(new Position(-1, 0), new Position(0, 0));
        assertTrue(board.validateMove(outOfBounds, Color.WHITE).isPresent());
    }

    @Test
    void testKingMovement() {
        Board board = new Board();
        board.clearBoard();
        board.setPiece(pos("e4"), new King(Color.WHITE));
        board.setPiece(pos("h8"), new King(Color.BLACK));

        assertTrue(board.validateMove(move("e4e4"), Color.WHITE).isPresent());
        assertTrue(board.validateMove(move("e4e6"), Color.WHITE).isPresent());
        assertTrue(board.validateMove(move("e4g6"), Color.WHITE).isPresent());
        assertTrue(board.validateMove(move("e4e5"), Color.WHITE).isEmpty());
        assertTrue(board.validateMove(move("e4f5"), Color.WHITE).isEmpty());
    }

    @Test
    void testPawnMovementAndPromotion() {
        Board board = new Board();
        board.clearBoard();
        board.setPiece(pos("e1"), new King(Color.WHITE));
        board.setPiece(pos("h8"), new King(Color.BLACK));
        board.setPiece(pos("e2"), new Pawn(Color.WHITE));
        board.setPiece(pos("d3"), new Pawn(Color.BLACK));
        board.setPiece(pos("e4"), new Pawn(Color.BLACK));

        assertTrue(board.validateMove(move("e2e4"), Color.WHITE).isPresent());

        board.setPiece(pos("e3"), new Pawn(Color.BLACK));
        assertTrue(board.validateMove(move("e2e3"), Color.WHITE).isPresent());
        assertTrue(board.validateMove(move("e2e4"), Color.WHITE).isPresent());

        assertTrue(board.validateMove(move("e2d3"), Color.WHITE).isEmpty());
        assertTrue(board.validateMove(move("e2f3"), Color.WHITE).isPresent());

        board.setPiece(pos("e5"), new Pawn(Color.WHITE));
        board.setPiece(pos("d4"), new Pawn(Color.BLACK));
        board.setPiece(pos("d7"), new Pawn(Color.BLACK));
        assertTrue(board.validateMove(move("e5d4"), Color.WHITE).isPresent());
        assertTrue(board.validateMove(move("e5d7"), Color.WHITE).isPresent());

        assertTrue(board.makeMove(move("e5e6"), Color.WHITE).isEmpty());
        board.clearBoard();
        board.setPiece(pos("e1"), new King(Color.WHITE));
        board.setPiece(pos("h8"), new King(Color.BLACK));
        board.setPiece(pos("e3"), new Pawn(Color.WHITE));
        assertTrue(board.validateMove(move("e3e5"), Color.WHITE).isPresent());

        board.clearBoard();
        board.setPiece(pos("g1"), new King(Color.WHITE));
        board.setPiece(pos("h6"), new King(Color.BLACK));
        board.setPiece(pos("e7"), new Pawn(Color.WHITE));
        board.setPiece(pos("b2"), new Pawn(Color.BLACK));

        assertTrue(board.isPromotionMove(move("e7e8"), Color.WHITE));
        assertTrue(board.makeMove(move("e7e8q"), Color.WHITE).isEmpty());
        assertEquals("Q", board.getPiece(pos("e8")).getTypeCode());

        assertTrue(board.isPromotionMove(move("b2b1"), Color.BLACK));
        assertTrue(board.makeMove(move("b2b1n"), Color.BLACK).isEmpty());
        assertEquals("n", board.getPiece(pos("b1")).getTypeCode());
    }

    @Test
    void testSlidingPieces() {
        Board board = new Board();
        board.clearBoard();
        board.setPiece(pos("a1"), new King(Color.WHITE));
        board.setPiece(pos("h8"), new King(Color.BLACK));
        board.setPiece(pos("d4"), new Rook(Color.WHITE));
        board.setPiece(pos("d6"), new Pawn(Color.WHITE));
        board.setPiece(pos("f4"), new Pawn(Color.BLACK));

        assertTrue(board.validateMove(move("d4d7"), Color.WHITE).isPresent());
        assertTrue(board.validateMove(move("d4d6"), Color.WHITE).isPresent());
        assertTrue(board.validateMove(move("d4e5"), Color.WHITE).isPresent());
        assertTrue(board.validateMove(move("d4f4"), Color.WHITE).isEmpty());
        assertTrue(board.validateMove(move("d4g4"), Color.WHITE).isPresent());

        board.setPiece(pos("c3"), new Bishop(Color.WHITE));
        assertTrue(board.validateMove(move("c3b4"), Color.WHITE).isEmpty());
        assertTrue(board.validateMove(move("c3c4"), Color.WHITE).isPresent());
        assertTrue(board.validateMove(move("c3e5"), Color.WHITE).isPresent());

        board.setPiece(pos("b2"), new Queen(Color.WHITE));
        assertTrue(board.validateMove(move("b2b7"), Color.WHITE).isEmpty());
        assertTrue(board.validateMove(move("b2c1"), Color.WHITE).isEmpty());
        assertTrue(board.validateMove(move("b2d3"), Color.WHITE).isPresent());
    }

    @Test
    void testKnightMovement() {
        Board board = new Board();
        assertTrue(board.validateMove(move("g1f3"), Color.WHITE).isEmpty());
        assertTrue(board.validateMove(move("g1e2"), Color.WHITE).isPresent());
        assertTrue(board.validateMove(move("g1g3"), Color.WHITE).isPresent());
    }

    @Test
    void testCheckEnforcement() {
        Board board = new Board();
        board.clearBoard();
        board.setPiece(pos("e1"), new King(Color.WHITE));
        board.setPiece(pos("e2"), new Rook(Color.WHITE));
        board.setPiece(pos("e8"), new Rook(Color.BLACK));
        board.setPiece(pos("a8"), new King(Color.BLACK));

        assertTrue(board.validateMove(move("e2d2"), Color.WHITE).isPresent());
        assertTrue(board.validateMove(move("e2e5"), Color.WHITE).isEmpty());

        board.clearBoard();
        board.setPiece(pos("e1"), new King(Color.WHITE));
        board.setPiece(pos("e8"), new Rook(Color.BLACK));
        board.setPiece(pos("a8"), new King(Color.BLACK));
        board.setPiece(pos("b4"), new Bishop(Color.WHITE));
        board.setPiece(pos("c2"), new Pawn(Color.WHITE));

        assertTrue(board.isInCheck(Color.WHITE));
        assertTrue(board.validateMove(move("c2c3"), Color.WHITE).isPresent());
        assertTrue(board.validateMove(move("b4e7"), Color.WHITE).isEmpty());
        assertTrue(board.validateMove(move("e1d1"), Color.WHITE).isEmpty());
    }

    @Test
    void testCheckmateFoolsMate() {
        Board board = new Board();
        assertTrue(board.makeMove(move("f2f3"), Color.WHITE).isEmpty());
        assertTrue(board.makeMove(move("e7e5"), Color.BLACK).isEmpty());
        assertTrue(board.makeMove(move("g2g4"), Color.WHITE).isEmpty());
        assertTrue(board.makeMove(move("d8h4"), Color.BLACK).isEmpty());

        assertTrue(board.isInCheck(Color.WHITE));
        assertTrue(board.isCheckmate(Color.WHITE));
        assertFalse(board.isStalemate(Color.WHITE));
    }

    @Test
    void testStalemate() {
        Board board = new Board();
        board.clearBoard();
        board.setPiece(pos("h8"), new King(Color.BLACK));
        board.setPiece(pos("f7"), new Queen(Color.WHITE));
        board.setPiece(pos("g6"), new King(Color.WHITE));

        assertFalse(board.isInCheck(Color.BLACK));
        assertFalse(board.isCheckmate(Color.BLACK));
        assertTrue(board.isStalemate(Color.BLACK));
    }

    @Test
    void testEnPassant() {
        Board board = new Board();
        assertTrue(board.makeMove(move("e2e4"), Color.WHITE).isEmpty());
        assertTrue(board.makeMove(move("a7a6"), Color.BLACK).isEmpty());
        assertTrue(board.makeMove(move("e4e5"), Color.WHITE).isEmpty());
        assertTrue(board.makeMove(move("d7d5"), Color.BLACK).isEmpty());
        assertEquals(pos("d6"), board.getEnPassantTarget());
        assertTrue(board.makeMove(move("e5d6"), Color.WHITE).isEmpty());
        assertEquals("P", board.getPiece(pos("d6")).getTypeCode());
        assertNull(board.getPiece(pos("d5")));
        assertNull(board.getEnPassantTarget());

        board = new Board();
        assertTrue(board.makeMove(move("a2a3"), Color.WHITE).isEmpty());
        assertTrue(board.makeMove(move("d7d5"), Color.BLACK).isEmpty());
        assertTrue(board.makeMove(move("a3a4"), Color.WHITE).isEmpty());
        assertTrue(board.makeMove(move("d5d4"), Color.BLACK).isEmpty());
        assertTrue(board.makeMove(move("e2e4"), Color.WHITE).isEmpty());
        assertEquals(pos("e3"), board.getEnPassantTarget());
        assertTrue(board.makeMove(move("d4e3"), Color.BLACK).isEmpty());
        assertEquals("p", board.getPiece(pos("e3")).getTypeCode());
        assertNull(board.getPiece(pos("e4")));

        board = new Board();
        assertTrue(board.makeMove(move("e2e4"), Color.WHITE).isEmpty());
        assertTrue(board.makeMove(move("a7a6"), Color.BLACK).isEmpty());
        assertTrue(board.makeMove(move("e4e5"), Color.WHITE).isEmpty());
        assertTrue(board.makeMove(move("d7d5"), Color.BLACK).isEmpty());
        assertTrue(board.makeMove(move("a2a3"), Color.WHITE).isEmpty());
        assertTrue(board.makeMove(move("a6a5"), Color.BLACK).isEmpty());
        assertTrue(board.makeMove(move("e5d6"), Color.WHITE).isPresent());

        board = new Board();
        board.clearBoard();
        board.setPiece(pos("a5"), new King(Color.WHITE));
        board.setPiece(pos("e5"), new Pawn(Color.WHITE));
        board.setPiece(pos("d7"), new Pawn(Color.BLACK));
        board.setPiece(pos("h5"), new Rook(Color.BLACK));
        board.setPiece(pos("h8"), new King(Color.BLACK));
        assertTrue(board.makeMove(move("d7d5"), Color.BLACK).isEmpty());
        assertTrue(board.makeMove(move("e5d6"), Color.WHITE).isPresent());

        board = new Board();
        board.clearBoard();
        board.setPiece(pos("c4"), new King(Color.WHITE));
        board.setPiece(pos("e5"), new Pawn(Color.WHITE));
        board.setPiece(pos("d7"), new Pawn(Color.BLACK));
        board.setPiece(pos("h8"), new King(Color.BLACK));
        assertTrue(board.makeMove(move("d7d5"), Color.BLACK).isEmpty());
        assertTrue(board.isInCheck(Color.WHITE));
        assertTrue(board.makeMove(move("e5d6"), Color.WHITE).isEmpty());
        assertNull(board.getPiece(pos("d5")));
        assertFalse(board.isInCheck(Color.WHITE));
    }

    @Test
    void testCastling() {
        Board board = new Board();
        board.clearBoard();
        board.setPiece(pos("e1"), new King(Color.WHITE));
        board.setPiece(pos("h1"), new Rook(Color.WHITE));
        board.setPiece(pos("e8"), new King(Color.BLACK));
        Move shortCastle = Move.parse("O-O", Color.WHITE).orElseThrow();
        assertEquals(move("e1g1"), shortCastle);
        assertTrue(board.makeMove(shortCastle, Color.WHITE).isEmpty());
        assertEquals("K", board.getPiece(pos("g1")).getTypeCode());
        assertEquals("R", board.getPiece(pos("f1")).getTypeCode());
        assertNull(board.getPiece(pos("e1")));
        assertNull(board.getPiece(pos("h1")));
        assertTrue(board.getPiece(pos("g1")).hasMoved());
        assertTrue(board.getPiece(pos("f1")).hasMoved());

        board = new Board();
        board.clearBoard();
        board.setPiece(pos("e1"), new King(Color.WHITE));
        board.setPiece(pos("a1"), new Rook(Color.WHITE));
        board.setPiece(pos("b8"), new Rook(Color.BLACK));
        board.setPiece(pos("h8"), new King(Color.BLACK));
        Move longCastle = Move.parse("0-0-0", Color.WHITE).orElseThrow();
        assertEquals(move("e1c1"), longCastle);
        assertTrue(board.makeMove(longCastle, Color.WHITE).isEmpty());
        assertEquals("K", board.getPiece(pos("c1")).getTypeCode());
        assertEquals("R", board.getPiece(pos("d1")).getTypeCode());

        board = new Board();
        board.clearBoard();
        board.setPiece(pos("e1"), new King(Color.WHITE));
        board.setPiece(pos("e8"), new King(Color.BLACK));
        board.setPiece(pos("h8"), new Rook(Color.BLACK));
        assertTrue(board.makeMove(Move.parse("o-o", Color.BLACK).orElseThrow(), Color.BLACK).isEmpty());
        assertEquals("k", board.getPiece(pos("g8")).getTypeCode());
        assertEquals("r", board.getPiece(pos("f8")).getTypeCode());

        board = new Board();
        board.clearBoard();
        board.setPiece(pos("e1"), new King(Color.WHITE));
        board.setPiece(pos("e8"), new King(Color.BLACK));
        board.setPiece(pos("a8"), new Rook(Color.BLACK));
        assertTrue(board.makeMove(move("e8c8"), Color.BLACK).isEmpty());
        assertEquals("k", board.getPiece(pos("c8")).getTypeCode());
        assertEquals("r", board.getPiece(pos("d8")).getTypeCode());

        board = new Board();
        board.clearBoard();
        board.setPiece(pos("e1"), new King(Color.WHITE));
        board.setPiece(pos("a1"), new Rook(Color.WHITE));
        board.setPiece(pos("b1"), new Knight(Color.WHITE));
        board.setPiece(pos("e8"), new King(Color.BLACK));
        assertTrue(board.validateMove(move("e1c1"), Color.WHITE).isPresent());

        board = new Board();
        board.clearBoard();
        board.setPiece(pos("e1"), new King(Color.WHITE));
        board.setPiece(pos("h1"), new Rook(Color.WHITE));
        board.setPiece(pos("e8"), new King(Color.BLACK));
        assertTrue(board.makeMove(move("e1e2"), Color.WHITE).isEmpty());
        assertTrue(board.makeMove(move("e2e1"), Color.WHITE).isEmpty());
        assertTrue(board.validateMove(move("e1g1"), Color.WHITE).isPresent());

        board = new Board();
        board.clearBoard();
        board.setPiece(pos("e1"), new King(Color.WHITE));
        board.setPiece(pos("h1"), new Rook(Color.WHITE));
        board.setPiece(pos("a1"), new Rook(Color.WHITE));
        board.setPiece(pos("e8"), new King(Color.BLACK));
        assertTrue(board.makeMove(move("h1h2"), Color.WHITE).isEmpty());
        assertTrue(board.makeMove(move("h2h1"), Color.WHITE).isEmpty());
        assertTrue(board.validateMove(move("e1g1"), Color.WHITE).isPresent());
        assertTrue(board.validateMove(move("e1c1"), Color.WHITE).isEmpty());

        board = new Board();
        board.clearBoard();
        board.setPiece(pos("e1"), new King(Color.WHITE));
        board.setPiece(pos("h1"), new Rook(Color.WHITE));
        board.setPiece(pos("a1"), new Rook(Color.WHITE));
        board.setPiece(pos("e8"), new Rook(Color.BLACK));
        board.setPiece(pos("h8"), new King(Color.BLACK));
        assertTrue(board.validateMove(move("e1g1"), Color.WHITE).isPresent());

        board.clearBoard();
        board.setPiece(pos("e1"), new King(Color.WHITE));
        board.setPiece(pos("h1"), new Rook(Color.WHITE));
        board.setPiece(pos("f8"), new Rook(Color.BLACK));
        board.setPiece(pos("h8"), new King(Color.BLACK));
        assertTrue(board.validateMove(move("e1g1"), Color.WHITE).isPresent());

        board.clearBoard();
        board.setPiece(pos("e1"), new King(Color.WHITE));
        board.setPiece(pos("h1"), new Rook(Color.WHITE));
        board.setPiece(pos("g8"), new Rook(Color.BLACK));
        board.setPiece(pos("h8"), new King(Color.BLACK));
        assertTrue(board.validateMove(move("e1g1"), Color.WHITE).isPresent());

        board.clearBoard();
        board.setPiece(pos("e1"), new King(Color.WHITE));
        assertFalse(board.isSquareAttacked(pos("g1"), Color.WHITE));
    }

    @Test
    void testSanNotation() {
        Board board = new Board();
        String[] ruyLopez = {"e4", "e5", "Nf3", "Nc6", "Bb5", "a6", "Ba4", "Nf6", "O-O"};
        Color turn = Color.WHITE;
        for (String san : ruyLopez) {
            Board.MoveResolution res = board.resolveMove(san, turn);
            assertTrue(res.isSuccess(), "Expected legal SAN move '" + san + "', got: " + res.error());
            assertTrue(board.makeMove(res.move(), turn).isEmpty());
            turn = turn.opposite();
        }
        assertEquals("K", board.getPiece(pos("g1")).getTypeCode());
        assertEquals("R", board.getPiece(pos("f1")).getTypeCode());
        assertEquals("B", board.getPiece(pos("a4")).getTypeCode());

        board = new Board();
        String[] epLine = {"e4", "a6", "e5", "d5", "exd6"};
        turn = Color.WHITE;
        for (String san : epLine) {
            Board.MoveResolution res = board.resolveMove(san, turn);
            assertTrue(res.isSuccess());
            assertTrue(board.makeMove(res.move(), turn).isEmpty());
            turn = turn.opposite();
        }
        assertEquals("P", board.getPiece(pos("d6")).getTypeCode());
        assertNull(board.getPiece(pos("d5")));

        board = new Board();
        board.clearBoard();
        board.setPiece(pos("e2"), new King(Color.WHITE));
        board.setPiece(pos("a1"), new Rook(Color.WHITE));
        board.setPiece(pos("h1"), new Rook(Color.WHITE));
        board.setPiece(pos("h8"), new King(Color.BLACK));

        assertFalse(board.resolveMove("Re1", Color.WHITE).isSuccess());
        Board.MoveResolution rae1 = board.resolveMove("Rae1", Color.WHITE);
        assertTrue(rae1.isSuccess());
        assertEquals(pos("a1"), rae1.move().from());
        Board.MoveResolution rhe1 = board.resolveMove("Rhe1", Color.WHITE);
        assertTrue(rhe1.isSuccess());
        assertEquals(pos("h1"), rhe1.move().from());

        board.clearBoard();
        board.setPiece(pos("e1"), new King(Color.WHITE));
        board.setPiece(pos("a1"), new Rook(Color.WHITE));
        board.setPiece(pos("a8"), new Rook(Color.WHITE));
        board.setPiece(pos("h8"), new King(Color.BLACK));
        assertFalse(board.resolveMove("Ra4", Color.WHITE).isSuccess());
        Board.MoveResolution r1a4 = board.resolveMove("R1a4", Color.WHITE);
        assertTrue(r1a4.isSuccess());
        assertEquals(pos("a1"), r1a4.move().from());

        board.clearBoard();
        board.setPiece(pos("e1"), new King(Color.WHITE));
        board.setPiece(pos("e2"), new Knight(Color.WHITE));
        board.setPiece(pos("b1"), new Knight(Color.WHITE));
        board.setPiece(pos("e8"), new Rook(Color.BLACK));
        board.setPiece(pos("h8"), new King(Color.BLACK));
        Board.MoveResolution nd2 = board.resolveMove("Nd2", Color.WHITE);
        assertTrue(nd2.isSuccess());
        assertEquals(pos("b1"), nd2.move().from());

        board.clearBoard();
        board.setPiece(pos("g1"), new King(Color.WHITE));
        board.setPiece(pos("h7"), new King(Color.BLACK));
        board.setPiece(pos("e7"), new Pawn(Color.WHITE));
        board.setPiece(pos("d8"), new Rook(Color.BLACK));

        Board.MoveResolution e8q = board.resolveMove("e8=Q", Color.WHITE);
        assertTrue(e8q.isSuccess());
        assertEquals(Character.valueOf('q'), e8q.move().promotion());

        Board.MoveResolution e8nPlus = board.resolveMove("e8=N+", Color.WHITE);
        assertTrue(e8nPlus.isSuccess());
        assertEquals(Character.valueOf('n'), e8nPlus.move().promotion());

        Board.MoveResolution exd8r = board.resolveMove("exd8=R#", Color.WHITE);
        assertTrue(exd8r.isSuccess());
        assertEquals(Character.valueOf('r'), exd8r.move().promotion());

        Board.MoveResolution e8NoPromo = board.resolveMove("e8", Color.WHITE);
        assertTrue(e8NoPromo.isSuccess());
        assertNull(e8NoPromo.move().promotion());

        board = new Board();
        assertTrue(board.resolveMove("nf3", Color.WHITE).isSuccess());
        assertTrue(board.resolveMove("e2e4", Color.WHITE).isSuccess());
        assertTrue(board.resolveMove("E2E4", Color.WHITE).isSuccess());
        assertFalse(board.resolveMove("Nxf3", Color.WHITE).isSuccess());

        board.clearBoard();
        board.setPiece(pos("e1"), new King(Color.WHITE));
        board.setPiece(pos("f1"), new Bishop(Color.WHITE));
        board.setPiece(pos("b2"), new Pawn(Color.WHITE));
        board.setPiece(pos("c4"), new Pawn(Color.BLACK));
        board.setPiece(pos("h8"), new King(Color.BLACK));
        assertTrue(board.resolveMove("bc4", Color.WHITE).isSuccess());
        assertTrue(board.resolveMove("Bxc4", Color.WHITE).isSuccess());
        Board.MoveResolution b1d3 = board.resolveMove("B1d3", Color.WHITE);
        assertTrue(b1d3.isSuccess());
        assertEquals(pos("f1"), b1d3.move().from());

        board.setPiece(pos("b3"), new Pawn(Color.WHITE));
        board.setPiece(pos("b2"), null);
        Board.MoveResolution bxc4 = board.resolveMove("bxc4", Color.WHITE);
        assertTrue(bxc4.isSuccess());
        assertEquals(pos("b3"), bxc4.move().from());
    }

    @Test
    void testSanHistoryCapturedPiecesAndMaterial() {
        Board board = new Board();
        String[] foolsMate = {"f3", "e5", "g4", "Qh4"};
        Color turn = Color.WHITE;
        for (String san : foolsMate) {
            Board.MoveResolution res = board.resolveMove(san, turn);
            assertTrue(res.isSuccess());
            assertTrue(board.makeMove(res.move(), turn).isEmpty());
            turn = turn.opposite();
        }
        assertEquals(List.of("f3", "e5", "g4", "Qh4#"), board.getMoveHistory());
        assertEquals(move("d8h4"), board.getLastMove());

        // Check '+' suffix, captured pieces (including en passant), and material balance
        board = new Board();
        String[] line = {"e4", "d5", "exd5", "a6", "d6", "h6", "dxc7", "Qxc7", "Bb5+"};
        turn = Color.WHITE;
        for (String san : line) {
            Board.MoveResolution res = board.resolveMove(san, turn);
            assertTrue(res.isSuccess(), "Expected legal move: " + san);
            assertTrue(board.makeMove(res.move(), turn).isEmpty());
            turn = turn.opposite();
        }
        List<String> history = board.getMoveHistory();
        assertTrue(history.get(history.size() - 1).endsWith("+"), "Check should append '+' in history");
        assertEquals(2, board.getCapturedPieces(Color.WHITE).size());
        assertEquals(1, board.getCapturedPieces(Color.BLACK).size());
        assertEquals(1, board.getMaterialBalance(Color.WHITE));
        assertEquals(-1, board.getMaterialBalance(Color.BLACK));

        // En passant capture recorded in capturedPieces
        board = new Board();
        for (String san : new String[]{"e4", "a6", "e5", "d5", "exd6"}) {
            Color mover = board.getMoveHistory().size() % 2 == 0 ? Color.WHITE : Color.BLACK;
            Board.MoveResolution res = board.resolveMove(san, mover);
            assertTrue(res.isSuccess());
            assertTrue(board.makeMove(res.move(), mover).isEmpty());
        }
        assertEquals(1, board.getCapturedPieces(Color.WHITE).size());
        assertEquals("p", board.getCapturedPieces(Color.WHITE).get(0).getTypeCode());
    }

    @Test
    void testLegalSanMoveGeneration() {
        Board board = new Board();
        List<String> initialWhiteMoves = board.getLegalSanMoves(Color.WHITE);
        assertEquals(20, initialWhiteMoves.size());
        assertTrue(initialWhiteMoves.contains("e4"));
        assertTrue(initialWhiteMoves.contains("Nf3"));

        board.clearBoard();
        board.setPiece(pos("e1"), new King(Color.WHITE));
        board.setPiece(pos("h1"), new Rook(Color.WHITE));
        board.setPiece(pos("a1"), new Rook(Color.WHITE));
        board.setPiece(pos("h8"), new King(Color.BLACK));
        List<String> castleMoves = board.getLegalSanMoves(Color.WHITE);
        assertTrue(castleMoves.contains("O-O"));
        assertTrue(castleMoves.contains("O-O-O"));
    }

    @Test
    void testBoardRendererOutput() {
        Board board = new Board();
        board.makeMove(board.resolveMove("e4", Color.WHITE).move(), Color.WHITE);
        String rendered = BoardRenderer.render(board, Color.BLACK, "Last move: 1. e4", false, false);
        assertTrue(rendered.contains("CHESS CLI"));
        assertTrue(rendered.contains("Move History"));
        assertTrue(rendered.contains("1. e4"));
        assertTrue(rendered.contains("\u2654"));
        assertTrue(rendered.contains("\u265F\uFE0E"));
        assertTrue(rendered.contains("Last move: 1. e4"));
    }

    @Test
    void testResponsiveBoardScaling() {
        Board board = new Board();
        board.makeMove(board.resolveMove("e4", Color.WHITE).move(), Color.WHITE);

        BoardRenderer.Layout narrow = BoardRenderer.computeLayout(50, 20);
        assertTrue(narrow.stacked());
        assertEquals(1, narrow.cellHeight());
        assertEquals(3, narrow.cellWidth());

        BoardRenderer.Layout compact = BoardRenderer.computeLayout(80, 24);
        assertFalse(compact.stacked());
        assertEquals(1, compact.cellHeight());
        assertEquals(3, compact.cellWidth());

        BoardRenderer.Layout medium = BoardRenderer.computeLayout(90, 35);
        assertFalse(medium.stacked());
        assertEquals(3, medium.cellHeight());
        assertEquals(5, medium.cellWidth());

        BoardRenderer.Layout large = BoardRenderer.computeLayout(120, 36);
        assertFalse(large.stacked());
        assertEquals(3, large.cellHeight());
        assertEquals(7, large.cellWidth());

        BoardRenderer.Layout xl = BoardRenderer.computeLayout(180, 52);
        assertFalse(xl.stacked());
        assertEquals(5, xl.cellHeight());
        assertEquals(11, xl.cellWidth());
        assertTrue(xl.leftMargin() > 0);

        int[][] sizes = {{50, 20}, {80, 24}, {90, 35}, {120, 36}, {180, 52}};
        for (int[] size : sizes) {
            int w = size[0];
            int h = size[1];
            String rendered = BoardRenderer.render(
                    board,
                    Color.BLACK,
                    "Illegal move: Some very long status message that should never wrap past terminal width!",
                    true,
                    false,
                    w,
                    h);
            for (String line : rendered.split("\n")) {
                assertTrue(
                        BoardRenderer.visibleLength(line) <= w,
                        "Line exceeded width " + w + " (actual " + BoardRenderer.visibleLength(line) + "): " + line);
            }
            if (w >= 90 && h >= 35) {
                assertTrue(rendered.contains("Controls"), "Medium/Large/XL panels should include Controls section");
                assertTrue(rendered.contains("\u2588"), "Medium/Large/XL boards should render block-art pieces");
            }
        }
    }

    @Test
    void testPieceArtDimensions() {
        Piece[] pieces = {
                new King(Color.WHITE),
                new Queen(Color.BLACK),
                new Rook(Color.WHITE),
                new Bishop(Color.BLACK),
                new Knight(Color.WHITE),
                new Pawn(Color.BLACK)
        };
        for (Piece piece : pieces) {
            for (int row = 0; row < 5; row++) {
                assertEquals(9, BoardRenderer.visibleLength(PieceArt.getSpriteLine(piece, 5, row)));
            }
            for (int row = 0; row < 3; row++) {
                assertEquals(5, BoardRenderer.visibleLength(PieceArt.getSpriteLine(piece, 3, row)));
            }
            assertEquals(1, BoardRenderer.visibleLength(PieceArt.getSpriteLine(piece, 1, 0)));
        }
    }

    private static Position pos(String square) {
        return Position.fromNotation(square).orElseThrow();
    }

    private static Move move(String notation) {
        return Move.parse(notation).orElseThrow();
    }
}
