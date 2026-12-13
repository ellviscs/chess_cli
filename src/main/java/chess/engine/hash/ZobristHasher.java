package chess.engine.hash;

import chess.Board;
import chess.engine.api.ZobristHash;
import chess.model.Color;
import chess.pieces.Bishop;
import chess.pieces.King;
import chess.pieces.Knight;
import chess.pieces.Pawn;
import chess.pieces.Piece;
import chess.pieces.Queen;
import chess.pieces.Rook;
import chess.model.Position;

import java.util.Random;

/**
 * ZobristHasher: mengubah satu posisi papan menjadi satu angka 64-bit (hash).
 *
 * Hash posisi = XOR dari:
 *  - angka acak untuk setiap (jenis bidak, warna, petak) yang ada di papan,
 *  - SIDE_KEY jika giliran Hitam,
 *  - angka untuk kombinasi hak rokade (mask 0..15 dari Board),
 *  - angka untuk file en passant, hanya jika en passant benar-benar bisa dilakukan.
 *
 * Seed dibuat tetap supaya hash konsisten di setiap run (penting untuk unit test).
 *
 * Catatan: Board tidak menyimpan giliran main, jadi giliran dikirim lewat parameter.
 */
public final class ZobristHasher implements ZobristHash {

    private static final long SEED = 20261212L;

    private static final int BOARD_SIZE = 8;
    private static final int SQUARES = BOARD_SIZE * BOARD_SIZE; // 64
    private static final int PIECE_KINDS = 12;                  // 6 jenis x 2 warna

    private static final long[][] PIECE_KEYS = new long[PIECE_KINDS][SQUARES];
    private static final long SIDE_KEY;
    private static final long[] CASTLING_KEYS = new long[16];   // mask 4 bit dari Board
    private static final long[] EN_PASSANT_KEYS = new long[BOARD_SIZE];

    // Isi semua tabel sekali saja saat class dimuat.
    static {
        Random random = new Random(SEED);

        for (int piece = 0; piece < PIECE_KINDS; piece++) {
            for (int square = 0; square < SQUARES; square++) {
                PIECE_KEYS[piece][square] = random.nextLong();
            }
        }

        SIDE_KEY = random.nextLong();

        for (int i = 0; i < CASTLING_KEYS.length; i++) {
            CASTLING_KEYS[i] = random.nextLong();
        }

        for (int file = 0; file < EN_PASSANT_KEYS.length; file++) {
            EN_PASSANT_KEYS[file] = random.nextLong();
        }
    }

    /**
     * Menghitung hash Zobrist untuk posisi papan saat ini.
     *
     * @param board      posisi papan
     * @param sideToMove pihak yang akan melangkah
     */
    @Override
    public long hash(Board board, Color sideToMove) {
        long h = 0L;

        // 1. Bidak di papan
        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) {
                Piece piece = board.getPiece(row, col);
                if (piece != null) {
                    h ^= PIECE_KEYS[zobristIndex(piece)][toSquareIndex(row, col)];
                }
            }
        }

        // 2. Giliran main
        if (sideToMove == Color.BLACK) {
            h ^= SIDE_KEY;
        }

        // 3. Hak rokade
        h ^= CASTLING_KEYS[getCastlingRightsMask(board)];

        // 4. En passant (hanya jika ada pion yang benar-benar bisa menangkap)
        int epFile = getEnPassantFile(board, sideToMove);
        if (epFile >= 0) {
            h ^= EN_PASSANT_KEYS[epFile];
        }

        return h;
    }

    /**
     * Indeks bidak 0..11: putih 0..5, hitam 6..11.
     */
    private int zobristIndex(Piece piece) {
        int typeIndex;
        if (piece instanceof Pawn) {
            typeIndex = 0;
        } else if (piece instanceof Knight) {
            typeIndex = 1;
        } else if (piece instanceof Bishop) {
            typeIndex = 2;
        } else if (piece instanceof Rook) {
            typeIndex = 3;
        } else if (piece instanceof Queen) {
            typeIndex = 4;
        } else if (piece instanceof King) {
            typeIndex = 5;
        } else {
            throw new IllegalArgumentException("Jenis bidak tidak dikenal: " + piece);
        }
        int colorOffset = (piece.getColor() == Color.WHITE) ? 0 : 6;
        return colorOffset + typeIndex;
    }

    /**
     * Koordinat (row, col) menjadi indeks petak 0..63.
     */
    private int toSquareIndex(int row, int col) {
        return row * BOARD_SIZE + col;
    }

    /**
     * Mask hak rokade 0..15, memakai method yang sudah ada di Board
     * (bit0 = putih king-side, bit1 = putih queen-side, bit2/bit3 = hitam).
     */
    private int getCastlingRightsMask(Board board) {
        return board.getCastlingRightsMask();
    }

    /**
     * File (0..7) untuk en passant, atau -1 jika tidak ada.
     * Board menyimpan target en passant setelah setiap dorongan pion dua langkah,
     * walau tidak ada pion lawan yang bisa menangkap. Agar dua posisi yang
     * sebenarnya identik tidak mendapat hash berbeda, target hanya dihitung
     * jika ada pion milik sideToMove di samping pion yang baru maju dua langkah.
     */
    private int getEnPassantFile(Board board, Color sideToMove) {
        Position target = board.getEnPassantTarget();
        if (target == null) {
            return -1;
        }
        // Pion penangkap putih berada di baris target + 1, pion hitam di baris target - 1.
        int capturerRow = (sideToMove == Color.WHITE) ? target.row() + 1 : target.row() - 1;
        for (int dc = -1; dc <= 1; dc += 2) {
            Piece p = board.getPiece(capturerRow, target.col() + dc);
            if (p instanceof Pawn && p.getColor() == sideToMove) {
                return target.col();
            }
        }
        return -1;
    }
}