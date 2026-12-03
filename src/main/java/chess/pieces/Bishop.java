package chess.pieces;

import chess.model.Color;
import chess.model.Position;

public class Bishop extends Piece {

    public Bishop(Color color) {
        super(color);
    }

    @Override
    public int getMaterialValue() {
        return 3;
    }

    @Override
    public String getTypeCode() {
        return isWhite() ? "B" : "b";
    }

    @Override
    public String getSymbol() {
        return isWhite() ? "\u2657" : "\u265D";
    }

    @Override
    public boolean isValidMove(Position from, Position to) {
        int dRow = Math.abs(to.row() - from.row());
        int dCol = Math.abs(to.col() - from.col());
        return dRow == dCol && dRow != 0;
    }
}
