package chess.engine.search;

import chess.Board;
import chess.engine.api.*;
import chess.engine.eval.DefaultMoveQualityGrader;
import chess.engine.eval.HeuristicBoardEvaluator;
import chess.engine.graph.ArrayTranspositionTable;
import chess.engine.hash.ZobristHasher;
import chess.engine.model.*;
import chess.engine.ordering.MoveOrdering;
import chess.model.Color;
import chess.model.Move;
import chess.model.MoveUndo;

import java.util.*;

public class AlphaBetaSearchEngine implements ChessSearchEngine {
    private final BoardEvaluator evaluator;
    private final MoveOrderer moveOrderer;
    private final TranspositionTable transpositionTable;
    private final ZobristHash zobristHasher;
    private final MoveQualityGrader moveQualityGrader;

    private static final int MAX_QUIESCENCE_DEPTH = 6;
    private static final int INF = 1_000_000;
    private static final int MATE_THRESHOLD = EvaluationScore.MATE_SCORE - 1_000;


    public AlphaBetaSearchEngine() {
        this.evaluator = new HeuristicBoardEvaluator();
        this.moveOrderer = new MoveOrdering();
        this.transpositionTable = new ArrayTranspositionTable();
        this.zobristHasher = new ZobristHasher();
        this.moveQualityGrader = new DefaultMoveQualityGrader();
    }

    public AlphaBetaSearchEngine(BoardEvaluator evaluator,
                                 MoveOrderer moveOrderer,
                                 TranspositionTable transpositionTable,
                                 ZobristHash zobristHasher,
                                 MoveQualityGrader moveQualityGrader) {
        this.evaluator = evaluator;
        this.moveOrderer = moveOrderer;
        this.transpositionTable = transpositionTable;
        this.zobristHasher = zobristHasher;
        this.moveQualityGrader = moveQualityGrader;
    }

    private static class SearchContext {
        final SearchConfig config;
        final long deadlineNanos;
        boolean timeUp = false;
        boolean allowTimeout = false;
        long nodesVisited = 0;
        long alphaBetaCutoffs = 0;
        long transpositionHits = 0;

        SearchContext(SearchConfig config) {
            this.config = config;
            this.deadlineNanos = config.timeLimitMs() > 0
                    ? System.nanoTime() + config.timeLimitMs() * 1_000_000L
                    : Long.MAX_VALUE;
        }

        void checkTime() {
            if (allowTimeout && !timeUp && (nodesVisited & 2047) == 0 && System.nanoTime() >= deadlineNanos) {
                timeUp = true;
            }
        }
    }

    private int negamax(Board board, Color turn, int depth, int alpha, int beta, int ply, SearchContext ctx){
        ctx.nodesVisited++;
        ctx.checkTime();
        if (ctx.timeUp) {
            return 0;
        }

        int origAlpha = alpha;
        long key = 0L;
        Move ttMove = null;

        // 1. Transposition Table PROBE
        if (ctx.config.useTransposition()) {
            key = zobristHasher.hash(board, turn);
            Optional<TranspositionEntry> ttHit = transpositionTable.probe(key);
            if (ttHit.isPresent()) {
                TranspositionEntry entry = ttHit.get();
                ttMove = entry.bestMove(); // tetap pakai bestMove untuk Move Ordering

                // Hanya pakai ulang skor cache jika depth mencukupi dan bukan skor mate
                if (entry.depth() >= depth && Math.abs(entry.score()) < MATE_THRESHOLD) {
                    ctx.transpositionHits++;
                    if (entry.boundType() == BoundType.EXACT) {
                        return entry.score();
                    } else if (entry.boundType() == BoundType.LOWER_BOUND) {
                        alpha = Math.max(alpha, entry.score());
                    } else if (entry.boundType() == BoundType.UPPER_BOUND) {
                        beta = Math.min(beta, entry.score());
                    }
                    if (alpha >= beta) {
                        ctx.alphaBetaCutoffs++;
                        return entry.score();
                    }
                }
            }
        }

        // 2. Terminal Node (Checkmate / Stalemate)
        List<Move> legalMoves = board.getLegalMoves(turn);
        if (legalMoves.isEmpty()) {
            if (board.isInCheck(turn)) {
                return -(EvaluationScore.MATE_SCORE - ply);
            }
            return 0; // Stalemate
        }

        // 3. Leaf Node (batas depth tercapai)
        if (depth <= 0) {
            if (ctx.config.useQuiescence()) {
                return quiescence(board, turn, alpha, beta, ply, 0, ctx);
            }
            return evaluator.evaluate(board, turn);
        }

        // 4. Move Ordering & Alpha-Beta Search
        List<Move> ordered = moveOrderer.orderMoves(board, legalMoves, turn, ttMove, ply);
        int bestScore = -INF;
        Move bestMove = null;

        for (Move move : ordered) {
            boolean isQuiet = !board.isCaptureMove(move) && !move.isPromotion();
            MoveUndo undo = board.makeMoveFast(move, turn);
            int score = -negamax(board, turn.opposite(), depth - 1, -beta, -alpha, ply + 1, ctx);
            board.unmakeMove(undo);

            if (ctx.timeUp) {
                return 0;
            }
            if (score > bestScore) {
                bestScore = score;
                bestMove = move;
            }
            if (score > alpha) {
                alpha = score;
            }
            if (alpha >= beta) {
                ctx.alphaBetaCutoffs++;
                if (isQuiet) {
                    moveOrderer.recordCutoff(move, ply, depth);
                }
                break; // Beta-Cutoff
            }
        }

        // 5. Transposition Table STORE (tetap simpan bestMove walau skor mate agar PV bisa diekstrak!)
        if (ctx.config.useTransposition() && !ctx.timeUp && bestMove != null) {
            BoundType bound;
            if (bestScore <= origAlpha) {
                bound = BoundType.UPPER_BOUND;
            } else if (bestScore >= beta) {
                bound = BoundType.LOWER_BOUND;
            } else {
                bound = BoundType.EXACT;
            }
            transpositionTable.store(new TranspositionEntry(key, depth, bestScore, bound, bestMove));
        }

        return bestScore;
    }

    private int quiescence(Board board, Color turn, int alpha, int beta, int ply, int qDepth, SearchContext ctx){
        ctx.nodesVisited++;
        ctx.checkTime();
        if(ctx.timeUp) return 0;
        int standPat = evaluator.evaluate(board, turn);
        if (standPat >= beta) return beta;
        if (standPat > alpha) alpha = standPat;
        if (qDepth >= MAX_QUIESCENCE_DEPTH) return standPat;

        List<Move> forcingMoves = board.getCaptureAndCheckMoves(turn);
        List<Move> captures = new ArrayList<>();
        for (Move move : forcingMoves) {
            if (board.isCaptureMove(move) || move.isPromotion()) {
                captures.add(move);
            }
        }
        if (captures.isEmpty()) {
            return alpha;
        }

        List<Move> ordered = moveOrderer.orderMoves(board, captures, turn, null, ply);
        for (Move move : ordered) {
            MoveUndo undo = board.makeMoveFast(move, turn);
            int score = -quiescence(board, turn.opposite(), -beta, -alpha, ply + 1, qDepth + 1, ctx);
            board.unmakeMove(undo);

            if (ctx.timeUp) {
                return 0;
            }
            if (score >= beta) {
                ctx.alphaBetaCutoffs++;
                return beta;
            }
            if (score > alpha) {
                alpha = score;
            }
        }

        return alpha;
    }

    private static EvaluationScore toEvaluationScore(int rawScore) {
        if (rawScore >= MATE_THRESHOLD) {
            return EvaluationScore.mateIn(EvaluationScore.MATE_SCORE - rawScore);
        }
        if (rawScore <= -MATE_THRESHOLD) {
            return EvaluationScore.mateIn(-(EvaluationScore.MATE_SCORE + rawScore));
        }
        return EvaluationScore.ofCentipawns(rawScore);
    }

    /** Membalik skor hasil balasan lawan ke sudut pandang pemain (sebelum pemain melangkah, +1 ply). */
    private static EvaluationScore negateAndShiftScore(EvaluationScore opponentScore) {
        if (opponentScore.isMate()) {
            int oppPlies = opponentScore.mateInPlies();
            if (oppPlies > 0) {
                return EvaluationScore.mateIn(-(oppPlies + 1)); // lawan memaksa mate -> pemain kalah mate
            }
            return EvaluationScore.mateIn(Math.abs(oppPlies) + 1); // lawan kena mate -> pemain menang mate
        }
        return EvaluationScore.ofCentipawns(-opponentScore.centipawns());
    }

    /** Melacak garis langkah terbaik (PV) dari Transposition Table dengan proteksi loop & legalitas. */
    private List<Move> extractPv(Board board, Color sideToMove, Move firstMove, int maxLength) {
        List<Move> pv = new ArrayList<>();
        if (firstMove == null || maxLength <= 0) {
            return pv;
        }

        List<MoveUndo> undos = new ArrayList<>();
        Set<Long> visitedKeys = new HashSet<>();
        Color turn = sideToMove;
        Move currentMove = firstMove;

        try {
            while (currentMove != null && pv.size() < maxLength) {
                if (!board.isLegalMove(currentMove, turn)) {
                    break;
                }
                long key = zobristHasher.hash(board, turn);
                if (!visitedKeys.add(key)) {
                    break; // cegah siklus pengulangan
                }

                pv.add(currentMove);
                undos.add(board.makeMoveFast(currentMove, turn));
                turn = turn.opposite();

                long nextKey = zobristHasher.hash(board, turn);
                currentMove = transpositionTable.probe(nextKey)
                        .map(TranspositionEntry::bestMove)
                        .orElse(null);
            }
        } finally {
            for (int i = undos.size() - 1; i >= 0; i--) {
                board.unmakeMove(undos.get(i));
            }
        }
        return pv;
    }

    @Override
    public SearchResult searchBestMove(Board board, Color sideToMove, SearchConfig config) {
        if (board == null || sideToMove == null) {
            throw new IllegalArgumentException("Board dan sideToMove tidak boleh null");
        }
        SearchConfig effectiveConfig = (config != null) ? config : SearchConfig.defaultPuzzle();
        long startNanos = System.nanoTime();

        Board searchBoard = board.copyForSearch();
        List<Move> legalMoves = searchBoard.getLegalMoves(sideToMove);

        // Posisi sudah selesai (Checkmate atau Stalemate)
        if (legalMoves.isEmpty()) {
            EvaluationScore terminal = searchBoard.isInCheck(sideToMove)
                    ? new EvaluationScore(-EvaluationScore.MATE_SCORE, 0)
                    : EvaluationScore.ofCentipawns(0);
            return new SearchResult(null, null, terminal, List.of(), List.of(), 0, 1, 0, 0, 0);
        }

        // Siapkan SAN untuk semua langkah legal di root sekali saja
        Map<Move, String> sanMap = new HashMap<>();
        for (Move move : legalMoves) {
            sanMap.put(move, searchBoard.toSan(move, sideToMove));
        }

        moveOrderer.clearHeuristics();
        SearchContext ctx = new SearchContext(effectiveConfig);
        int maxDepth = Math.max(1, effectiveConfig.maxDepth());

        Move bestMoveOverall = legalMoves.get(0);
        EvaluationScore bestScoreOverall = EvaluationScore.ofCentipawns(0);
        List<Move> bestPvOverall = List.of(bestMoveOverall);
        List<EvaluatedMove> bestRankedOverall = List.of();
        int depthReached = 0;

        // Iterative Deepening DFS: depth = 1 .. maxDepth
        for (int currentDepth = 1; currentDepth <= maxDepth; currentDepth++) {
            ctx.allowTimeout = (currentDepth > 1); // depth 1 wajib selesai penuh
            List<Move> orderedRoot = moveOrderer.orderMoves(searchBoard, legalMoves, sideToMove, bestMoveOverall, 0);

            int alpha = -INF;
            int beta = INF;
            int iterBestRaw = -INF;
            Move iterBestMove = null;
            List<EvaluatedMove> iterEvaluated = new ArrayList<>(orderedRoot.size());

            for (Move move : orderedRoot) {
                MoveUndo undo = searchBoard.makeMoveFast(move, sideToMove);
                int score = -negamax(searchBoard, sideToMove.opposite(), currentDepth - 1, -beta, -alpha, 1, ctx);
                searchBoard.unmakeMove(undo);

                if (ctx.timeUp) {
                    break;
                }

                if (score > iterBestRaw) {
                    iterBestRaw = score;
                    iterBestMove = move;
                }
                if (score > alpha) {
                    alpha = score;
                }

                EvaluationScore evalScore = toEvaluationScore(score);
                List<Move> movePv = extractPv(searchBoard, sideToMove, move, currentDepth);
                iterEvaluated.add(new EvaluatedMove(move, sanMap.get(move), evalScore, movePv));
            }

            // Jika waktu habis di tengah depth >= 2, buang hasil parsial dan pakai hasil depth sebelumnya
            if (ctx.timeUp) {
                break;
            }

            if (effectiveConfig.useTransposition() && iterBestMove != null) {
                long rootKey = zobristHasher.hash(searchBoard, sideToMove);
                transpositionTable.store(new TranspositionEntry(
                        rootKey, currentDepth, iterBestRaw, BoundType.EXACT, iterBestMove));
            }

            bestMoveOverall = iterBestMove;
            bestScoreOverall = toEvaluationScore(iterBestRaw);
            bestPvOverall = extractPv(searchBoard, sideToMove, bestMoveOverall, currentDepth);
            bestRankedOverall = moveOrderer.sortEvaluatedMoves(iterEvaluated);
            depthReached = currentDepth;

            // Sudah menemukan forced winning mate -> berhenti lebih awal
            if (iterBestRaw >= MATE_THRESHOLD) {
                break;
            }
        }

        long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
        return new SearchResult(
                bestMoveOverall,
                sanMap.get(bestMoveOverall),
                bestScoreOverall,
                bestPvOverall,
                bestRankedOverall,
                depthReached,
                ctx.nodesVisited,
                ctx.alphaBetaCutoffs,
                ctx.transpositionHits,
                elapsedMs
        );
    }

    @Override
    public PuzzleMoveEvaluation evaluatePlayerMove(Board board, Color playerColor, Move playerMove, SearchConfig config) {
        if (board == null || playerColor == null || playerMove == null) {
            throw new IllegalArgumentException("Board, playerColor, dan playerMove tidak boleh null");
        }
        SearchConfig effectiveConfig = (config != null) ? config : SearchConfig.defaultPuzzle();

        // 1. Cari langkah terbaik menurut engine sebelum pemain melangkah
        SearchResult beforeResult = searchBestMove(board, playerColor, effectiveConfig);
        EvaluationScore beforeScore = beforeResult.bestScore();
        String playerMoveSan = board.toSan(playerMove, playerColor);

        // 2. Simulasikan langkah pemain pada papan salinan
        Board afterBoard = board.copyForSearch();
        afterBoard.makeMoveFast(playerMove, playerColor);
        Color opponent = playerColor.opposite();

        EvaluationScore afterScore;
        Move bestOpponentReply = null;
        String bestOpponentReplySan = null;
        List<Move> refutationLine = List.of();

        // 3. Evaluasi posisi setelah langkah pemain (langsung cek skakmat/stalemate atau cari balasan lawan)
        if (afterBoard.isCheckmate(opponent)) {
            afterScore = EvaluationScore.mateIn(1);
        } else if (afterBoard.isStalemate(opponent)) {
            afterScore = EvaluationScore.ofCentipawns(0);
        } else {
            SearchConfig replyConfig = new SearchConfig(
                    Math.max(1, effectiveConfig.maxDepth() - 1),
                    effectiveConfig.timeLimitMs(),
                    effectiveConfig.useQuiescence(),
                    effectiveConfig.useTransposition()
            );
            SearchResult replyResult = searchBestMove(afterBoard, opponent, replyConfig);
            afterScore = negateAndShiftScore(replyResult.bestScore());
            bestOpponentReply = replyResult.bestMove();
            bestOpponentReplySan = replyResult.bestMoveSan();
            refutationLine = replyResult.principalVariation();
        }

        // 4. Nilai kualitas langkah menggunakan MoveQualityGrader (Tim 2)
        int cpl = moveQualityGrader.computeCentipawnLoss(beforeScore, afterScore);
        MoveGrade grade = moveQualityGrader.classify(beforeScore, afterScore);
        boolean solvesStep = (grade == MoveGrade.BEST) || playerMove.equals(beforeResult.bestMove());

        return new PuzzleMoveEvaluation(
                playerMove,
                playerMoveSan,
                grade,
                solvesStep,
                cpl,
                beforeScore,
                afterScore,
                beforeResult.bestMove(),
                beforeResult.bestMoveSan(),
                bestOpponentReply,
                bestOpponentReplySan,
                refutationLine
        );
    }

    @Override
    public Optional<List<Move>> findForcedMate(Board board, Color attacker, int maxMoves) {
        if (board == null || attacker == null || maxMoves <= 0) {
            return Optional.empty();
        }
        int maxPlies = 2 * maxMoves - 1; // Mate in 1 = 1 ply, Mate in 2 = 3 ply, Mate in 3 = 5 ply
        SearchConfig mateConfig = new SearchConfig(maxPlies, 5_000L, false, true);

        SearchResult result = searchBestMove(board, attacker, mateConfig);
        EvaluationScore score = result.bestScore();

        if (result.bestMove() != null
                && score.isMate()
                && score.mateInPlies() > 0
                && score.mateInPlies() <= maxPlies) {
            return Optional.of(result.principalVariation());
        }
        return Optional.empty();
    }
}
