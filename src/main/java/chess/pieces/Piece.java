package chess.pieces;

import chess.model.Color;
import chess.model.Position;

/**
 * Base class for all chess pieces.
 */
public abstract class Piece {
    protected final Color color;
    private boolean hasMoved = false;

    public Piece(Color color) {
        this.color = color;
    }

    public boolean hasMoved() {
        return hasMoved;
    }

    public void markMoved() {
        this.hasMoved = true;
    }

    public Color getColor() {
        return color;
    }

    public boolean isWhite() {
        return color == Color.WHITE;
    }

    public boolean canJump() {
        return false;
    }

    public abstract int getMaterialValue();

    public abstract String getTypeCode();

    public abstract String getSymbol();

    public abstract boolean isValidMove(Position from, Position to);
}
