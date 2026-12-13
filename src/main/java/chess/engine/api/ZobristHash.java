package chess.engine.api;

import chess.Board;
import chess.model.Color;

public interface ZobristHash {
    long hash(Board board, Color sideToMove);
}
