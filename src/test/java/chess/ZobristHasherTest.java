package chess;

import chess.Board;
import chess.model.Color;
import chess.model.Move;
import chess.model.MoveUndo;
import chess.model.Position;
import chess.pieces.Bishop;
import chess.engine.api.ZobristHasher;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit test untuk ZobristHasher.
 *
 * Koordinat papan: row 0 = baris 8 (Hitam), row 7 = baris 1 (Putih);
 * col 0 = file a, col 7 = file h. Contoh: e2 = (6, 4), e4 = (4, 4).
 *
 * CATATAN ADAPTASI:
 *  - Test ini memakai JUnit 5 (Jupiter). Jika proyek memakai JUnit 4, ganti import
 *    dan anotasi @Test / @BeforeEach.
 *  - Helper move() memakai konstruktor Move(Position from, Position to, Character promotion).
 *    Jika konstruktor Move kalian berbeda, cukup ubah satu baris di helper tersebut.
 */
class ZobristHasherTest {

    private ZobristHasher hasher;

    @BeforeEach
    void setUp() {
        hasher = new ZobristHasher();
    }

    // ---------------------------------------------------------------- helpers

    private Move move(int fromRow, int fromCol, int toRow, int toCol) {
        // [ADAPTER] sesuaikan dengan konstruktor Move kalian
        return new Move(Position.of(fromRow, fromCol), Position.of(toRow, toCol), null);
    }

    private void play(Board board, Color side, int fromRow, int fromCol, int toRow, int toCol) {
        Optional<String> error = board.makeMove(move(fromRow, fromCol, toRow, toCol), side);
        assertTrue(error.isEmpty(), "Langkah seharusnya legal, tetapi: " + error.orElse(""));
    }

    private long hashWhiteToMove(Board board) {
        return hasher.hash(board, Color.WHITE);
    }

    // ------------------------------------------------------------ determinisme

    @Test
    void samePositionGivesSameHash() {
        Board board = new Board();
        assertEquals(hashWhiteToMove(board), hashWhiteToMove(board));
    }

    @Test
    void twoFreshBoardsGiveSameHash() {
        assertEquals(hashWhiteToMove(new Board()), hashWhiteToMove(new Board()));
    }

    @Test
    void differentHasherInstancesGiveSameHash() {
        Board board = new Board();
        assertEquals(new ZobristHasher().hash(board, Color.WHITE),
                new ZobristHasher().hash(board, Color.WHITE));
    }

    @Test
    void copiedBoardGivesSameHash() {
        Board board = new Board();
        play(board, Color.WHITE, 6, 4, 4, 4); // e2-e4
        assertEquals(hasher.hash(board, Color.BLACK), hasher.hash(board.copy(), Color.BLACK));
        assertEquals(hasher.hash(board, Color.BLACK), hasher.hash(board.copyForSearch(), Color.BLACK));
    }

    // ---------------------------------------------------------- posisi berbeda

    @Test
    void movingAPieceChangesHash() {
        Board board = new Board();
        long before = hashWhiteToMove(board);
        play(board, Color.WHITE, 6, 4, 4, 4); // e2-e4
        long after = hasher.hash(board, Color.BLACK);
        assertNotEquals(before, after);
    }

    @Test
    void sideToMoveChangesHash() {
        Board board = new Board();
        assertNotEquals(hasher.hash(board, Color.WHITE), hasher.hash(board, Color.BLACK));
    }

    @Test
    void differentPieceTypeOnSameSquareChangesHash() {
        Board board = new Board();
        long before = hashWhiteToMove(board);
        board.setPiece(Position.of(7, 1), new Bishop(Color.WHITE)); // ganti kuda b1 dengan gajah
        assertNotEquals(before, hashWhiteToMove(board));
    }

    @Test
    void differentPieceColorOnSameSquareChangesHash() {
        Board board = new Board();
        long before = hashWhiteToMove(board);
        board.setPiece(Position.of(7, 2), new Bishop(Color.BLACK)); // gajah c1 jadi hitam
        assertNotEquals(before, hashWhiteToMove(board));
    }

    // ------------------------------------------------------------- transposisi

    @Test
    void transpositionWithKnightsGivesSameHash() {
        // 1.Nf3 Nf6 2.Nc3 Nc6
        Board a = new Board();
        play(a, Color.WHITE, 7, 6, 5, 5); // Nf3
        play(a, Color.BLACK, 0, 6, 2, 5); // Nf6
        play(a, Color.WHITE, 7, 1, 5, 2); // Nc3
        play(a, Color.BLACK, 0, 1, 2, 2); // Nc6

        // 1.Nc3 Nc6 2.Nf3 Nf6  (posisi akhir sama, urutan langkah berbeda)
        Board b = new Board();
        play(b, Color.WHITE, 7, 1, 5, 2); // Nc3
        play(b, Color.BLACK, 0, 1, 2, 2); // Nc6
        play(b, Color.WHITE, 7, 6, 5, 5); // Nf3
        play(b, Color.BLACK, 0, 6, 2, 5); // Nf6

        assertEquals(hasher.hash(a, Color.WHITE), hasher.hash(b, Color.WHITE));
    }

    @Test
    void transpositionIgnoresUncapturableEnPassantTarget() {
        // A: 1.e4 e5 2.Nf3 Nc6   (langkah terakhir kuda, tidak ada target en passant)
        Board a = new Board();
        play(a, Color.WHITE, 6, 4, 4, 4); // e4
        play(a, Color.BLACK, 1, 4, 3, 4); // e5
        play(a, Color.WHITE, 7, 6, 5, 5); // Nf3
        play(a, Color.BLACK, 0, 1, 2, 2); // Nc6

        // B: 1.Nf3 Nc6 2.e4 e5   (langkah terakhir e5 meninggalkan target en passant e6,
        //    tetapi tidak ada pion putih di d5/f5 yang bisa menangkap)
        Board b = new Board();
        play(b, Color.WHITE, 7, 6, 5, 5); // Nf3
        play(b, Color.BLACK, 0, 1, 2, 2); // Nc6
        play(b, Color.WHITE, 6, 4, 4, 4); // e4
        play(b, Color.BLACK, 1, 4, 3, 4); // e5

        assertEquals(hasher.hash(a, Color.WHITE), hasher.hash(b, Color.WHITE));
    }

    // ---------------------------------------------------------------- en passant

    @Test
    void capturableEnPassantTargetChangesHash() {
        // 1.e4 a6 2.e5 d5 -> putih bisa menangkap en passant exd6
        Board board = new Board();
        play(board, Color.WHITE, 6, 4, 4, 4); // e4
        play(board, Color.BLACK, 1, 0, 2, 0); // a6
        play(board, Color.WHITE, 4, 4, 3, 4); // e5
        play(board, Color.BLACK, 1, 3, 3, 3); // d5

        long withEnPassant = hasher.hash(board, Color.WHITE);
        board.setEnPassantTarget(null);
        long withoutEnPassant = hasher.hash(board, Color.WHITE);

        assertNotEquals(withEnPassant, withoutEnPassant);
    }

    @Test
    void uncapturableEnPassantTargetDoesNotChangeHash() {
        // 1.e4 -> target e3 ada, tetapi hitam tidak punya pion di d4/f4
        Board board = new Board();
        play(board, Color.WHITE, 6, 4, 4, 4); // e4

        long withTarget = hasher.hash(board, Color.BLACK);
        board.setEnPassantTarget(null);
        long withoutTarget = hasher.hash(board, Color.BLACK);

        assertEquals(withTarget, withoutTarget);
    }

    // ------------------------------------------------------------------- rokade

    @Test
    void castlingRightsChangeHash() {
        Board board = new Board();
        long before = hashWhiteToMove(board);

        Board copy = board.copy();
        copy.getPiece(7, 4).markMoved(); // raja putih dianggap sudah bergerak -> hak rokade putih hilang

        assertNotEquals(before, hashWhiteToMove(copy));
    }

    // ----------------------------------------------------------- make / unmake

    @Test
    void makeThenUnmakeRestoresHash() {
        Board board = new Board();
        long before = hashWhiteToMove(board);

        MoveUndo undo = board.makeMoveFast(move(6, 4, 4, 4), Color.WHITE); // e4
        assertNotEquals(before, hasher.hash(board, Color.BLACK));

        board.unmakeMove(undo);
        assertEquals(before, hashWhiteToMove(board));
    }
}