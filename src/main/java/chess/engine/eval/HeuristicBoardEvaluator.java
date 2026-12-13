package chess.engine.eval;

import chess.Board;
import chess.engine.api.AttackGraphAnalyzer;
import chess.engine.api.BoardEvaluator;
import chess.engine.graph.DirectAttackGraphAnalyzer;
import chess.engine.model.AttackGraph;
import chess.model.Color;
import chess.model.PieceType;
import chess.model.Position;
import chess.pieces.Piece;

public class HeuristicBoardEvaluator implements BoardEvaluator {
    private static final int BOARD_SIZE = 8;
    private static final int[][] PAWN_PST = {
            {  0,  0,  0,  0,  0,  0,  0,  0 },
            { 50, 50, 50, 50, 50, 50, 50, 50 },
            { 10, 10, 20, 30, 30, 20, 10, 10 },
            {  5,  5, 10, 25, 25, 10,  5,  5 },
            {  0,  0,  0, 20, 20,  0,  0,  0 },
            {  5, -5,-10,  0,  0,-10, -5,  5 },
            {  5, 10, 10,-20,-20, 10, 10,  5 },
            {  0,  0,  0,  0,  0,  0,  0,  0 }
    };

    private static final int[][] KNIGHT_PST = {
            {-50,-40,-30,-30,-30,-30,-40,-50 },
            {-40,-20,  0,  0,  0,  0,-20,-40 },
            {-30,  0, 10, 15, 15, 10,  0,-30 },
            {-30,  5, 15, 20, 20, 15,  5,-30 },
            {-30,  0, 15, 20, 20, 15,  0,-30 },
            {-30,  5, 10, 15, 15, 10,  5,-30 },
            {-40,-20,  0,  5,  5,  0,-20,-40 },
            {-50,-40,-30,-30,-30,-30,-40,-50 }
    };

    private static final int[][] BISHOP_PST = {
            {-20,-10,-10,-10,-10,-10,-10,-20 },
            {-10,  0,  0,  0,  0,  0,  0,-10 },
            {-10,  0,  5, 10, 10,  5,  0,-10 },
            {-10,  5,  5, 10, 10,  5,  5,-10 },
            {-10,  0, 10, 10, 10, 10,  0,-10 },
            {-10, 10, 10, 10, 10, 10, 10,-10 },
            {-10,  5,  0,  0,  0,  0,  5,-10 },
            {-20,-10,-10,-10,-10,-10,-10,-20 }
    };

    private static final int[][] ROOK_PST = {
            {  0,  0,  0,  0,  0,  0,  0,  0 },
            {  5, 10, 10, 10, 10, 10, 10,  5 },
            { -5,  0,  0,  0,  0,  0,  0, -5 },
            { -5,  0,  0,  0,  0,  0,  0, -5 },
            { -5,  0,  0,  0,  0,  0,  0, -5 },
            { -5,  0,  0,  0,  0,  0,  0, -5 },
            { -5,  0,  0,  0,  0,  0,  0, -5 },
            {  0,  0,  0,  5,  5,  0,  0,  0 }
    };

    private static final int[][] QUEEN_PST = {
            {-20,-10,-10, -5, -5,-10,-10,-20 },
            {-10,  0,  0,  0,  0,  0,  0,-10 },
            {-10,  0,  5,  5,  5,  5,  0,-10 },
            { -5,  0,  5,  5,  5,  5,  0, -5 },
            {  0,  0,  5,  5,  5,  5,  0, -5 },
            {-10,  5,  5,  5,  5,  5,  0,-10 },
            {-10,  0,  5,  0,  0,  0,  0,-10 },
            {-20,-10,-10, -5, -5,-10,-10,-20 }
    };

    private static final int[][] KING_MG_PST = {
            {-30,-40,-40,-50,-50,-40,-40,-30 },
            {-30,-40,-40,-50,-50,-40,-40,-30 },
            {-30,-40,-40,-50,-50,-40,-40,-30 },
            {-30,-40,-40,-50,-50,-40,-40,-30 },
            {-20,-30,-30,-40,-40,-30,-30,-20 },
            {-10,-20,-20,-20,-20,-20,-20,-10 },
            { 20, 20,  0,  0,  0,  0, 20, 20 },
            { 20, 30, 10,  0,  0, 10, 30, 20 }
    };

    private static final int[][] KING_EG_PST = {
            {-50,-40,-30,-20,-20,-30,-40,-50 },
            {-30,-20,-10,  0,  0,-10,-20,-30 },
            {-30,-10, 20, 30, 30, 20,-10,-30 },
            {-30,-10, 30, 40, 40, 30,-10,-30 },
            {-30,-10, 30, 40, 40, 30,-10,-30 },
            {-30,-10, 20, 30, 30, 20,-10,-30 },
            {-30,-30,  0,  0,  0,  0,-30,-30 },
            {-50,-30,-30,-30,-30,-30,-30,-50 }
    };

    private final AttackGraphAnalyzer graphAnalyzer;

    public HeuristicBoardEvaluator() {
        this(new DirectAttackGraphAnalyzer());
    }

    public HeuristicBoardEvaluator(AttackGraphAnalyzer graphAnalyzer) {
        this.graphAnalyzer = graphAnalyzer;
    }

    private boolean isEndgame(Board board) {
        int nonPawnMaterial = 0;
        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) {
                Piece piece = board.getPiece(row, col);
                if (piece == null || piece.getType() == PieceType.PAWN) continue;
                nonPawnMaterial += piece.getCentipawnValue();
            }
        }
        return nonPawnMaterial <= 2600;
    }

    private int evaluatePst(Board board, boolean isEndgame) {
        int score = 0;
        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) {
                Piece piece = board.getPiece(row, col);
                if (piece == null) continue;

                int pstRow = (piece.getColor() == Color.WHITE) ? row : (7 - row);
                int[][] table = switch (piece.getType()) {
                    case PAWN -> PAWN_PST;
                    case KNIGHT -> KNIGHT_PST;
                    case BISHOP -> BISHOP_PST;
                    case QUEEN -> QUEEN_PST;
                    case ROOK -> ROOK_PST;
                    case KING -> (isEndgame ? KING_EG_PST : KING_MG_PST);
                };

                int bonus = table[pstRow][col];
                score += (piece.getColor() == Color.WHITE) ? bonus : -bonus;
            }
        }
        return score;
    }

    private boolean isPassedPawn(Board board, int row, int col, Color color) {
        int startRow = (color == Color.WHITE) ? 0 : row +  1;
        int endRow = (color == Color.WHITE) ? row - 1: 7;
        int startCol = Math.max(0, col - 1);
        int endCol = Math.min(BOARD_SIZE - 1, col + 1);

        for (int r = startRow; r <= endRow; r++) {
            for (int c = startCol; c <= endCol; c++) {
                Piece p = board.getPiece(r, c);
                if (p != null && p.getType() == PieceType.PAWN && p.getColor() != color) {
                    return false;
                }
            }
        }
        return true;
    }

    private int evaluatePawnStructureAndRooks(Board board) {
        int[] whitePawnsPerFile = new int[BOARD_SIZE];
        int[] blackPawnsPerFile = new int[BOARD_SIZE];
        int score = 0;

        // Check for Pawn in every File
        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) {
                Piece piece = board.getPiece(row, col);
                if (piece != null && piece.getType() == PieceType.PAWN) {
                    if (piece.getColor() == Color.WHITE) whitePawnsPerFile[col]++;
                    else blackPawnsPerFile[col]++;
                }
            }
        }

        // Check for Doubled Pawn
        for (int col = 0; col < BOARD_SIZE; col++) {
            if (whitePawnsPerFile[col] > 1) score -= 15 * (whitePawnsPerFile[col] - 1);
            if (blackPawnsPerFile[col] > 1) score += 15 * (blackPawnsPerFile[col] - 1);
        }

        // Check for Pass Pawn and Open File
        int[] PASS_PAWN_BONUS = {0, 10, 20, 35, 60, 90, 120, 0};
        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) {
                Piece piece = board.getPiece(row, col);
                if (piece == null) continue;
                boolean isWhite = (piece.getColor() == Color.WHITE);

                if (piece.getType() == PieceType.PAWN) {
                    int[] ownFiles = isWhite ? whitePawnsPerFile : blackPawnsPerFile;
                    boolean hasLeft = (col > 0) && ownFiles[col - 1] > 0;
                    boolean hasRight = (col < 7) && ownFiles[col + 1] > 0;

                    if (!hasLeft && !hasRight) {
                        score += (isWhite) ? -15 : +15;
                    }
                    if (isPassedPawn(board, row, col, piece.getColor())) {
                        int advance = isWhite ? (7 - row) : row; // How far to promotion
                        int bonus = PASS_PAWN_BONUS[advance];
                        score += isWhite ? bonus : -bonus;
                    }
                    continue;
                }
                if (piece.getType() == PieceType.ROOK) {
                    int ownCount = isWhite ? whitePawnsPerFile[col] : blackPawnsPerFile[col];
                    int enemyCount = isWhite ? blackPawnsPerFile[col] : whitePawnsPerFile[col];
                    if (ownCount == 0 && enemyCount == 0) {
                        score += isWhite ? +20 : -20;
                    } else if (ownCount == 0) {
                        score += isWhite ? +10 : -10;
                    }
                }
            }
        }
        return score;
    }

    private int evaluateAttackGraph(Board board, AttackGraph graph) {
        if (graph == null) return 0;
        int score = 0;

        // Penalty for every Hanging Piece
        for (Position pos : graph.hangingPieces()) {
            Piece p = board.getPiece(pos);
            if (p == null) continue;

            int penalty = p.getCentipawnValue() / 4;
            score += (p.getColor() == Color.WHITE) ? -penalty : +penalty;
        }

        // Penalty for Pinned Piece
        for (Position pos : graph.pinnedPieces()) {
            Piece p = board.getPiece(pos);
            if (p == null) continue;
            score += (p.getColor() == Color.WHITE) ? -25 : +25;
        }

        // King Zone Threads
        if (graphAnalyzer != null) {
            int whiteDanger = graphAnalyzer.kingZoneAttackWeight(graph, board, Color.WHITE);
            int blackDanger = graphAnalyzer.kingZoneAttackWeight(graph, board, Color.BLACK);
            score += (blackDanger - whiteDanger) / 2;
        }
        return score;
    }


    private int evaluateMaterial(Board board) {
        int sum = 0;
        for (int i = 0; i < BOARD_SIZE; i++) {
            for (int j = 0; j < BOARD_SIZE; j++) {
                if (board.getPiece(i, j) == null) continue;
                Piece piece = board.getPiece(i, j);
                sum += piece.getColor() == Color.WHITE ? piece.getCentipawnValue() : -piece.getCentipawnValue();
            }
        }
        return sum;
    }

    @Override
    public int evaluate(Board board, Color perspective) {
        return evaluate(board, null, perspective);
    }

    @Override
    public int evaluate(Board board, AttackGraph graph, Color perspective) {
        if (board == null || perspective == null) return 0;
        boolean endgame = isEndgame(board);
        int whiteScore = evaluateMaterial(board)
                + evaluatePawnStructureAndRooks(board)
                + evaluatePst(board, endgame)
                + evaluateAttackGraph(board, graph);
        return (perspective == Color.WHITE) ? whiteScore : -whiteScore;
    }
}
