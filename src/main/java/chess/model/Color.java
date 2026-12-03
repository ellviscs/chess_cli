package chess.model;

/**
 * Represents the two sides in a chess game.
 */
public enum Color {
    WHITE,
    BLACK;

    public Color opposite() {
        return this == WHITE ? BLACK : WHITE;
    }

    public String displayName() {
        return this == WHITE ? "White" : "Black";
    }
}
