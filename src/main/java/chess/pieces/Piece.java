package chess.pieces;

import chess.model.Color;
import chess.model.PieceType;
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

    protected Piece(Color color, boolean hasMoved) {
        this.color = color;
        this.hasMoved = hasMoved;
    }

    public boolean hasMoved() {
        return hasMoved;
    }

    public void markMoved() {
        this.hasMoved = true;
    }

    public void setHasMoved(boolean hasMoved) {
        this.hasMoved = hasMoved;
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

    public int getMaterialValue() {
        return getType().materialPoints();
    }

    public int getCentipawnValue() {
        return getType().centipawnValue();
    }

    public abstract PieceType getType();

    public abstract Piece copy();

    public abstract String getTypeCode();

    public abstract String getSymbol();

    public abstract boolean isValidMove(Position from, Position to);
}
