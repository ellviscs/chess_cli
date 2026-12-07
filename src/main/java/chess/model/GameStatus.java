package chess.model;

/**
 * Overall game state for a side to move.
 */
public enum GameStatus {
    ONGOING,
    CHECK,
    CHECKMATE,
    STALEMATE
}
