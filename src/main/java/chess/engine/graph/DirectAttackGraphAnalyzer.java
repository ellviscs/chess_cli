package chess.engine.graph;

import chess.Board;
import chess.engine.api.AttackGraphAnalyzer;
import chess.engine.model.AttackGraph;
import chess.engine.sort.InsertionSort;
import chess.model.Color;
import chess.model.PieceType;
import chess.model.Position;
import chess.pieces.Piece;

import java.util.*;

public class DirectAttackGraphAnalyzer implements AttackGraphAnalyzer {
    private static final int BOARD_SIZE = 8;

    private static final int[][] KNIGHT_DELTAS = {
            {-2, -1}, {-2, 1}, {-1, -2}, {-1, 2},
            {1, -2}, {1, 2}, {2, -1}, {2, 1}
    };

    private static final int[][] ORTHOGONAL_DIRS = {
            {-1, 0}, {1, 0}, {0, -1}, {0, 1}
    };

    private static final int[][] DIAGONAL_DIRS = {
            {-1, -1}, {-1, 1}, {1, -1}, {1, 1}
    };

    private static final int[][] WHITE_PAWN_DIRS = {
            {-1, -1}, {-1, 1}
    };

    private static final int[][] BLACK_PAWN_DIRS = {
            {1, -1}, {1, 1}
    };

    private static final int[][] ALL_DIRS = {
            {-1, 0}, {1, 0}, {0, -1}, {0, 1},
            {-1, -1}, {-1, 1}, {1, -1}, {1, 1}
    };

    /**
     * This Method is used as a helper to generate attackedBy and defendedBy
     */

    private void generateAttackedAndDefended(Map<Position, Set<Position>> attacksFrom, Position from, Map<Position, Set<Position>> attackedBy, Board board, Map<Position, Set<Position>> defendedBy) {
        Set<Position> targets = attacksFrom.get(from);
        Piece attacker = board.getPiece(from);
        for (Position target: targets) {
            Piece targetPiece = board.getPiece(target);
            if(targetPiece == null || targetPiece.getColor() != attacker.getColor()) {
                if (!attackedBy.containsKey(target)) {
                    attackedBy.put(target, new HashSet<>());
                }
                attackedBy.get(target).add(from);
                continue;
            }
            if (!defendedBy.containsKey(target)) {
                defendedBy.put(target, new HashSet<>());
            }
            defendedBy.get(target).add(from);
        }
    }

    private void generateAttacksFrom(boolean oneStep, Map<Position, Set<Position>> attacksFrom, Position from, int[][] deltas, Board board) {
        Set<Position> targets = new HashSet<>();
        for (int[] d : deltas) {
            int r = from.row() + d[0];
            int c = from.col() + d[1];
            if(oneStep) {
                if (r >= 0 && r < BOARD_SIZE && c >= 0 && c < BOARD_SIZE) {
                    targets.add(Position.of(r, c));
                }
            } else {
                while (r >= 0 && r < BOARD_SIZE && c >= 0 && c < BOARD_SIZE) {
                    targets.add(Position.of(r, c));
                    if (board.getPiece(r, c) != null) {
                        break;
                    }
                    r += d[0];
                    c += d[1];
                }
            }
        }
        attacksFrom.put(from, targets);
    }

    private void detectPins(Board board, Position from, int[][] dirs, Set<Position> pinnedPieces) {
        Piece attacker = board.getPiece(from);
        for (int[] dir : dirs) {
            Position candidate = null;
            int r = from.row() + dir[0];
            int c = from.col() + dir[1];
            while (r >= 0 && r < BOARD_SIZE && c >= 0 && c < BOARD_SIZE) {
                Piece current = board.getPiece(r, c);
                if (current == null) {
                    r += dir[0];
                    c += dir[1];
                    continue;
                }
                if (candidate == null) {
                    if (current.getColor() == attacker.getColor() || current.getType() == PieceType.KING) break;
                    candidate = Position.of(r, c);
                    r += dir[0];
                    c += dir[1];
                    continue;
                }

                if (current.getColor() != attacker.getColor() && current.getType() == PieceType.KING) {
                    pinnedPieces.add(candidate);
                }
                break;
            }
        }
    }

    /**
     * Normally King don't have a Value. But in some case, we need to make king value much bigger so
     * it's feel like losing King is really a bad idea. For example in fork between King and Rook, if
     * Rook value is 50 and King is 0, the engine will suggest to leave the King and save the Rook so
     * this part is use to make sure that situation never happen.
     * The King value is 0 so when a King can take something, it can be prioritize even if it is a bad
     * idea.
     */

    private int exchangeValue(Piece p) {
        if (p.getType() != PieceType.KING) return p.getCentipawnValue();
        return 20_000;
    }

    @Override
    public AttackGraph build(Board board) {
        Map<Position, Set<Position>> attacksFrom = new HashMap<>();
        Map<Position, Set<Position>> attackedBy = new HashMap<>();
        Map<Position, Set<Position>> defendedBy = new HashMap<>();
        Set<Position> pinnedPieces = new HashSet<>();
        Set<Position> hangingPieces = new HashSet<>();
        Map<Position, Set<Position>> forkTargets = new HashMap<>();

        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) {
                Piece piece = board.getPiece(row, col);
                if (piece == null) continue;
                Position from = Position.of(row, col);
                switch (piece.getType()) {
                    case PAWN -> {
                        if (piece.getColor() == Color.WHITE) generateAttacksFrom(true, attacksFrom, from, WHITE_PAWN_DIRS, board);
                        else generateAttacksFrom(true, attacksFrom, from, BLACK_PAWN_DIRS, board);
                    }
                    case KNIGHT -> generateAttacksFrom(true, attacksFrom, from, KNIGHT_DELTAS, board);
                    case BISHOP -> generateAttacksFrom(false, attacksFrom, from, DIAGONAL_DIRS, board);
                    case ROOK -> generateAttacksFrom(false, attacksFrom, from, ORTHOGONAL_DIRS, board);
                    case QUEEN -> generateAttacksFrom(false, attacksFrom, from, ALL_DIRS, board);
                    case KING -> generateAttacksFrom(true, attacksFrom, from, ALL_DIRS, board);
                }
                generateAttackedAndDefended(attacksFrom, from, attackedBy, board, defendedBy);
            }
        }

        for (Position position : attacksFrom.keySet()) {
            Piece piece = board.getPiece(position);
            if (piece.getType() == PieceType.KING) continue;
            Set<Position> attackers = attackedBy.getOrDefault(position, Set.of());
            Set<Position> defenders = defendedBy.getOrDefault(position, Set.of());
            if (attackers.isEmpty()) continue;
            if (defenders.isEmpty()) {
                hangingPieces.add(position);
                continue;
            }
            for (Position attackerPos : attackers) {
                if (exchangeValue(board.getPiece(attackerPos)) < exchangeValue(piece)) {
                    hangingPieces.add(position);
                    break;
                }
            }
        }

        for (Position position : attacksFrom.keySet()) {
            Piece piece = board.getPiece(position);
            switch (piece.getType()) {
                case BISHOP -> detectPins(board, position, DIAGONAL_DIRS, pinnedPieces);
                case ROOK -> detectPins(board, position, ORTHOGONAL_DIRS, pinnedPieces);
                case QUEEN -> detectPins(board, position, ALL_DIRS, pinnedPieces);
            }
        }

        for (Position from : attacksFrom.keySet()) {
            Set<Position> valuableTargets = new HashSet<>();
            Piece attacker = board.getPiece(from);
            for (Position to : attacksFrom.get(from)) {
                Piece victim = board.getPiece(to);
                if (victim == null || victim.getColor() == attacker.getColor()) continue;
                if (victim.getType() == PieceType.KING
                        || exchangeValue(victim) > exchangeValue(attacker)
                        || defendedBy.getOrDefault(to, Set.of()).isEmpty()
                ) valuableTargets.add(to);
            }
            if (valuableTargets.size() >= 2) forkTargets.put(from, valuableTargets);
        }

        return new AttackGraph(attacksFrom, attackedBy, defendedBy, pinnedPieces, hangingPieces, forkTargets);
    }

    @Override
    public int knightShortestPath(Position from, Position to) {
        if (from == null || to == null || !from.isValid() || !to.isValid()) return -1;
        if (from.equals(to)) return 0;
        boolean[][] visited = new boolean[BOARD_SIZE][BOARD_SIZE];
        Queue<Position> queue = new ArrayDeque<>();

        visited[from.row()][from.col()] = true;
        queue.add(from);
        int steps = 0;

        while (!queue.isEmpty()) {
            int levelSize = queue.size();
            steps++;
            for (int i = 0; i < levelSize; i++) {
                Position cur = queue.poll();
                for (int[] delta : KNIGHT_DELTAS) {
                    int r = cur.row() + delta[0];
                    int c = cur.col() + delta[1];
                    if (r < 0 || r >= BOARD_SIZE || c < 0 || c >= BOARD_SIZE || visited[r][c]) continue;
                    Position next = Position.of(r, c);
                    if (next.equals(to)) return steps;
                    visited[r][c] = true;
                    queue.add(next);
                }
            }
        }
        return -1;
    }

    private int getPieceWeight(Piece p) {
        return switch (p.getType()){
            case ROOK -> 30;
            case QUEEN -> 50;
            case KING -> 5;
            case PAWN -> 10;
            case BISHOP -> 20;
            case KNIGHT -> 20;
        };
    }

    @Override
    public int kingZoneAttackWeight(AttackGraph graph, Board board, Color defender) {
        if (graph == null || board == null || defender == null) return 0;
        Position kingPosition = board.findKingPosition(defender);
        if (kingPosition == null) return 0;
        int weight = 0;
        for (int[] dir : ALL_DIRS) {
            int r = kingPosition.row() + dir[0];
            int c = kingPosition.col() + dir[1];
            if (r < 0 || r >= BOARD_SIZE || c < 0 || c >= BOARD_SIZE) continue;
            Piece piece = board.getPiece(r, c);

            if (piece == null) {
                for (Position pos : graph.attackedBy().getOrDefault(Position.of(r, c), Set.of())) {
                    Piece p = board.getPiece(pos);
                    if (p.getColor() == defender) continue;
                    weight += getPieceWeight(p);
                }
                continue;
            }
            if (piece.getColor() == defender) {
                for (Position pos : graph.attackedBy().getOrDefault(Position.of(r, c), Set.of())) {
                    Piece p = board.getPiece(pos);
                    weight += getPieceWeight(p);
                }
                continue;
            }
            if (piece.getColor() != defender) {
                for (Position pos : graph.defendedBy().getOrDefault(Position.of(r, c), Set.of())) {
                    Piece p = board.getPiece(pos);
                    weight += getPieceWeight(p);
                }
            }
        }
        for (Position pos: graph.attackedBy().getOrDefault(kingPosition, Set.of())) {
            Piece p = board.getPiece(pos);
            weight += getPieceWeight(p);
        }
        return weight;
    }

    @Override
    public int staticExchangeEval(AttackGraph graph, Board board, Position targetSquare, Color attacker) {
        if (graph == null || board == null || targetSquare == null || attacker == null) return 0;
        Piece target = board.getPiece(targetSquare);
        if (target == null ||target.getColor() == attacker) return 0;

        Set<Position> attackers = graph.attackedBy().getOrDefault(targetSquare, Set.of());
        Set<Position> defenders = graph.defendedBy().getOrDefault(targetSquare, Set.of());
        if (attackers.isEmpty()) return 0;
        List<Integer> attackerValue = new LinkedList<>();
        for (Position attackerPos: attackers) {
            attackerValue.add(exchangeValue(board.getPiece(attackerPos)));
        }
        InsertionSort.sort(attackerValue, Integer::compare, true);
        List<Integer> defenderValue = new LinkedList<>();
        for (Position defenderPos: defenders) {
            defenderValue.add(exchangeValue(board.getPiece(defenderPos)));
        }
        InsertionSort.sort(defenderValue, Integer::compare, true);

        int totalMove = attackers.size() + defenders.size();
        int[] gain = new int[totalMove];
        int aIdx = 0;
        int dIdx = 0;
        int onSquare = exchangeValue(target);
        int count = 0;
        for (int i = 0; i < totalMove; i++) {
            if (i == 0) {
                gain[0] = onSquare;
                onSquare = attackerValue.get(aIdx++);
                count = 1;
                continue;
            }
            if (i % 2 == 1) {
                if (dIdx >= defenderValue.size()) break;
                gain[i] = onSquare - gain[i - 1];
                onSquare = defenderValue.get(dIdx++);
                count++;
            } else {
                if (aIdx >= attackerValue.size()) break;
                gain[i] = onSquare - gain[i - 1];
                onSquare = attackerValue.get(aIdx++);
                count++;
            }
        }

        for (int d = count - 1; d >= 1; d--) {
            gain[d - 1] = -Math.max(-gain[d - 1], gain[d]);
        }

        return gain[0];
    }

}
