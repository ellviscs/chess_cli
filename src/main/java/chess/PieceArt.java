package chess;

import chess.pieces.*;

public final class PieceArt {

    private static final String[] KING_5 = {
            "    ▄    ",
            "   ▀█▀   ",
            " ███████ ",
            " ▄█████▄ ",
            " ▀▀▀▀▀▀▀ "
    };

    private static final String[] QUEEN_5 = {
            "▄ ▄ ▄ ▄ ▄",
            "▀███████▀",
            "  █████  ",
            " ▄█████▄ ",
            " ▀▀▀▀▀▀▀ "
    };

    private static final String[] ROOK_5 = {
            " ▄▄ ▄ ▄▄ ",
            " ██▄█▄██ ",
            "  █████  ",
            " ▄█████▄ ",
            " ▀▀▀▀▀▀▀ "
    };

    private static final String[] BISHOP_5 = {
            "    ▄    ",
            "  ▄██▀▄  ",
            "  ▀█▄█▀  ",
            " ▄█████▄ ",
            " ▀▀▀▀▀▀▀ "
    };

    private static final String[] KNIGHT_5 = {
            "   ▄▄    ",
            " ▄█▀███▄ ",
            " ▀▀ ▄███ ",
            " ▄▄█████ ",
            " ▀▀▀▀▀▀▀ "
    };

    private static final String[] PAWN_5 = {
            "         ",
            "   ███   ",
            "   ▄█▄   ",
            " ▄█████▄ ",
            " ▀▀▀▀▀▀▀ "
    };

    private static final String[] KING_3 = {
            " ▄█▄ ",
            "▄███▄",
            "▀▀▀▀▀"
    };

    private static final String[] QUEEN_3 = {
            "▄ ▄ ▄",
            "▀███▀",
            "▀▀▀▀▀"
    };

    private static final String[] ROOK_3 = {
            "▄▄ ▄▄",
            " ███ ",
            "▀▀▀▀▀"
    };

    private static final String[] BISHOP_3 = {
            "  ▄  ",
            " ██▄ ",
            "▀▀▀▀▀"
    };

    private static final String[] KNIGHT_3 = {
            " ▄▄▄ ",
            "▀▀▄██",
            " ▀▀▀▀"
    };

    private static final String[] PAWN_3 = {
            "  ▄  ",
            " ▄█▄ ",
            " ▀▀▀ "
    };

    private PieceArt() {
    }

    public static String getSpriteLine(Piece piece, int cellHeight, int subRow) {
        if (cellHeight >= 5) {
            return selectSprite(piece, KING_5, QUEEN_5, ROOK_5, BISHOP_5, KNIGHT_5, PAWN_5)[subRow];
        }
        if (cellHeight >= 3) {
            return selectSprite(piece, KING_3, QUEEN_3, ROOK_3, BISHOP_3, KNIGHT_3, PAWN_3)[subRow];
        }
        return piece.getSymbol();
    }

    private static String[] selectSprite(
            Piece piece,
            String[] king,
            String[] queen,
            String[] rook,
            String[] bishop,
            String[] knight,
            String[] pawn) {
        if (piece instanceof King) {
            return king;
        }
        if (piece instanceof Queen) {
            return queen;
        }
        if (piece instanceof Rook) {
            return rook;
        }
        if (piece instanceof Bishop) {
            return bishop;
        }
        if (piece instanceof Knight) {
            return knight;
        }
        return pawn;
    }
}
