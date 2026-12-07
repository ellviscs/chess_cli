package chess.pieces;

import chess.model.Color;
import chess.model.PieceType;
import chess.model.Position;

public class King extends Piece {

    public King(Color color) {
        super(color);
    }

    protected King(Color color, boolean hasMoved) {
        super(color, hasMoved);
    }

    @Override
    public PieceType getType() {
        return PieceType.KING;
    }

    @Override
    public Piece copy() {
        return new King(color, hasMoved());
    }

    @Override
    public int getMaterialValue() {
        return 0;
    }

    @Override
    public String getTypeCode() {
        return isWhite() ? "K" : "k";
    }

    @Override
    public String getSymbol() {
        return isWhite() ? "\u2654" : "\u265A";
    }

    @Override
    public boolean isValidMove(Position from, Position to) {
        int dRow = Math.abs(to.row() - from.row());
        int dCol = Math.abs(to.col() - from.col());
        return dRow <= 1 && dCol <= 1 && (dRow + dCol > 0);
    }
}
