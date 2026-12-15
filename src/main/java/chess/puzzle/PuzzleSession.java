package chess.puzzle;

import chess.Board;
import chess.engine.api.ChessSearchEngine;
import chess.engine.model.PuzzleMoveEvaluation;
import chess.engine.model.SearchConfig;
import chess.engine.model.SearchResult;
import chess.engine.search.AlphaBetaSearchEngine;
import chess.model.Color;
import chess.model.Move;
import chess.notation.FenCodec;
import chess.ui.BoardRenderer;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Mengelola state permainan satu sesi puzzle catur: validasi langkah pemain,
 * evaluasi kualitas langkah menggunakan engine, balasan otomatis lawan,
 * sistem petunjuk (hint), dan pengecekan status menang/gagal.
 */
public final class PuzzleSession {

    private static final long SEARCH_TIME_LIMIT_MS = 3_000L;

    public enum PuzzleState {
        IN_PROGRESS,
        SOLVED,
        FAILED_OUT_OF_MOVES,
        FAILED_STALEMATE,
        FAILED_CHECKMATED;

        public boolean isTerminal() {
            return this != IN_PROGRESS;
        }

        public boolean isSolved() {
            return this == SOLVED;
        }
    }

    public record TurnOutcome(
            boolean accepted,
            String error,
            String playerMoveSan,
            String aiReplySan,
            PuzzleMoveEvaluation evaluation,
            PuzzleState state) {
    }

    public record HintResult(
            Move bestMove,
            String bestMoveSan,
            List<String> pvSan,
            boolean forcedMate) {
    }

    private final PuzzleLevel level;
    private final boolean ownsDefaultEngine;
    private ChessSearchEngine engine;
    private Board board;
    private Color playerColor;
    private Color opponentColor;
    private int movesUsed;
    private int hintsUsed;
    private PuzzleState state;
    private PuzzleMoveEvaluation lastEvaluation;
    private String lastAiReplySan;

    private PuzzleSession(PuzzleLevel level, ChessSearchEngine engine, boolean ownsDefaultEngine) {
        this.level = Objects.requireNonNull(level, "level");
        this.engine = Objects.requireNonNull(engine, "engine");
        this.ownsDefaultEngine = ownsDefaultEngine;
        initBoardState();
    }

    public static PuzzleSession start(PuzzleLevel level) {
        return new PuzzleSession(level, new AlphaBetaSearchEngine(), true);
    }

    public static PuzzleSession start(PuzzleLevel level, ChessSearchEngine engine) {
        return new PuzzleSession(level, engine, false);
    }

    private void initBoardState() {
        FenCodec.FenPosition fenPos = level.loadPosition();
        this.board = fenPos.board();
        this.playerColor = fenPos.sideToMove();
        this.opponentColor = playerColor.opposite();
        this.movesUsed = 0;
        this.hintsUsed = 0;
        this.state = PuzzleState.IN_PROGRESS;
        this.lastEvaluation = null;
        this.lastAiReplySan = null;
    }

    /**
     * Mengembalikan papan ke posisi awal level dan mereset seluruh progres sesi.
     */
    public void reset() {
        if (ownsDefaultEngine) {
            this.engine = new AlphaBetaSearchEngine();
        }
        initBoardState();
    }

    /**
     * Menjalankan satu giliran pemain di mode puzzle, mengevaluasi langkah,
     * dan mengeksekusi balasan AI jika puzzle belum berakhir.
     */
    public TurnOutcome playPlayerMove(Move playerMove) {
        if (state != PuzzleState.IN_PROGRESS) {
            return new TurnOutcome(false, "Puzzle has already ended.", null, null, lastEvaluation, state);
        }

        Optional<String> validationError = board.validateMove(playerMove, playerColor);
        if (validationError.isPresent()) {
            return new TurnOutcome(false, validationError.get(), null, null, lastEvaluation, state);
        }

        int remainingMoves = Math.max(1, level.maxMoves() - movesUsed);
        int evalDepth = Math.max(level.minimaxDepth(), 2 * remainingMoves - 1);
        SearchConfig evalConfig = new SearchConfig(evalDepth, SEARCH_TIME_LIMIT_MS, false, true);

        PuzzleMoveEvaluation eval = engine.evaluatePlayerMove(board, playerColor, playerMove, evalConfig);

        Optional<String> moveError = board.makeMove(playerMove, playerColor);
        if (moveError.isPresent()) {
            return new TurnOutcome(false, moveError.get(), null, null, lastEvaluation, state);
        }

        movesUsed++;
        List<String> history = board.getMoveHistory();
        String playerMoveSan = history.get(history.size() - 1);
        this.lastEvaluation = eval;
        this.lastAiReplySan = null;

        if (board.isCheckmate(opponentColor)) {
            this.state = PuzzleState.SOLVED;
            return new TurnOutcome(true, null, playerMoveSan, null, eval, state);
        }
        if (board.isStalemate(opponentColor)) {
            this.state = PuzzleState.FAILED_STALEMATE;
            return new TurnOutcome(true, null, playerMoveSan, null, eval, state);
        }
        if (movesUsed >= level.maxMoves()) {
            this.state = PuzzleState.FAILED_OUT_OF_MOVES;
            return new TurnOutcome(true, null, playerMoveSan, null, eval, state);
        }

        Move aiReply = eval.bestOpponentReply();
        if (aiReply == null || !board.isLegalMove(aiReply, opponentColor)) {
            SearchConfig replyConfig = new SearchConfig(level.minimaxDepth(), SEARCH_TIME_LIMIT_MS, false, true);
            SearchResult fallback = engine.searchBestMove(board, opponentColor, replyConfig);
            aiReply = fallback != null ? fallback.bestMove() : null;
        }

        String aiReplySan = null;
        if (aiReply != null) {
            Optional<String> replyError = board.makeMove(aiReply, opponentColor);
            if (replyError.isEmpty()) {
                List<String> updatedHistory = board.getMoveHistory();
                aiReplySan = updatedHistory.get(updatedHistory.size() - 1);
                this.lastAiReplySan = aiReplySan;
            }
        }

        if (board.isCheckmate(playerColor)) {
            this.state = PuzzleState.FAILED_CHECKMATED;
        } else if (board.isStalemate(playerColor)) {
            this.state = PuzzleState.FAILED_STALEMATE;
        }

        return new TurnOutcome(true, null, playerMoveSan, aiReplySan, eval, state);
    }

    /**
     * Meminta petunjuk langkah terbaik dari engine pada posisi saat ini.
     */
    public Optional<HintResult> getHint() {
        if (state != PuzzleState.IN_PROGRESS) {
            return Optional.empty();
        }

        int remainingMoves = Math.max(1, level.maxMoves() - movesUsed);
        Optional<List<Move>> forcedMate = engine.findForcedMate(board, playerColor, remainingMoves);
        if (forcedMate.isPresent() && !forcedMate.get().isEmpty()) {
            List<Move> pv = forcedMate.get();
            List<String> pvSan = convertPvToSan(pv);
            hintsUsed++;
            return Optional.of(new HintResult(pv.get(0), pvSan.get(0), pvSan, true));
        }

        int depth = Math.max(level.minimaxDepth(), 2 * remainingMoves - 1);
        SearchConfig config = new SearchConfig(depth, SEARCH_TIME_LIMIT_MS, false, true);
        SearchResult result = engine.searchBestMove(board, playerColor, config);
        if (result == null || result.bestMove() == null) {
            return Optional.empty();
        }

        List<Move> pv = result.principalVariation().isEmpty()
                ? List.of(result.bestMove())
                : result.principalVariation();
        List<String> pvSan = convertPvToSan(pv);
        String bestSan = pvSan.isEmpty() ? result.bestMoveSan() : pvSan.get(0);
        hintsUsed++;
        return Optional.of(new HintResult(result.bestMove(), bestSan, pvSan, false));
    }

    private List<String> convertPvToSan(List<Move> pv) {
        List<String> pvSan = new ArrayList<>(pv.size());
        Board sim = board.copyForSearch();
        Color turn = playerColor;
        for (Move move : pv) {
            if (!sim.isLegalMove(move, turn)) {
                break;
            }
            String baseSan = sim.toSan(move, turn);
            sim.makeMoveFast(move, turn);
            Color nextTurn = turn.opposite();
            String suffix = "";
            if (sim.isCheckmate(nextTurn)) {
                suffix = "#";
            } else if (sim.isInCheck(nextTurn)) {
                suffix = "+";
            }
            pvSan.add(baseSan + suffix);
            turn = nextTurn;
        }
        return List.copyOf(pvSan);
    }

    /**
     * Mengonversi status puzzle saat ini menjadi metadata HUD untuk {@link BoardRenderer}.
     */
    public BoardRenderer.PuzzleInfo toPuzzleInfo() {
        String feedback = null;
        if (lastEvaluation != null) {
            feedback = lastEvaluation.grade().name() + " (CPL " + lastEvaluation.centipawnLoss() + ")";
        }
        return new BoardRenderer.PuzzleInfo(
                level.level(),
                PuzzleRepository.totalLevels(),
                level.category().displayName(),
                level.mission(),
                level.description(),
                movesUsed,
                level.maxMoves(),
                level.minimaxDepth(),
                feedback
        );
    }

    public PuzzleLevel getLevel() {
        return level;
    }

    public Board getBoard() {
        return board;
    }

    public Color getPlayerColor() {
        return playerColor;
    }

    public int getMovesUsed() {
        return movesUsed;
    }

    public int getRemainingMoves() {
        return Math.max(0, level.maxMoves() - movesUsed);
    }

    public int getHintsUsed() {
        return hintsUsed;
    }

    public PuzzleState getState() {
        return state;
    }

    public PuzzleMoveEvaluation getLastEvaluation() {
        return lastEvaluation;
    }

    public String getLastAiReplySan() {
        return lastAiReplySan;
    }
}
