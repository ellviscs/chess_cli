package chess.pieces;

import chess.model.Color;
import chess.model.Position;

public class King extends Piece {

    public King(Color color) {
        super(color);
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
