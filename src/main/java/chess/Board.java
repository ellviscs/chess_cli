package chess;

import chess.model.Color;
import chess.model.Move;
import chess.model.Position;
import chess.pieces.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Merepresentasikan papan catur berukuran 8 x 8 beserta proses pembacaan,
 * validasi, eksekusi langkah, konversi notasi, dan pengecekan kondisi permainan.
 */
public class Board {

    private static final Pattern COORD_LOWER_PATTERN = Pattern.compile("^[a-h][1-8]\\s*[a-h][1-8]\\s*[qrbn]?$");
    private static final Pattern COORD_UPPER_PATTERN = Pattern.compile("^[A-H][1-8]\\s*[A-H][1-8]\\s*[QRBN]?$");
    private static final Pattern SAN_PIECE_PATTERN = Pattern.compile("^([KQRBNkqrn])([a-h])?([1-8])?(x)?([a-h][1-8])$");
    private static final Pattern SAN_PAWN_PATTERN = Pattern.compile("^([a-h])?(x)?([a-h][1-8])(?:=?([QRBNqrbn]))?$");

    /**
     * Menyimpan hasil pembacaan atau pencocokan langkah yang dimasukkan pemain.
     *
     * @param move  langkah yang berhasil dikenali, atau {@code null} jika gagal
     * @param error penjelasan kegagalan, atau {@code null} jika berhasil
     */
    public record MoveResolution(Move move, String error) {
        /**
         * Menunjukkan apakah langkah berhasil dikenali.
         */
        public boolean isSuccess() {
            return move != null && error == null;
        }

        /**
         * Membuat hasil pencocokan langkah yang berhasil.
         */
        public static MoveResolution ok(Move move) {
            return new MoveResolution(move, null);
        }

        /**
         * Membuat hasil pencocokan langkah yang gagal.
         */
        public static MoveResolution error(String message) {
            return new MoveResolution(null, message);
        }
    }

    private final Piece[][] board = new Piece[8][8];
    private Position enPassantTarget;
    private Move lastMove;
    private final List<Piece> capturedByWhite = new ArrayList<>();
    private final List<Piece> capturedByBlack = new ArrayList<>();
    private final List<String> moveHistory = new ArrayList<>();

    /**
     * Membuat papan dan mengatur posisi awal catur standar.
     */
    public Board() {
        resetBoard();
    }

    /**
     * Mengembalikan kotak target untuk tangkapan en passant, atau {@code null}.
     */
    public Position getEnPassantTarget() {
        return enPassantTarget;
    }

    /**
     * Mengembalikan langkah terakhir yang dijalankan pada papan.
     */
    public Move getLastMove() {
        return lastMove;
    }

    /**
     * Mengembalikan salinan tidak dapat diubah berisi buah yang ditangkap oleh
     * warna yang diminta.
     */
    public List<Piece> getCapturedPieces(Color capturer) {
        return capturer == Color.WHITE
                ? List.copyOf(capturedByWhite)
                : List.copyOf(capturedByBlack);
    }

    /**
     * Mengembalikan salinan tidak dapat diubah berisi riwayat langkah dalam
     * notasi SAN.
     */
    public List<String> getMoveHistory() {
        return List.copyOf(moveHistory);
    }

    /**
     * Menghitung selisih material antara warna yang diminta dengan lawannya.
     * Nilai positif menguntungkan warna yang diminta.
     */
    public int getMaterialBalance(Color color) {
        int balance = 0;
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                Piece piece = board[row][col];
                if (piece == null) {
                    continue;
                }
                if (piece.getColor() == color) {
                    balance += piece.getMaterialValue();
                } else {
                    balance -= piece.getMaterialValue();
                }
            }
        }
        return balance;
    }

    /**
     * Menghapus seluruh buah dan mereset semua keadaan papan.
     */
    public void clearBoard() {
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                board[row][col] = null;
            }
        }
        enPassantTarget = null;
        lastMove = null;
        capturedByWhite.clear();
        capturedByBlack.clear();
        moveHistory.clear();
    }

    /**
     * Menempatkan sebuah buah pada posisi papan.
     *
     * @throws IllegalArgumentException jika posisi bernilai null atau di luar papan
     */
    public void setPiece(Position pos, Piece piece) {
        if (pos == null || !pos.isValid()) {
            throw new IllegalArgumentException("Invalid board position: " + pos);
        }
        board[pos.row()][pos.col()] = piece;
    }

    /**
     * Mengembalikan buah pada suatu posisi, atau {@code null} jika kotak kosong
     * atau posisi tidak valid.
     */
    public Piece getPiece(Position pos) {
        if (pos == null || !pos.isValid()) {
            return null;
        }
        return board[pos.row()][pos.col()];
    }

    /**
     * Mengembalikan papan ke posisi awal standar setelah mengosongkan papan.
     */
    public void resetBoard() {
        clearBoard();
        setupBackRank(0, Color.BLACK);
        setupPawnRank(1, Color.BLACK);
        setupPawnRank(6, Color.WHITE);
        setupBackRank(7, Color.WHITE);
    }

    /**
     * Menempatkan benteng, kuda, gajah, ratu, raja, gajah, kuda, dan benteng
     * pada baris belakang yang diminta.
     */
    private void setupBackRank(int row, Color color) {
        board[row][0] = new Rook(color);
        board[row][1] = new Knight(color);
        board[row][2] = new Bishop(color);
        board[row][3] = new Queen(color);
        board[row][4] = new King(color);
        board[row][5] = new Bishop(color);
        board[row][6] = new Knight(color);
        board[row][7] = new Rook(color);
    }

    /**
     * Mengisi baris yang diminta dengan delapan pion berwarna sesuai parameter.
     */
    private void setupPawnRank(int row, Color color) {
        for (int col = 0; col < 8; col++) {
            board[row][col] = new Pawn(color);
        }
    }

    /**
     * Mencetak papan ke keluaran standar dari sisi perspektif pemain yang diminta.
     */
    public void printBoard(Color perspective) {
        System.out.print(BoardRenderer.render(this, perspective, null, false, false));
    }

    /**
     * Mengenali masukan pemain dalam format koordinat, SAN, atau rokade,
     * kemudian memvalidasi langkah untuk pemain yang sedang giliran.
     */
    public MoveResolution resolveMove(String rawInput, Color currentTurn) {
        if (rawInput == null || rawInput.trim().isEmpty()) {
            return MoveResolution.error("Please enter a move.");
        }

        String trimmed = rawInput.trim();
        String compactNoCheck = trimmed.replaceAll("\\s+", "").replaceAll("[+#!?]+$", "");
        String castlingLower = compactNoCheck.toLowerCase();
        if (castlingLower.equals("o-o") || castlingLower.equals("0-0")
                || castlingLower.equals("o-o-o") || castlingLower.equals("0-0-0")) {
            Move castleMove = Move.parse(castlingLower, currentTurn).orElseThrow();
            Optional<String> validation = validateMove(castleMove, currentTurn);
            return validation.map(MoveResolution::error).orElseGet(() -> MoveResolution.ok(castleMove));
        }

        String coordCandidate = trimmed.replaceAll("[+#!?]+$", "").trim();
        if (COORD_LOWER_PATTERN.matcher(coordCandidate).matches()
                || COORD_UPPER_PATTERN.matcher(coordCandidate).matches()) {
            Optional<Move> parsed = Move.parse(coordCandidate);
            if (parsed.isPresent()) {
                Move move = parsed.get();
                Optional<String> validation = validateMove(move, currentTurn);
                return validation.map(MoveResolution::error).orElseGet(() -> MoveResolution.ok(move));
            }
        }

        Matcher pieceMatcher = SAN_PIECE_PATTERN.matcher(compactNoCheck);
        if (pieceMatcher.matches()) {
            char pieceCode = Character.toUpperCase(pieceMatcher.group(1).charAt(0));
            Class<? extends Piece> pieceClass = switch (pieceCode) {
                case 'K' -> King.class;
                case 'Q' -> Queen.class;
                case 'R' -> Rook.class;
                case 'B' -> Bishop.class;
                case 'N' -> Knight.class;
                default -> throw new IllegalStateException("Unexpected piece code: " + pieceCode);
            };
            Character fileHint = pieceMatcher.group(2) == null ? null : pieceMatcher.group(2).charAt(0);
            Character rankHint = pieceMatcher.group(3) == null ? null : pieceMatcher.group(3).charAt(0);
            boolean captureMarked = pieceMatcher.group(4) != null;
            Position target = Position.fromNotation(pieceMatcher.group(5)).orElseThrow();

            return resolveSanCandidates(pieceClass, fileHint, rankHint, captureMarked, target, null, currentTurn, trimmed);
        }

        Matcher pawnMatcher = SAN_PAWN_PATTERN.matcher(compactNoCheck);
        if (pawnMatcher.matches()) {
            Character sourceFile = pawnMatcher.group(1) == null ? null : pawnMatcher.group(1).charAt(0);
            boolean captureMarked = pawnMatcher.group(2) != null;
            Position target = Position.fromNotation(pawnMatcher.group(3)).orElseThrow();
            Character promotion = pawnMatcher.group(4) == null
                    ? null
                    : Character.toLowerCase(pawnMatcher.group(4).charAt(0));

            MoveResolution pawnResolution = resolveSanCandidates(
                    Pawn.class, sourceFile, null, captureMarked, target, promotion, currentTurn, trimmed);
            if (!pawnResolution.isSuccess()
                    && Character.valueOf('b').equals(sourceFile)
                    && !captureMarked
                    && promotion == null) {
                MoveResolution bishopFallback = resolveSanCandidates(
                        Bishop.class, null, null, false, target, null, currentTurn, trimmed);
                if (bishopFallback.isSuccess()) {
                    return bishopFallback;
                }
            }
            return pawnResolution;
        }

        return MoveResolution.error("Invalid format. Examples: e4, Nf3, Bxc4, exd5, O-O, e8=Q, or e2e4.");
    }

    /**
     * Mencari seluruh buah yang cocok dengan petunjuk SAN dan dapat menjalankan
     * langkah tersebut secara legal. Satu hasil diterima; lebih dari satu hasil
     * dilaporkan sebagai langkah yang ambigu.
     */
    private MoveResolution resolveSanCandidates(
            Class<? extends Piece> pieceClass,
            Character fileHint,
            Character rankHint,
            boolean captureMarked,
            Position target,
            Character promotion,
            Color currentTurn,
            String originalInput) {
        List<Move> matches = new ArrayList<>();

        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                Piece piece = board[row][col];
                if (piece == null || piece.getColor() != currentTurn || !pieceClass.isInstance(piece)) {
                    continue;
                }
                if (fileHint != null && col != (fileHint - 'a')) {
                    continue;
                }
                if (rankHint != null && row != (8 - (rankHint - '0'))) {
                    continue;
                }
                if (pieceClass == Pawn.class && fileHint == null && col != target.col()) {
                    continue;
                }

                Position from = new Position(row, col);
                Move candidate = new Move(from, target, promotion);
                if (captureMarked && getPiece(target) == null && !isEnPassantCapture(candidate, piece)) {
                    continue;
                }
                if (validateMove(candidate, currentTurn).isEmpty()) {
                    matches.add(candidate);
                }
            }
        }

        if (matches.size() == 1) {
            return MoveResolution.ok(matches.get(0));
        }
        if (matches.size() > 1) {
            StringBuilder candidates = new StringBuilder();
            for (int i = 0; i < matches.size(); i++) {
                if (i > 0) {
                    candidates.append(", ");
                }
                Move m = matches.get(i);
                candidates.append(m.from().toNotation()).append(m.to().toNotation());
            }
            return MoveResolution.error(
                    "Ambiguous move '" + originalInput + "'. Specify source file or rank (candidates: "
                            + candidates + ").");
        }

        if (captureMarked && getPiece(target) == null
                && (pieceClass != Pawn.class || enPassantTarget == null || !target.equals(enPassantTarget))) {
            return MoveResolution.error("No piece to capture on " + target.toNotation() + ".");
        }
        return MoveResolution.error("No legal move matches '" + originalInput + "'.");
    }

    /**
     * Mengubah langkah menjadi Short Algebraic Notation (SAN). Hasilnya dapat
     * mencakup huruf buah, tangkapan, pembeda asal, promosi, dan rokade.
     */
    public String toSan(Move move, Color moverColor) {
        Piece piece = getPiece(move.from());
        if (piece == null) {
            return move.from().toNotation() + move.to().toNotation();
        }

        if (isCastlingAttempt(move, piece)) {
            return move.to().col() == 6 ? "O-O" : "O-O-O";
        }

        boolean isCapture = getPiece(move.to()) != null || isEnPassantCapture(move, piece);

        if (piece instanceof Pawn pawn) {
            StringBuilder sb = new StringBuilder();
            if (isCapture) {
                sb.append((char) ('a' + move.from().col())).append('x');
            }
            sb.append(move.to().toNotation());
            if (move.to().row() == pawn.getPromotionRow()) {
                char promo = move.promotion() == null ? 'Q' : Character.toUpperCase(move.promotion());
                sb.append('=').append(promo);
            }
            return sb.toString();
        }

        String pieceLetter = piece.getTypeCode().toUpperCase();
        String disambiguation = computeDisambiguation(piece, move.from(), move.to(), moverColor);
        return pieceLetter + disambiguation + (isCapture ? "x" : "") + move.to().toNotation();
    }

    /**
     * Menentukan file, baris, atau koordinat penuh yang dibutuhkan untuk
     * membedakan langkah SAN antara beberapa buah sejenis.
     */
    private String computeDisambiguation(Piece piece, Position from, Position to, Color moverColor) {
        List<Position> otherOrigins = new ArrayList<>();
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                if (row == from.row() && col == from.col()) {
                    continue;
                }
                Piece other = board[row][col];
                if (other != null && other.getColor() == moverColor && other.getClass() == piece.getClass()) {
                    Position otherPos = new Position(row, col);
                    if (validateMove(new Move(otherPos, to), moverColor).isEmpty()) {
                        otherOrigins.add(otherPos);
                    }
                }
            }
        }

        if (otherOrigins.isEmpty()) {
            return "";
        }

        boolean sameFile = false;
        boolean sameRank = false;
        for (Position other : otherOrigins) {
            if (other.col() == from.col()) {
                sameFile = true;
            }
            if (other.row() == from.row()) {
                sameRank = true;
            }
        }

        if (!sameFile) {
            return String.valueOf((char) ('a' + from.col()));
        }
        if (!sameRank) {
            return String.valueOf(8 - from.row());
        }
        return from.toNotation();
    }

    /**
     * Membuat seluruh langkah legal untuk satu warna dan mengubahnya ke SAN.
     * Langkah promosi direpresentasikan untuk setiap jenis buah pilihan.
     */
    public List<String> getLegalSanMoves(Color color) {
        Set<String> sanMoves = new TreeSet<>();
        char[] promoOptions = {'q', 'r', 'b', 'n'};

        for (int fromRow = 0; fromRow < 8; fromRow++) {
            for (int fromCol = 0; fromCol < 8; fromCol++) {
                Piece piece = board[fromRow][fromCol];
                if (piece == null || piece.getColor() != color) {
                    continue;
                }
                Position from = new Position(fromRow, fromCol);
                for (int toRow = 0; toRow < 8; toRow++) {
                    for (int toCol = 0; toCol < 8; toCol++) {
                        Position to = new Position(toRow, toCol);
                        Move move = new Move(from, to);
                        if (validateMove(move, color).isEmpty()) {
                            if (isPromotionMove(move, color)) {
                                for (char promo : promoOptions) {
                                    sanMoves.add(toSan(new Move(from, to, promo), color));
                                }
                            } else {
                                sanMoves.add(toSan(move, color));
                            }
                        }
                    }
                }
            }
        }
        return new ArrayList<>(sanMoves);
    }

    /**
     * Memvalidasi sebuah langkah tanpa mengubah papan.
     *
     * @return Optional kosong jika langkah legal, atau pesan yang menjelaskan
     *         mengapa langkah tidak legal
     */
    public Optional<String> validateMove(Move move, Color currentTurn) {
        if (move == null || move.from() == null || move.to() == null
                || !move.from().isValid() || !move.to().isValid()) {
            return Optional.of("Move coordinates are out of bounds.");
        }

        Position from = move.from();
        Position to = move.to();

        if (from.equals(to)) {
            return Optional.of("Source and destination squares cannot be the same.");
        }

        Piece piece = getPiece(from);
        if (piece == null) {
            return Optional.of("No piece at " + from.toNotation() + ".");
        }

        if (piece.getColor() != currentTurn) {
            return Optional.of("You can only move " + currentTurn.displayName() + " pieces.");
        }

        Piece target = getPiece(to);
        if (target != null && target.getColor() == currentTurn) {
            return Optional.of("Destination square is occupied by your own piece.");
        }

        if (isCastlingAttempt(move, piece)) {
            return validateCastling(move, piece, currentTurn);
        }

        if (!piece.isValidMove(from, to)) {
            return Optional.of("Illegal movement pattern for that piece.");
        }

        if (piece instanceof Pawn) {
            if (from.col() == to.col()) {
                if (target != null) {
                    return Optional.of("Pawns cannot capture straight ahead.");
                }
            } else if (target == null && !isEnPassantCapture(move, piece)) {
                return Optional.of("Pawns can only move diagonally when capturing.");
            }
        }

        if (!piece.canJump() && !isPathClear(from, to)) {
            return Optional.of("Path between " + from.toNotation() + " and " + to.toNotation() + " is blocked.");
        }

        if (leavesKingInCheck(move, currentTurn)) {
            return Optional.of("Move leaves your King in check.");
        }

        return Optional.empty();
    }

    /**
     * Memeriksa apakah setiap kotak di antara dua posisi kosong.
     * Kotak asal dan kotak tujuan tidak diperiksa.
     */
    public boolean isPathClear(Position from, Position to) {
        int stepRow = Integer.signum(to.row() - from.row());
        int stepCol = Integer.signum(to.col() - from.col());

        int currentRow = from.row() + stepRow;
        int currentCol = from.col() + stepCol;

        while (currentRow != to.row() || currentCol != to.col()) {
            if (board[currentRow][currentCol] != null) {
                return false;
            }
            currentRow += stepRow;
            currentCol += stepCol;
        }

        return true;
    }

    /**
     * Memeriksa apakah suatu kotak diserang oleh sekurang-kurangnya satu buah
     * berwarna tertentu. Pion menyerang secara diagonal, sedangkan buah lain
     * mengikuti pola gerakannya.
     */
    public boolean isSquareAttacked(Position target, Color byColor) {
        if (target == null || !target.isValid()) {
            return false;
        }

        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                Piece attacker = board[row][col];
                if (attacker == null || attacker.getColor() != byColor) {
                    continue;
                }
                Position pos = new Position(row, col);
                if (pos.equals(target)) {
                    continue;
                }

                if (attacker instanceof Pawn pawn) {
                    int diffRow = target.row() - pos.row();
                    int diffCol = Math.abs(target.col() - pos.col());
                    if (diffRow == pawn.getForwardDirection() && diffCol == 1) {
                        return true;
                    }
                } else if (attacker.isValidMove(pos, target)
                        && (attacker.canJump() || isPathClear(pos, target))) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Memeriksa apakah raja dari warna yang diminta sedang dalam keadaan check.
     */
    public boolean isInCheck(Color color) {
        Position kingPos = findKingPosition(color);
        if (kingPos == null) {
            return false;
        }
        return isSquareAttacked(kingPos, color.opposite());
    }

    /**
     * Mencari papan dan mengembalikan posisi raja dari warna yang diminta.
     */
    public Position findKingPosition(Color color) {
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                Piece piece = board[row][col];
                if (piece instanceof King && piece.getColor() == color) {
                    return new Position(row, col);
                }
            }
        }
        return null;
    }

    /**
     * Memeriksa apakah langkah pion merupakan tangkapan en passant yang sah
     * berdasarkan target en passant dan posisi pion yang bersebelahan.
     */
    private boolean isEnPassantCapture(Move move, Piece movingPiece) {
        if (!(movingPiece instanceof Pawn) || enPassantTarget == null || !move.to().equals(enPassantTarget)) {
            return false;
        }
        if (Math.abs(move.to().col() - move.from().col()) != 1 || getPiece(move.to()) != null) {
            return false;
        }
        Position capturedPawnPos = new Position(move.from().row(), move.to().col());
        Piece captured = getPiece(capturedPawnPos);
        return captured instanceof Pawn && captured.getColor() != movingPiece.getColor();
    }

    /**
     * Menjalankan langkah secara sementara untuk memastikan langkah tersebut
     * tidak membuat raja pemain yang bergerak menjadi check. Papan dikembalikan
     * ke keadaan semula sebelum method berakhir.
     */
    private boolean leavesKingInCheck(Move move, Color moverColor) {
        Piece movingPiece = getPiece(move.from());
        Piece capturedPiece = getPiece(move.to());
        boolean enPassant = isEnPassantCapture(move, movingPiece);
        Position enPassantCapturedPos = enPassant ? new Position(move.from().row(), move.to().col()) : null;
        Piece enPassantCapturedPiece = enPassant ? getPiece(enPassantCapturedPos) : null;

        board[move.to().row()][move.to().col()] = movingPiece;
        board[move.from().row()][move.from().col()] = null;
        if (enPassant) {
            board[enPassantCapturedPos.row()][enPassantCapturedPos.col()] = null;
        }
        try {
            return isInCheck(moverColor);
        } finally {
            board[move.from().row()][move.from().col()] = movingPiece;
            board[move.to().row()][move.to().col()] = capturedPiece;
            if (enPassant) {
                board[enPassantCapturedPos.row()][enPassantCapturedPos.col()] = enPassantCapturedPiece;
            }
        }
    }

    /**
     * Mendeteksi apakah langkah merupakan usaha rokade dengan memindahkan raja
     * dua kotak secara horizontal.
     */
    private boolean isCastlingAttempt(Move move, Piece piece) {
        return piece instanceof King
                && move.from().row() == move.to().row()
                && Math.abs(move.to().col() - move.from().col()) == 2;
    }

    /**
     * Memvalidasi rokade dengan memeriksa posisi raja dan benteng, status sudah
     * bergerak atau belum, jalur kosong, serta serangan pada kotak yang dilalui.
     */
    private Optional<String> validateCastling(Move move, Piece king, Color currentTurn) {
        int homeRow = currentTurn == Color.WHITE ? 7 : 0;
        if (move.from().row() != homeRow || move.from().col() != 4 || king.hasMoved()) {
            return Optional.of("Cannot castle: King has already moved or is not on its starting square.");
        }

        boolean kingside = move.to().col() == 6;
        Position rookFrom = new Position(homeRow, kingside ? 7 : 0);
        int step = kingside ? 1 : -1;

        Piece rook = getPiece(rookFrom);
        if (!(rook instanceof Rook) || rook.getColor() != currentTurn || rook.hasMoved()) {
            return Optional.of("Cannot castle: Rook is missing or has already moved.");
        }

        if (!isPathClear(move.from(), rookFrom)) {
            return Optional.of("Cannot castle: squares between King and Rook must be empty.");
        }

        Color enemy = currentTurn.opposite();
        if (isSquareAttacked(move.from(), enemy)) {
            return Optional.of("Cannot castle while in check.");
        }
        if (isSquareAttacked(new Position(homeRow, move.from().col() + step), enemy)) {
            return Optional.of("Cannot castle through an attacked square.");
        }
        if (isSquareAttacked(move.to(), enemy)) {
            return Optional.of("Cannot castle into check.");
        }

        return Optional.empty();
    }

    /**
     * Memeriksa apakah pion milik pemain yang sedang giliran bergerak menuju
     * baris promosi.
     */
    public boolean isPromotionMove(Move move, Color currentTurn) {
        if (move == null || move.from() == null || move.to() == null
                || !move.from().isValid() || !move.to().isValid()) {
            return false;
        }
        Piece piece = getPiece(move.from());
        return piece instanceof Pawn pawn
                && pawn.getColor() == currentTurn
                && move.to().row() == pawn.getPromotionRow();
    }

    /**
     * Memvalidasi dan menjalankan sebuah langkah, lalu memperbarui papan,
     * daftar buah tertangkap, keadaan en passant, riwayat langkah, dan keadaan
     * langkah khusus.
     *
     * @return Optional kosong jika berhasil, atau pesan error hasil validasi
     */
    public Optional<String> makeMove(Move move, Color currentTurn) {
        Optional<String> error = validateMove(move, currentTurn);
        if (error.isPresent()) {
            return error;
        }

        Piece piece = getPiece(move.from());
        boolean enPassant = isEnPassantCapture(move, piece);
        boolean castling = isCastlingAttempt(move, piece);
        String baseSan = toSan(move, currentTurn);

        Piece captured = enPassant
                ? getPiece(new Position(move.from().row(), move.to().col()))
                : getPiece(move.to());
        if (captured != null) {
            if (currentTurn == Color.WHITE) {
                capturedByWhite.add(captured);
            } else {
                capturedByBlack.add(captured);
            }
        }

        board[move.to().row()][move.to().col()] = piece;
        board[move.from().row()][move.from().col()] = null;
        piece.markMoved();

        if (enPassant) {
            board[move.from().row()][move.to().col()] = null;
        }

        if (castling) {
            int homeRow = move.from().row();
            boolean kingside = move.to().col() == 6;
            int rookFromCol = kingside ? 7 : 0;
            int rookToCol = kingside ? 5 : 3;
            Piece rook = board[homeRow][rookFromCol];
            board[homeRow][rookToCol] = rook;
            board[homeRow][rookFromCol] = null;
            rook.markMoved();
        }

        if (piece instanceof Pawn pawn && move.to().row() == pawn.getPromotionRow()) {
            board[move.to().row()][move.to().col()] = createPromotedPiece(currentTurn, move.promotion());
        }

        if (piece instanceof Pawn && Math.abs(move.to().row() - move.from().row()) == 2) {
            enPassantTarget = new Position((move.from().row() + move.to().row()) / 2, move.from().col());
        } else {
            enPassantTarget = null;
        }

        lastMove = move;

        Color opponent = currentTurn.opposite();
        String suffix = "";
        if (isCheckmate(opponent)) {
            suffix = "#";
        } else if (isInCheck(opponent)) {
            suffix = "+";
        }
        moveHistory.add(baseSan + suffix);

        return Optional.empty();
    }

    /**
     * Membuat buah hasil promosi berdasarkan kode pilihan pada langkah.
     * Jika kode tidak ada atau tidak dikenali, buah promosi menjadi ratu.
     */
    private Piece createPromotedPiece(Color color, Character promotionCode) {
        char code = promotionCode == null ? 'q' : Character.toLowerCase(promotionCode);
        return switch (code) {
            case 'r' -> new Rook(color);
            case 'b' -> new Bishop(color);
            case 'n' -> new Knight(color);
            default -> new Queen(color);
        };
    }

    /**
     * Memeriksa apakah warna yang diminta memiliki sekurang-kurangnya satu
     * langkah yang legal.
     */
    public boolean hasAnyLegalMove(Color color) {
        for (int fromRow = 0; fromRow < 8; fromRow++) {
            for (int fromCol = 0; fromCol < 8; fromCol++) {
                Piece piece = board[fromRow][fromCol];
                if (piece == null || piece.getColor() != color) {
                    continue;
                }
                Position from = new Position(fromRow, fromCol);
                for (int toRow = 0; toRow < 8; toRow++) {
                    for (int toCol = 0; toCol < 8; toCol++) {
                        Position to = new Position(toRow, toCol);
                        if (validateMove(new Move(from, to), color).isEmpty()) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    /**
     * Memeriksa apakah warna yang diminta mengalami skakmat: rajanya dalam check
     * dan tidak memiliki langkah legal.
     */
    public boolean isCheckmate(Color color) {
        return isInCheck(color) && !hasAnyLegalMove(color);
    }

    /**
     * Memeriksa apakah warna yang diminta mengalami stalemate: rajanya tidak
     * dalam check tetapi tidak memiliki langkah legal.
     */
    public boolean isStalemate(Color color) {
        return !isInCheck(color) && !hasAnyLegalMove(color);
    }
}
