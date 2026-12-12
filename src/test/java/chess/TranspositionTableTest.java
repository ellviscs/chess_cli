package chess;

import chess.engine.api.TranspositionTable;
import chess.engine.graph.ArrayTranspositionTable;
import chess.engine.model.BoundType;
import chess.engine.model.TranspositionEntry;
import chess.model.Move;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

public class TranspositionTableTest {

    @Test
    void testStoreAndProbe() {
        TranspositionTable tt = new ArrayTranspositionTable(16);
        Move move = Move.parse("e2e4").orElseThrow();
        TranspositionEntry entry = new TranspositionEntry(12345L, 3, 50, BoundType.EXACT, move);

        tt.store(entry);

        Optional<TranspositionEntry> found = tt.probe(12345L);
        assertTrue(found.isPresent());
        assertEquals(entry, found.get());
        assertTrue(tt.probe(99999L).isEmpty());
        assertEquals(1, tt.size());
    }

    @Test
    void testDepthPreferredReplacement() {
        TranspositionTable tt = new ArrayTranspositionTable(16);
        Move move1 = Move.parse("e2e4").orElseThrow();
        Move move2 = Move.parse("d2d4").orElseThrow();

        tt.store(new TranspositionEntry(100L, 4, 80, BoundType.EXACT, move1));
        tt.store(new TranspositionEntry(100L, 2, 10, BoundType.LOWER_BOUND, move2));

        // Depth 2 tidak boleh menimpa depth 4
        assertEquals(4, tt.probe(100L).orElseThrow().depth());
        assertEquals(move1, tt.probe(100L).orElseThrow().bestMove());

        // Depth 5 boleh menimpa depth 4
        tt.store(new TranspositionEntry(100L, 5, 90, BoundType.EXACT, move2));
        assertEquals(5, tt.probe(100L).orElseThrow().depth());
        assertEquals(move2, tt.probe(100L).orElseThrow().bestMove());
        assertEquals(1, tt.size());
    }

    @Test
    void testIndexCollisionAndNegativeKey() {
        // Kapasitas 8 -> key 3 dan key 11 sama-sama jatuh di index 3 (3 & 7 == 11 & 7 == 3)
        TranspositionTable tt = new ArrayTranspositionTable(8);
        Move move = Move.parse("g1f3").orElseThrow();

        tt.store(new TranspositionEntry(3L, 2, 30, BoundType.EXACT, move));
        assertTrue(tt.probe(11L).isEmpty(), "Key berbeda dengan index sama tidak boleh dianggap hit");

        // Key negatif juga harus aman tanpa error index negatif
        tt.store(new TranspositionEntry(-5L, 3, 40, BoundType.EXACT, move));
        assertTrue(tt.probe(-5L).isPresent());
    }

    @Test
    void testClearResetsEntriesAndSize() {
        TranspositionTable tt = new ArrayTranspositionTable(16);
        Move move = Move.parse("e2e4").orElseThrow();

        tt.store(new TranspositionEntry(1L, 1, 10, BoundType.EXACT, move));
        tt.store(new TranspositionEntry(2L, 1, 20, BoundType.EXACT, move));
        assertEquals(2, tt.size());

        tt.clear();
        assertEquals(0, tt.size());
        assertTrue(tt.probe(1L).isEmpty());
    }
}