package chess.model;

import java.util.Optional;

/**
 * Represents a chess move from one square to another, with an optional promotion piece code.
 */
public record Move(Position from, Position to, Character promotion) {

    public Move(Position from, Position to) {
        this(from, to, null);
    }

    public static Optional<Move> parse(String input, Color currentTurn) {
        if (input == null) {
            return Optional.empty();
        }
        if (currentTurn != null) {
            String normalized = input.trim().toLowerCase().replaceAll("\\s+", "");
            if (normalized.equals("o-o") || normalized.equals("0-0")) {
                return parse(currentTurn == Color.WHITE ? "e1g1" : "e8g8");
            }
            if (normalized.equals("o-o-o") || normalized.equals("0-0-0")) {
                return parse(currentTurn == Color.WHITE ? "e1c1" : "e8c8");
            }
        }
        return parse(input);
    }

    public static Optional<Move> parse(String input) {
        if (input == null) {
            return Optional.empty();
        }
        String normalized = input.trim().toLowerCase().replaceAll("\\s+", "");
        if (normalized.length() != 4 && normalized.length() != 5) {
            return Optional.empty();
        }

        Optional<Position> from = Position.fromNotation(normalized.substring(0, 2));
        Optional<Position> to = Position.fromNotation(normalized.substring(2, 4));
        if (from.isEmpty() || to.isEmpty()) {
            return Optional.empty();
        }

        Character promotion = null;
        if (normalized.length() == 5) {
            char promoChar = normalized.charAt(4);
            if (promoChar != 'q' && promoChar != 'r' && promoChar != 'b' && promoChar != 'n') {
                return Optional.empty();
            }
            promotion = promoChar;
        }

        return Optional.of(new Move(from.get(), to.get(), promotion));
    }

    public boolean isPromotion() {
        return promotion != null;
    }

    public String toUci() {
        return from.toNotation() + to.toNotation()
                + (promotion == null ? "" : String.valueOf(Character.toLowerCase(promotion)));
    }
}
