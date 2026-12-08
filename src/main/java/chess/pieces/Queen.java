package chess.pieces;

import chess.model.Color;
import chess.model.PieceType;
import chess.model.Position;

public class Queen extends Piece {

    public Queen(Color color) {
        super(color);
    }

    protected Queen(Color color, boolean hasMoved) {
        super(color, hasMoved);
    }

    @Override
    public PieceType getType() {
        return PieceType.QUEEN;
    }

    @Override
    public Piece copy() {
        return new Queen(color, hasMoved());
    }

    @Override
    public int getMaterialValue() {
        return 9;
    }

    @Override
    public String getTypeCode() {
        return isWhite() ? "Q" : "q";
    }

    @Override
    public String getSymbol() {
        return isWhite() ? "\u2655" : "\u265B";
    }

    @Override
    public boolean isValidMove(Position from, Position to) {
        int dRow = Math.abs(to.row() - from.row());
        int dCol = Math.abs(to.col() - from.col());
        return (dRow != 0 || dCol != 0) && (dRow == 0 || dCol == 0 || dRow == dCol);
    }
}
