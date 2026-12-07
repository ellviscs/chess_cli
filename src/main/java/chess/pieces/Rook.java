package chess.pieces;

import chess.model.Color;
import chess.model.PieceType;
import chess.model.Position;

public class Rook extends Piece {

    public Rook(Color color) {
        super(color);
    }

    protected Rook(Color color, boolean hasMoved) {
        super(color, hasMoved);
    }

    @Override
    public PieceType getType() {
        return PieceType.ROOK;
    }

    @Override
    public Piece copy() {
        return new Rook(color, hasMoved());
    }

    @Override
    public int getMaterialValue() {
        return 5;
    }

    @Override
    public String getTypeCode() {
        return isWhite() ? "R" : "r";
    }

    @Override
    public String getSymbol() {
        return isWhite() ? "\u2656" : "\u265C";
    }

    @Override
    public boolean isValidMove(Position from, Position to) {
        int dRow = to.row() - from.row();
        int dCol = to.col() - from.col();
        return (dRow != 0 && dCol == 0) || (dRow == 0 && dCol != 0);
    }
}
