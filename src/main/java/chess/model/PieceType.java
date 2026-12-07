package chess.model;

import java.util.Optional;

/**
 * Canonical chess piece types with standard material values, centipawn weights,
 * SAN letters, and Zobrist indices.
 */
public enum PieceType {
    PAWN(1, 100, "", 'p', 0),
    KNIGHT(3, 320, "N", 'n', 1),
    BISHOP(3, 330, "B", 'b', 2),
    ROOK(5, 500, "R", 'r', 3),
    QUEEN(9, 900, "Q", 'q', 4),
    KING(0, 0, "K", 'k', 5);

    private final int materialPoints;
    private final int centipawnValue;
    private final String sanLetter;
    private final char lowerCode;
    private final int typeIndex;

    PieceType(int materialPoints, int centipawnValue, String sanLetter, char lowerCode, int typeIndex) {
        this.materialPoints = materialPoints;
        this.centipawnValue = centipawnValue;
        this.sanLetter = sanLetter;
        this.lowerCode = lowerCode;
        this.typeIndex = typeIndex;
    }

    public int materialPoints() {
        return materialPoints;
    }

    public int centipawnValue() {
        return centipawnValue;
    }

    public String sanLetter() {
        return sanLetter;
    }

    public char lowerCode() {
        return lowerCode;
    }

    /**
     * Returns a deterministic 0..11 piece index for Zobrist hashing
     * (0..5 for White, 6..11 for Black).
     */
    public int zobristIndex(Color color) {
        return color == Color.WHITE ? typeIndex : typeIndex + 6;
    }

    public static Optional<PieceType> fromCode(char code) {
        return switch (Character.toLowerCase(code)) {
            case 'p' -> Optional.of(PAWN);
            case 'n' -> Optional.of(KNIGHT);
            case 'b' -> Optional.of(BISHOP);
            case 'r' -> Optional.of(ROOK);
            case 'q' -> Optional.of(QUEEN);
            case 'k' -> Optional.of(KING);
            default -> Optional.empty();
        };
    }
}
