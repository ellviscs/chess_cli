package chess.model;

import java.util.Optional;

/**
 * 0-based board coordinates (row 0 = rank 8, row 7 = rank 1; col 0 = file 'a', col 7 = file 'h').
 */
public record Position(int row, int col) {

    public boolean isValid() {
        return row >= 0 && row < 8 && col >= 0 && col < 8;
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
        return Optional.of(new Position(row, col));
    }

    public String toNotation() {
        return "" + (char) ('a' + col) + (8 - row);
    }
}
