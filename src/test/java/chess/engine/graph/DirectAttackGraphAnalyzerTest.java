package chess.engine.graph;

import chess.Board;
import chess.engine.api.AttackGraphAnalyzer;
import chess.engine.model.AttackGraph;
import chess.model.Position;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class DirectAttackGraphAnalyzerTest {

    private final AttackGraphAnalyzer analyzer = new DirectAttackGraphAnalyzer();

    // Helper kecil biar gampang nulis petak, misal sq("e4")
    private static Position sq(String notation) {
        return Position.fromNotation(notation).orElseThrow();
    }

    @Test
    void testKnightShortestPath() {
        assertEquals(0, analyzer.knightShortestPath(sq("a1"), sq("a1")));
        assertEquals(1, analyzer.knightShortestPath(sq("a1"), sq("c2")));
        assertEquals(6, analyzer.knightShortestPath(sq("a1"), sq("h8")));
    }

    @Test
    void testPinDetection() {
        // Arrange: Raja Hitam e8, Kuda Hitam d7, Gajah Putih b5 (mem-pin d7 ke e8)
        Board board = Board.fromFen("4k3/3n4/8/1B6/8/8/8/4K3 w - - 0 1").board();

        // Act
        AttackGraph graph = analyzer.build(board);

        // Assert
        assertTrue(graph.pinnedPieces().contains(sq("d7")));
        assertFalse(graph.pinnedPieces().contains(sq("e8")));
    }
}
