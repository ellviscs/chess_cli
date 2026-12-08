package chess;

import chess.model.Color;
import chess.model.Position;
import chess.notation.FenCodec;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class FenCodecTest {

    @Test
    void testInitialFenRoundTrip() {
        FenCodec.FenPosition pos = FenCodec.parse(FenCodec.INITIAL_FEN);
        assertEquals(Color.WHITE, pos.sideToMove());
        assertEquals(0, pos.halfMoveClock());
        assertEquals(1, pos.fullMoveNumber());
        assertEquals(15, pos.board().getCastlingRightsMask());
        assertNull(pos.board().getEnPassantTarget());
        assertEquals(FenCodec.INITIAL_FEN, FenCodec.toFen(pos.board(), pos.sideToMove(), pos.halfMoveClock(), pos.fullMoveNumber()));
    }

    @Test
    void testPartialCastlingRightsAndEnPassantRoundTrip() {
        String[] fens = {
                "r3k2r/pppppppp/8/8/4P3/8/PPPP1PPP/R3K2R b Kq e3 0 1",
                "r3k2r/8/8/8/8/8/8/R3K2R w Qk - 4 22",
                "4k3/8/8/3pP3/8/8/8/4K3 w - d6 12 45",
                "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 b - - 0 1"
        };

        for (String fen : fens) {
            FenCodec.FenPosition parsed = FenCodec.parse(fen);
            String serialized = FenCodec.toFen(
                    parsed.board(),
                    parsed.sideToMove(),
                    parsed.halfMoveClock(),
                    parsed.fullMoveNumber());
            assertEquals(fen, serialized);
        }

        FenCodec.FenPosition epPos = FenCodec.parse("r3k2r/pppppppp/8/8/4P3/8/PPPP1PPP/R3K2R b Kq e3 0 1");
        assertEquals(Position.fromNotation("e3").orElseThrow(), epPos.board().getEnPassantTarget());
        assertTrue(epPos.board().canCastleKingside(Color.WHITE));
        assertFalse(epPos.board().canCastleQueenside(Color.WHITE));
        assertFalse(epPos.board().canCastleKingside(Color.BLACK));
        assertTrue(epPos.board().canCastleQueenside(Color.BLACK));
    }

    @Test
    void testFourFieldFenDefaults() {
        FenCodec.FenPosition pos = FenCodec.parse("4k3/8/8/8/8/8/8/4K3 b - -");
        assertEquals(Color.BLACK, pos.sideToMove());
        assertEquals(0, pos.halfMoveClock());
        assertEquals(1, pos.fullMoveNumber());
        assertEquals("4k3/8/8/8/8/8/8/4K3 b - - 0 1", FenCodec.toFen(pos.board(), pos.sideToMove()));
    }

    @Test
    void testInvalidFensThrowIllegalArgumentException() {
        String[] invalidFens = {
                null,
                "",
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq",
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP w KQkq - 0 1",
                "rnbqkbnr/pppppppp/9/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR x KQkq - 0 1",
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq e4 0 1",
                "4k3/8/8/8/8/8/8/4K3 w K - 0 1",
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - -1 1",
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 0"
        };

        for (String bad : invalidFens) {
            assertThrows(IllegalArgumentException.class, () -> FenCodec.parse(bad), "Expected failure for: " + bad);
        }
    }
}
