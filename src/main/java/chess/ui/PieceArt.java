package chess.ui;

import chess.pieces.Piece;

/**
 * Menyediakan grafik teks kecil untuk menampilkan setiap jenis buah catur
 * pada papan terminal.
 *
 * <p>Class ini menyediakan dua ukuran sprite dengan tinggi lima atau tiga
 * baris, serta simbol Unicode tunggal sebagai tampilan termudah.</p>
 */
public final class PieceArt {

    private static final String[] KING_7 = {
            "      █      ",
            "    ▀▀█▀▀    ",
            "  ▄██▄█▄██▄  ",
            "  █████████  ",
            "   ███████   ",
            "  ▄███████▄  ",
            " ▀▀▀▀▀▀▀▀▀▀▀ "
    };

    private static final String[] QUEEN_7 = {
            " ▄  ▄ ▄ ▄  ▄ ",
            " ▀█▄█████▄█▀ ",
            "  ▀███████▀  ",
            "   ███████   ",
            "   ▄█████▄   ",
            "  ▄███████▄  ",
            " ▀▀▀▀▀▀▀▀▀▀▀ "
    };

    private static final String[] ROOK_7 = {
            "             ",
            "  ██ ███ ██  ",
            "  █████████  ",
            "   ███████   ",
            "   ███████   ",
            "  ▄███████▄  ",
            " ▀▀▀▀▀▀▀▀▀▀▀ "
    };

    private static final String[] BISHOP_7 = {
            "      ▄      ",
            "    ▄███▄    ",
            "   ███▀▄██   ",
            "   ███████   ",
            "    ▀███▀    ",
            "   ▄█████▄   ",
            "  ▀▀▀▀▀▀▀▀▀  "
    };

    private static final String[] KNIGHT_7 = {
            "     ▄▄      ",
            "   ▄█████▄   ",
            "  ██▀██████  ",
            "  ▀▀  █████  ",
            "     ▄█████  ",
            "   ▄███████  ",
            "  ▀▀▀▀▀▀▀▀▀  "
    };

    private static final String[] PAWN_7 = {
            "             ",
            "             ",
            "     ▄█▄     ",
            "    █████    ",
            "     ███     ",
            "   ▄█████▄   ",
            "  ▀▀▀▀▀▀▀▀▀  "
    };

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

    /**
     * Mencegah class utilitas ini dibuat sebagai objek.
     */
    private PieceArt() {
    }

    /**
     * Mengambil satu baris gambar buah sesuai tinggi kotak papan.
     *
     * <p>Jika kotak memiliki tinggi sekurang-kurangnya lima baris, digunakan
     * sprite KING_5 atau sprite buah lain yang sejenis. Jika tinggi sekurang-
     * kurangnya tiga baris, digunakan sprite berukuran kecil. Untuk kotak
     * satu baris, dikembalikan simbol Unicode buah.</p>
     *
     * @param piece buah yang akan ditampilkan
     * @param cellHeight tinggi kotak papan dalam jumlah baris
     * @param subRow indeks baris sprite yang ingin diambil
     * @return teks untuk baris gambar pada kotak papan
     * @throws ArrayIndexOutOfBoundsException jika subRow tidak sesuai ukuran sprite
     */
    public static String getSpriteLine(Piece piece, int cellHeight, int subRow) {
        if (cellHeight >= 7) {
            return selectSprite(piece, KING_7, QUEEN_7, ROOK_7, BISHOP_7, KNIGHT_7, PAWN_7)[subRow];
        }
        if (cellHeight >= 5) {
            return selectSprite(piece, KING_5, QUEEN_5, ROOK_5, BISHOP_5, KNIGHT_5, PAWN_5)[subRow];
        }
        if (cellHeight >= 3) {
            return selectSprite(piece, KING_3, QUEEN_3, ROOK_3, BISHOP_3, KNIGHT_3, PAWN_3)[subRow];
        }
        return piece.getSymbol();
    }

    /**
     * Memilih kumpulan sprite yang sesuai dengan jenis objek buah.
     *
     * <p>Pemeriksaan dilakukan berurutan untuk raja, ratu, benteng, gajah,
     * dan kuda. Apabila tidak cocok dengan kelima jenis tersebut, method
     * menganggap buah sebagai pion.</p>
     *
     * @param piece buah yang jenisnya akan diperiksa
     * @param king kumpulan sprite raja
     * @param queen kumpulan sprite ratu
     * @param rook kumpulan sprite benteng
     * @param bishop kumpulan sprite gajah
     * @param knight kumpulan sprite kuda
     * @param pawn kumpulan sprite pion
     * @return satu dari kumpulan sprite yang sesuai dengan jenis buah
     */
    private static String[] selectSprite(
            Piece piece,
            String[] king,
            String[] queen,
            String[] rook,
            String[] bishop,
            String[] knight,
            String[] pawn) {
        return switch (piece.getType()) {
            case KING -> king;
            case QUEEN -> queen;
            case ROOK -> rook;
            case BISHOP -> bishop;
            case KNIGHT -> knight;
            case PAWN -> pawn;
        };
    }
}
