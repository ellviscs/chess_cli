package chess.model;

import java.util.Optional;

/**
 * 0-based board coordinates (row 0 = rank 8, row 7 = rank 1; col 0 = file 'a', col 7 = file 'h').
 */
public record Position(int row, int col) {

    private static final Position[][] CACHE = new Position[8][8];

    static {
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                CACHE[row][col] = new Position(row, col);
            }
        }
    }

    public static Position of(int row, int col) {
        if (row >= 0 && row < 8 && col >= 0 && col < 8) {
            return CACHE[row][col];
        }
        return new Position(row, col);
    }

    public boolean isValid() {
        return row >= 0 && row < 8 && col >= 0 && col < 8;
    }

    public int toSquareIndex() {
        if (!isValid()) {
            throw new IllegalStateException("Position out of bounds: " + this);
        }
        return row * 8 + col;
    }

    public static Position fromSquareIndex(int index) {
        if (index < 0 || index >= 64) {
            throw new IllegalArgumentException("Square index out of bounds [0..63]: " + index);
        }
        return CACHE[index / 8][index % 8];
    }

    public static Optional<Position> fromNotation(String square) {
        if (square == null || square.length() != 2) {
            return Optional.empty();
        }
        String normalized = square.toLowerCase();
        char file = normalized.charAt(0);
        char rank = normalized.charAt(1);
        if (file < 'a' || file > 'h' || rank < '1' || rank > '8') {
            return Optional.empty();
        }
        int col = file - 'a';
        int row = 8 - (rank - '0');
        return Optional.of(of(row, col));
    }

    public String toNotation() {
        return "" + (char) ('a' + col) + (8 - row);
    }
}
