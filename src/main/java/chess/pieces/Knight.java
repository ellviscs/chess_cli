package chess.pieces;

import chess.model.Color;
import chess.model.Position;

public class Knight extends Piece {

    public Knight(Color color) {
        super(color);
    }

    @Override
    public boolean canJump() {
        return true;
    }

    @Override
    public int getMaterialValue() {
        return 3;
    }

    @Override
    public String getTypeCode() {
        return isWhite() ? "N" : "n";
    }

    @Override
    public String getSymbol() {
        return isWhite() ? "\u2658" : "\u265E";
    }

    @Override
    public boolean isValidMove(Position from, Position to) {
        int dRow = Math.abs(to.row() - from.row());
        int dCol = Math.abs(to.col() - from.col());
        return (dRow == 1 && dCol == 2) || (dRow == 2 && dCol == 1);
    }
}
