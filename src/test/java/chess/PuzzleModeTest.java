package chess;

import chess.engine.model.MoveGrade;
import chess.engine.search.AlphaBetaSearchEngine;
import chess.model.Color;
import chess.model.Move;
import chess.notation.FenCodec;
import chess.pieces.Bishop;
import chess.pieces.King;
import chess.pieces.Knight;
import chess.pieces.Pawn;
import chess.pieces.Piece;
import chess.pieces.Queen;
import chess.pieces.Rook;
import chess.puzzle.PuzzleCategory;
import chess.puzzle.PuzzleLevel;
import chess.puzzle.PuzzleRepository;
import chess.puzzle.PuzzleSession;
import chess.ui.BoardRenderer;
import chess.ui.MenuRenderer;
import chess.ui.PieceArt;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PuzzleModeTest {

    @Test
    void testPuzzleRepositoryIntegrity() {
        List<PuzzleLevel> levels = PuzzleRepository.getAll();
        assertEquals(10, levels.size());
        assertEquals(10, PuzzleRepository.totalLevels());

        for (int i = 0; i < levels.size(); i++) {
            PuzzleLevel level = levels.get(i);
            int expectedNum = i + 1;
            assertEquals(expectedNum, level.level());
            assertEquals(level, PuzzleRepository.getByLevel(expectedNum).orElseThrow());
            assertEquals("Checkmate", level.mission());

            if (expectedNum <= 4) {
                assertEquals(PuzzleCategory.EASY, level.category());
            } else if (expectedNum <= 7) {
                assertEquals(PuzzleCategory.MEDIUM, level.category());
            } else {
                assertEquals(PuzzleCategory.HARD, level.category());
            }

            FenCodec.FenPosition fenPos = level.loadPosition();
            assertEquals(Color.WHITE, fenPos.sideToMove());
            assertEquals(level.pieceCount(), countPieces(fenPos.board()),
                    "Piece count mismatch on level " + expectedNum);
        }
    }

    @Test
    void testAllTenLevelsHaveForcedMateWithinMaxMoves() {
        AlphaBetaSearchEngine engine = new AlphaBetaSearchEngine();
        for (PuzzleLevel level : PuzzleRepository.getAll()) {
            FenCodec.FenPosition fenPos = level.loadPosition();
            Optional<List<Move>> mateLine = engine.findForcedMate(
                    fenPos.board(), fenPos.sideToMove(), level.maxMoves());
            assertTrue(mateLine.isPresent(), "Expected forced mate on level " + level.level());
            assertFalse(mateLine.get().isEmpty(), "Mate line should not be empty on level " + level.level());
            assertTrue(mateLine.get().size() <= 2 * level.maxMoves() - 1,
                    "Mate line too long on level " + level.level());
        }
    }

    @Test
    void testLevel1SolvedWithRa8Mate() {
        PuzzleLevel level1 = PuzzleRepository.getByLevel(1).orElseThrow();
        PuzzleSession session = PuzzleSession.start(level1);

        Move winningMove = session.getBoard().resolveMove("Ra8", Color.WHITE).move();
        assertNotNull(winningMove);

        PuzzleSession.TurnOutcome outcome = session.playPlayerMove(winningMove);
        assertTrue(outcome.accepted());
        assertEquals("Ra8#", outcome.playerMoveSan());
        assertNull(outcome.aiReplySan());
        assertEquals(PuzzleSession.PuzzleState.SOLVED, outcome.state());
        assertEquals(1, session.getMovesUsed());
        assertEquals(MoveGrade.BEST, outcome.evaluation().grade());
    }

    @Test
    void testLevel1FailedWithNonMateMove() {
        PuzzleLevel level1 = PuzzleRepository.getByLevel(1).orElseThrow();
        PuzzleSession session = PuzzleSession.start(level1);

        Move blunder = session.getBoard().resolveMove("Ra2", Color.WHITE).move();
        assertNotNull(blunder);

        PuzzleSession.TurnOutcome outcome = session.playPlayerMove(blunder);
        assertTrue(outcome.accepted());
        assertEquals(PuzzleSession.PuzzleState.FAILED_OUT_OF_MOVES, outcome.state());
        assertEquals(MoveGrade.BLUNDER, outcome.evaluation().grade());
        assertEquals("Ra8", outcome.evaluation().bestMoveSan());
    }

    @Test
    void testLevel4MateInTwoSolvedAcrossTwoTurns() {
        PuzzleLevel level4 = PuzzleRepository.getByLevel(4).orElseThrow();
        PuzzleSession session = PuzzleSession.start(level4);

        Move firstMove = session.getBoard().resolveMove("Rb7", Color.WHITE).move();
        assertNotNull(firstMove);
        PuzzleSession.TurnOutcome turn1 = session.playPlayerMove(firstMove);
        assertTrue(turn1.accepted());
        assertEquals(PuzzleSession.PuzzleState.IN_PROGRESS, turn1.state());
        assertNotNull(turn1.aiReplySan());
        assertEquals(1, session.getMovesUsed());

        PuzzleSession.HintResult hint2 = session.getHint().orElseThrow();
        assertTrue(hint2.forcedMate());
        PuzzleSession.TurnOutcome turn2 = session.playPlayerMove(hint2.bestMove());
        assertTrue(turn2.accepted());
        assertEquals(PuzzleSession.PuzzleState.SOLVED, turn2.state());
        assertEquals(2, session.getMovesUsed());
    }

    @Test
    void testLevel8MateInThreeSolvedUsingHintsAndResetRestoresState() {
        PuzzleLevel level8 = PuzzleRepository.getByLevel(8).orElseThrow();
        PuzzleSession session = PuzzleSession.start(level8);

        for (int step = 1; step <= level8.maxMoves(); step++) {
            PuzzleSession.HintResult hint = session.getHint().orElseThrow();
            assertTrue(hint.forcedMate(), "Expected forced mate hint at step " + step);
            PuzzleSession.TurnOutcome outcome = session.playPlayerMove(hint.bestMove());
            assertTrue(outcome.accepted());
            if (step < level8.maxMoves()) {
                assertEquals(PuzzleSession.PuzzleState.IN_PROGRESS, outcome.state());
            } else {
                assertEquals(PuzzleSession.PuzzleState.SOLVED, outcome.state());
            }
        }
        assertEquals(3, session.getMovesUsed());
        assertEquals(3, session.getHintsUsed());

        session.reset();
        assertEquals(0, session.getMovesUsed());
        assertEquals(0, session.getHintsUsed());
        assertEquals(PuzzleSession.PuzzleState.IN_PROGRESS, session.getState());
        assertNull(session.getLastEvaluation());
        assertEquals(level8.fen(), session.getBoard().toFen(Color.WHITE));
    }

    @Test
    void testBoardRendererWithPuzzleInfoFitsAllTerminalSizes() {
        PuzzleLevel level5 = PuzzleRepository.getByLevel(5).orElseThrow();
        PuzzleSession session = PuzzleSession.start(level5);
        BoardRenderer.PuzzleInfo info = session.toPuzzleInfo();

        BoardRenderer.Layout xxl = BoardRenderer.computeLayout(220, 64);
        assertEquals(7, xxl.cellHeight());
        assertEquals(15, xxl.cellWidth());

        int[][] sizes = {{50, 20}, {80, 24}, {90, 35}, {120, 36}, {180, 52}, {220, 64}};
        for (int[] size : sizes) {
            int w = size[0];
            int h = size[1];
            String rendered = BoardRenderer.render(
                    session.getBoard(),
                    Color.WHITE,
                    "Level 5 (Medium): White to move - checkmate in 2 moves",
                    false,
                    false,
                    w,
                    h,
                    info);

            assertTrue(rendered.contains("PUZZLE MODE"), "Missing puzzle title at " + w + "x" + h);
            assertTrue(rendered.contains("5/10"), "Missing level counter at " + w + "x" + h);
            assertTrue(rendered.contains("Checkmate"), "Missing mission at " + w + "x" + h);
            assertFalse(rendered.contains("Eval:"), "Eval row should be removed at " + w + "x" + h);
            String titleLine = java.util.Arrays.stream(rendered.split("\n"))
                    .filter(line -> line.contains("PUZZLE MODE"))
                    .findFirst()
                    .orElseThrow();
            assertFalse(titleLine.contains("♔"), "Panel title should not contain decorative king glyph");

            for (String line : rendered.split("\n")) {
                assertTrue(BoardRenderer.visibleLength(line) <= w,
                        "Line exceeded width " + w + " (actual " + BoardRenderer.visibleLength(line) + "): " + line);
            }
        }
    }

    @Test
    void testPieceArtSevenRowDimensions() {
        List<Piece> pieces = List.of(
                new King(Color.WHITE),
                new Queen(Color.WHITE),
                new Rook(Color.WHITE),
                new Bishop(Color.WHITE),
                new Knight(Color.WHITE),
                new Pawn(Color.WHITE));
        for (Piece piece : pieces) {
            for (int row = 0; row < 7; row++) {
                assertEquals(13, BoardRenderer.visibleLength(PieceArt.getSpriteLine(piece, 7, row)),
                        "Invalid 7-row sprite width for " + piece.getType() + " row " + row);
            }
        }
    }

    @Test
    void testMenuRendererFitsTerminalWidth() {
        int[][] sizes = {{50, 20}, {80, 24}, {120, 36}, {180, 50}};
        for (int[] size : sizes) {
            int w = size[0];
            int h = size[1];
            String mainMenu = MenuRenderer.renderMainMenu(false, w, h, null, false);
            assertTrue(mainMenu.contains("CHOOSE GAMEMODE"));
            assertTrue(mainMenu.contains("Single Player"));
            assertTrue(mainMenu.contains("Two Player"));
            assertTrue(mainMenu.contains("Puzzle Mode"));
            assertTrue(mainMenu.contains("Quit"));
            assertFalse(mainMenu.contains("CHESS CLI"));
            assertFalse(mainMenu.contains("♔"));
            assertFalse(mainMenu.contains("♚"));
            assertFalse(mainMenu.contains("╭"));
            for (String line : mainMenu.split("\n")) {
                assertTrue(MenuRenderer.visibleLength(line) <= w,
                        "Main menu line exceeded width " + w + ": " + line);
            }

            String levelMenu = MenuRenderer.renderPuzzleLevelSelect(
                    PuzzleRepository.getAll(), Set.of(1, 2), 3, false, w, h, null, false);
            assertTrue(levelMenu.contains("PUZZLE MODE"));
            assertTrue(levelMenu.contains("solved"));
            assertFalse(levelMenu.contains("♔"));
            for (String line : levelMenu.split("\n")) {
                assertTrue(MenuRenderer.visibleLength(line) <= w,
                        "Level menu line exceeded width " + w + ": " + line);
            }
        }
    }

    private static int countPieces(Board board) {
        int count = 0;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                if (board.getPiece(r, c) != null) {
                    count++;
                }
            }
        }
        return count;
    }
}
