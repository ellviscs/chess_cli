package chess.engine.ordering;

import chess.Board;
import chess.engine.api.MoveOrderer;
import chess.engine.model.EvaluatedMove;
import chess.engine.model.EvaluationScore;
import chess.engine.sort.InsertionSort;
import chess.model.Color;
import chess.model.Move;
import chess.model.PieceType;
import chess.pieces.Piece;

import java.util.*;

public class MoveOrdering implements MoveOrderer {
    private record ScoredMove(Move move, int score) {}
    private static final int MAX_PLY = 64;
    private final Move[][] killerMoves = new Move[MAX_PLY][2];
    private final int[][] history = new int[64][64];


    @Override
    public List<Move> orderMoves(Board board, List<Move> legalMoves, Color turn, Move ttBestMove, int ply) {
        if (board == null || legalMoves == null || turn == null || legalMoves.isEmpty()) return List.of();
        if (legalMoves.size() == 1) return legalMoves;

        List<ScoredMove> scoredMoves = new ArrayList<>();
        for (Move move : legalMoves) {
            if (move.equals(ttBestMove)) {
                scoredMoves.add(new ScoredMove(move, 1_000_000));
                continue;
            }

            Piece attacker = board.getPiece(move.from());
            int attackerValue =  attacker.getCentipawnValue();
            if (board.isCaptureMove(move)) {
                Piece defender = board.getPiece(move.to());
                if (board.isEnPassantMove(move)) {
                    int victimValue = 100;
                    int score = 100_000 + (10 * victimValue) - attackerValue;
                    scoredMoves.add(new ScoredMove(move, score));
                    continue;
                }
                int victimValue = defender.getCentipawnValue();
                if (move.isPromotion()) {
                    Optional<PieceType> promoType = PieceType.fromCode(move.promotion());
                    int promoValue = promoType.map(PieceType::centipawnValue).orElse(0);
                    int score = 100_000 + (10 * victimValue) - attackerValue + promoValue;
                    scoredMoves.add(new ScoredMove(move, score));
                    continue;
                }
                int score = 100_000 + (10 * victimValue) - attackerValue;
                scoredMoves.add(new ScoredMove(move, score));
                continue;
            }
            if (move.isPromotion()) {
                Optional<PieceType> promoType = PieceType.fromCode(move.promotion());
                int promoValue = promoType.map(PieceType::centipawnValue).orElse(0);
                int score = 95_000 + promoValue;
                scoredMoves.add(new ScoredMove(move, score));
                continue;
            }

            if (ply >= 0 && ply < MAX_PLY) {
                if (move.equals(killerMoves[ply][0])) {
                    scoredMoves.add(new ScoredMove(move, 80_000));
                    continue;
                }
                if (move.equals(killerMoves[ply][1])) {
                    scoredMoves.add(new ScoredMove(move, 70_000));
                    continue;
                }
            }
            int fromIdx = move.from().toSquareIndex();
            int toIdx = move.to().toSquareIndex();
            int historyScore = Math.min(history[fromIdx][toIdx], 60_000);
            scoredMoves.add(new ScoredMove(move, historyScore));

        }
        InsertionSort.sort(scoredMoves, Comparator.comparingInt(ScoredMove::score), false);
        List<Move> result = new ArrayList<>(scoredMoves.size());
        for (ScoredMove scored : scoredMoves) {
            result.add(scored.move());
        }
        return result;
    }

    @Override
    public void recordCutoff(Move move, int ply, int depth) {
        if (move == null || move.from() == null || move.to() == null) return;
        if (ply >= 0 && ply < MAX_PLY) {
            if (!move.equals(killerMoves[ply][0])) {
                killerMoves[ply][1] = killerMoves[ply][0];
                killerMoves[ply][0] = move;
            }
        }
        if (depth > 0) {
            int fromIdx = move.from().toSquareIndex();
            int toIdx = move.to().toSquareIndex();
            history[fromIdx][toIdx] = Math.min(history[fromIdx][toIdx] + depth * depth, 60_000);
        }
    }

    @Override
    public void clearHeuristics() {
        for (Move[] killerMove : killerMoves) {
            Arrays.fill(killerMove, null);
        }
        for (int[] a: history) {
            Arrays.fill(a, 0);
        }
    }

    private static int scoreRank(EvaluationScore s) {
        if (s == null) return Integer.MIN_VALUE;
        if (s.isMate()) {
            if (s.mateInPlies() >= 0) return 1_000_000 - s.mateInPlies();
            else return -1_000_000 - s.mateInPlies();
        }
        return s.centipawns();
    }

    @Override
    public List<EvaluatedMove> sortEvaluatedMoves(List<EvaluatedMove> moves) {
        if (moves == null || moves.isEmpty()) return List.of();
        if (moves.size() == 1) return moves;
        List<EvaluatedMove> sorted = new ArrayList<>(moves);
        InsertionSort.sort(sorted, Comparator.comparingInt(m -> scoreRank(m.score())), false);
        return sorted;
    }
}
