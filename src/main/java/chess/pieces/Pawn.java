package chess.pieces;

import chess.model.Color;
import chess.model.PieceType;
import chess.model.Position;

public class Pawn extends Piece {

    public Pawn(Color color) {
        super(color);
    }

    protected Pawn(Color color, boolean hasMoved) {
        super(color, hasMoved);
    }

    @Override
    public PieceType getType() {
        return PieceType.PAWN;
    }

    @Override
    public Piece copy() {
        return new Pawn(color, hasMoved());
    }

    @Override
    public int getMaterialValue() {
        return 1;
    }

    @Override
    public String getTypeCode() {
        return isWhite() ? "P" : "p";
    }

    @Override
    public String getSymbol() {
        return isWhite() ? "\u2659" : "\u265F\uFE0E";
    }

    public int getForwardDirection() {
        return isWhite() ? -1 : 1;
    }

    public int getPromotionRow() {
        return isWhite() ? 0 : 7;
    }

    @Override
    public boolean isValidMove(Position from, Position to) {
        int diffRow = to.row() - from.row();
        int diffCol = to.col() - from.col();
        int dir = getForwardDirection();
        int startingRow = isWhite() ? 6 : 1;

        if (diffCol == 0) {
            if (diffRow == dir) {
                return true;
            }
            return from.row() == startingRow && diffRow == 2 * dir;
        }

        return Math.abs(diffCol) == 1 && diffRow == dir;
    }
}
