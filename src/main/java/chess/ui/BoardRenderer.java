package chess.ui;

import chess.Board;
import chess.model.Color;
import chess.model.Move;
import chess.model.Position;
import chess.pieces.Piece;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Merender papan catur, panel informasi, warna terminal, dan ukuran tata letak
 * berdasarkan ukuran terminal saat ini.
 */
public final class BoardRenderer {

    private static final String LIGHT_SQUARE_BG = "\u001B[48;5;108m";
    private static final String DARK_SQUARE_BG = "\u001B[48;5;65m";
    private static final String LAST_MOVE_LIGHT_BG = "\u001B[48;5;185m";
    private static final String LAST_MOVE_DARK_BG = "\u001B[48;5;143m";
    private static final String CHECK_SQUARE_BG = "\u001B[48;5;160m";

    private static final String WHITE_PIECE_FG = "\u001B[1;97m";
    private static final String BLACK_PIECE_FG = "\u001B[38;5;233m";
    private static final String EMPTY_DOT_FG = "\u001B[38;5;240m";

    private static final String HEADER_FG = "\u001B[1;36m";
    private static final String BORDER_FG = "\u001B[38;5;244m";
    private static final String ACCENT_FG = "\u001B[1;33m";
    private static final String ERROR_FG = "\u001B[1;91m";
    private static final String INFO_FG = "\u001B[38;5;114m";
    private static final String MUTED_FG = "\u001B[38;5;245m";
    private static final String ANSI_RESET = "\u001B[0m";

    private static final String CLEAR_SCREEN = "\u001B[2J\u001B[H";
    private static final Pattern ANSI_PATTERN = Pattern.compile("\u001B\\[[0-9;]*m");

    /**
     * Menyimpan ukuran elemen tampilan papan dan panel berdasarkan luas terminal.
     *
     * @param cellWidth lebar satu kotak papan
     * @param cellHeight tinggi satu kotak papan
     * @param rankPrefixWidth lebar area angka baris di sebelah kiri papan
     * @param boardWidth lebar keseluruhan papan termasuk label baris
     * @param gapWidth jarak antara papan dan panel informasi
     * @param panelInnerWidth lebar isi panel informasi
     * @param stacked apakah papan dan panel ditampilkan vertikal
     * @param totalWidth lebar total konten yang dirender
     * @param leftMargin jarak tengah horizontal dari tepi terminal
     * @param topMargin jarak tengah vertikal dari tepi terminal
     */
    public record Layout(
            int cellWidth,
            int cellHeight,
            int rankPrefixWidth,
            int boardWidth,
            int gapWidth,
            int panelInnerWidth,
            boolean stacked,
            int totalWidth,
            int leftMargin,
            int topMargin) {
    }

    /**
     * Mencegah class utilitas ini dibuat sebagai objek.
     */
    private BoardRenderer() {
    }

    /**
     * Menghitung tata letak tampilan berdasarkan ukuran terminal.
     * Ukuran terminal yang kecil menghasilkan papan yang lebih ringkas atau
     * menampilkan papan dan panel secara bertumpuk.
     *
     * @param rawWidth lebar terminal
     * @param rawHeight tinggi terminal
     * @return ukuran dan margin yang digunakan oleh fungsi render
     */
    public static Layout computeLayout(int rawWidth, int rawHeight) {
        int termWidth = rawWidth > 0 ? rawWidth : 80;
        int termHeight = rawHeight > 0 ? rawHeight : 24;

        int cellWidth;
        int cellHeight;
        int rankPrefixWidth;
        int gapWidth;
        int panelInnerWidth;
        boolean stacked = false;

        if (termWidth >= 140 && termHeight >= 48) {
            cellHeight = 5;
            cellWidth = 11;
            rankPrefixWidth = 4;
            gapWidth = 4;
            int boardW = rankPrefixWidth + 8 * cellWidth;
            panelInnerWidth = Math.max(36, Math.min(50, termWidth - boardW - gapWidth - 6));
        } else if (termWidth >= 100 && termHeight >= 32) {
            cellHeight = 3;
            cellWidth = 7;
            rankPrefixWidth = 4;
            gapWidth = 4;
            int boardW = rankPrefixWidth + 8 * cellWidth;
            panelInnerWidth = Math.max(34, Math.min(44, termWidth - boardW - gapWidth - 4));
        } else if (termWidth >= 82 && termHeight >= 32) {
            cellHeight = 3;
            cellWidth = 5;
            rankPrefixWidth = 4;
            gapWidth = 3;
            int boardW = rankPrefixWidth + 8 * cellWidth;
            panelInnerWidth = Math.max(32, Math.min(38, termWidth - boardW - gapWidth - 4));
        } else if (termWidth >= 64) {
            cellHeight = 1;
            cellWidth = 3;
            rankPrefixWidth = 3;
            gapWidth = 3;
            int boardW = rankPrefixWidth + 8 * cellWidth;
            panelInnerWidth = Math.max(32, Math.min(40, termWidth - boardW - gapWidth - 2));
        } else {
            stacked = true;
            cellHeight = 1;
            cellWidth = 3;
            rankPrefixWidth = 3;
            gapWidth = 0;
            panelInnerWidth = Math.max(25, Math.min(40, termWidth - 2));
        }

        int boardWidth = rankPrefixWidth + 8 * cellWidth;
        int totalWidth = stacked
                ? Math.max(boardWidth, panelInnerWidth + 2)
                : boardWidth + gapWidth + (panelInnerWidth + 2);
        int leftMargin = Math.max(0, (termWidth - totalWidth) / 2);

        int boardRows = 8 * cellHeight + 1;
        int contentHeight = stacked
                ? 3 + boardRows + 1 + 10 + 2
                : 3 + Math.max(boardRows, 10) + 2;
        int topMargin = Math.max(0, (termHeight - contentHeight - 4) / 3);

        return new Layout(
                cellWidth,
                cellHeight,
                rankPrefixWidth,
                boardWidth,
                gapWidth,
                panelInnerWidth,
                stacked,
                totalWidth,
                leftMargin,
                topMargin);
    }

    /**
     * Merender papan menggunakan ukuran terminal default 80 x 24.
     *
     * @param board papan yang akan ditampilkan
     * @param perspective sisi pandang Putih atau Hitam
     * @param statusMessage pesan status di bagian bawah layar
     * @param isError apakah pesan status merupakan pesan error
     * @param clearScreen apakah layar terminal harus dibersihkan sebelum render
     * @return teks ANSI yang berisi tampilan papan lengkap
     */
    public static String render(
            Board board,
            Color perspective,
            String statusMessage,
            boolean isError,
            boolean clearScreen) {
        return render(board, perspective, statusMessage, isError, clearScreen, 80, 24);
    }

    /**
     * Merender seluruh tampilan papan, termasuk header, papan, panel informasi,
     * pesan status, warna ANSI, dan pemusatan pada ukuran terminal tertentu.
     */
    public static String render(
            Board board,
            Color perspective,
            String statusMessage,
            boolean isError,
            boolean clearScreen,
            int termWidth,
            int termHeight) {
        Layout layout = computeLayout(termWidth, termHeight);
        String margin = " ".repeat(layout.leftMargin());
        int headerInnerWidth = layout.totalWidth() - 2;

        StringBuilder out = new StringBuilder();
        if (clearScreen) {
            out.append(CLEAR_SCREEN);
            if (layout.topMargin() > 0) {
                out.append("\n".repeat(layout.topMargin()));
            }
        }

        // Kotak header paling atas
        out.append(margin).append(BORDER_FG).append("╭").append("─".repeat(headerInnerWidth)).append("╮").append(ANSI_RESET).append('\n');
        String title = HEADER_FG + " ♔ CHESS CLI" + ANSI_RESET
                + MUTED_FG + "  •  SAN: e4, Nf3, O-O  •  Tab: autocomplete" + ANSI_RESET;
        out.append(margin).append(BORDER_FG).append("│").append(ANSI_RESET)
                .append(padRightVisible(truncateVisible(title, headerInnerWidth), headerInnerWidth))
                .append(BORDER_FG).append("│").append(ANSI_RESET).append('\n');
        out.append(margin).append(BORDER_FG).append("╰").append("─".repeat(headerInnerWidth)).append("╯").append(ANSI_RESET).append('\n');

        List<String> leftLines = buildBoardColumn(board, perspective, layout);
        int targetPanelHeight = layout.stacked() ? 10 : Math.max(10, 8 * layout.cellHeight() + 1);
        List<String> rightLines = buildInfoPanel(board, perspective, layout, targetPanelHeight);

        if (layout.stacked()) {
            for (String left : leftLines) {
                out.append(margin).append(left).append('\n');
            }
            out.append('\n');
            for (String right : rightLines) {
                out.append(margin).append(right).append('\n');
            }
        } else {
            int rows = Math.max(leftLines.size(), rightLines.size());
            String gap = " ".repeat(layout.gapWidth());
            for (int i = 0; i < rows; i++) {
                String left = i < leftLines.size() ? leftLines.get(i) : "";
                String right = i < rightLines.size() ? rightLines.get(i) : "";
                out.append(margin)
                        .append(padRightVisible(left, layout.boardWidth()))
                        .append(gap)
                        .append(right)
                        .append('\n');
            }
        }

        int maxStatusWidth = Math.max(20, (termWidth > 0 ? termWidth : 80) - layout.leftMargin());
        if (statusMessage != null && !statusMessage.isBlank()) {
            String color = isError ? ERROR_FG : INFO_FG;
            out.append(margin).append(color).append(truncateVisible(statusMessage, maxStatusWidth)).append(ANSI_RESET).append('\n');
        } else {
            out.append(margin).append(MUTED_FG).append(truncateVisible("Type 'help' for commands.", maxStatusWidth)).append(ANSI_RESET).append('\n');
        }

        return out.toString();
    }

    /**
     * Membuat baris teks untuk kolom papan catur. Urutan baris dan kolom dibalik
     * ketika perspektif pemain adalah Hitam.
     */
    private static List<String> buildBoardColumn(Board board, Color perspective, Layout layout) {
        List<String> lines = new ArrayList<>();
        boolean whiteView = perspective == Color.WHITE;
        Move lastMove = board.getLastMove();
        Position checkedKing = board.isInCheck(perspective) ? board.findKingPosition(perspective) : null;
        Position opponentCheckedKing = board.isInCheck(perspective.opposite())
                ? board.findKingPosition(perspective.opposite())
                : null;

        int cellWidth = layout.cellWidth();
        int cellHeight = layout.cellHeight();
        int midRow = cellHeight / 2;
        int leftPad = (cellWidth - 1) / 2;
        int rightPad = cellWidth - 1 - leftPad;
        String emptyRowSpaces = " ".repeat(cellWidth);
        String blankPrefix = " ".repeat(layout.rankPrefixWidth());
        String rankTrailing = " ".repeat(Math.max(1, layout.rankPrefixWidth() - 2));

        for (int displayRow = 0; displayRow < 8; displayRow++) {
            int row = whiteView ? displayRow : 7 - displayRow;
            int rankNumber = 8 - row;

            for (int subRow = 0; subRow < cellHeight; subRow++) {
                StringBuilder rowBuilder = new StringBuilder();
                if (subRow == midRow) {
                    rowBuilder.append(MUTED_FG).append(' ').append(rankNumber).append(rankTrailing).append(ANSI_RESET);
                } else {
                    rowBuilder.append(blankPrefix);
                }

                for (int displayCol = 0; displayCol < 8; displayCol++) {
                    int col = whiteView ? displayCol : 7 - displayCol;
                    Position pos = Position.of(row, col);
                    String bg = resolveSquareBackground(pos, lastMove, checkedKing, opponentCheckedKing);

                    Piece piece = board.getPiece(pos);
                    if (piece == null) {
                        if (cellHeight == 1 && subRow == midRow) {
                            rowBuilder.append(bg).append(EMPTY_DOT_FG)
                                    .append(" ".repeat(leftPad)).append('\u00B7').append(" ".repeat(rightPad))
                                    .append(ANSI_RESET);
                        } else {
                            rowBuilder.append(bg).append(emptyRowSpaces).append(ANSI_RESET);
                        }
                    } else {
                        String fg = piece.isWhite() ? WHITE_PIECE_FG : BLACK_PIECE_FG;
                        String artLine = PieceArt.getSpriteLine(piece, cellHeight, subRow);
                        int artWidth = visibleLength(artLine);
                        int artLeftPad = Math.max(0, (cellWidth - artWidth) / 2);
                        int artRightPad = Math.max(0, cellWidth - artWidth - artLeftPad);
                        rowBuilder.append(bg).append(fg)
                                .append(" ".repeat(artLeftPad)).append(artLine).append(" ".repeat(artRightPad))
                                .append(ANSI_RESET);
                    }
                }
                lines.add(rowBuilder.toString());
            }
        }

        StringBuilder filesLine = new StringBuilder();
        filesLine.append(blankPrefix).append(MUTED_FG);
        for (int displayCol = 0; displayCol < 8; displayCol++) {
            int col = whiteView ? displayCol : 7 - displayCol;
            char fileLetter = (char) ('a' + col);
            filesLine.append(" ".repeat(leftPad)).append(fileLetter).append(" ".repeat(rightPad));
        }
        filesLine.append(ANSI_RESET);
        lines.add(filesLine.toString());
        return lines;
    }

    /**
     * Menentukan warna latar kotak berdasarkan pola papan, langkah terakhir,
     * dan posisi raja yang sedang check.
     */
    private static String resolveSquareBackground(
            Position pos,
            Move lastMove,
            Position checkedKing,
            Position opponentCheckedKing) {
        if (pos.equals(checkedKing) || pos.equals(opponentCheckedKing)) {
            return CHECK_SQUARE_BG;
        }
        boolean isLight = (pos.row() + pos.col()) % 2 == 0;
        boolean isLastMoveSquare = lastMove != null
                && (pos.equals(lastMove.from()) || pos.equals(lastMove.to()));
        if (isLastMoveSquare) {
            return isLight ? LAST_MOVE_LIGHT_BG : LAST_MOVE_DARK_BG;
        }
        return isLight ? LIGHT_SQUARE_BG : DARK_SQUARE_BG;
    }

    /**
     * Membuat panel samping yang berisi giliran, status permainan, jumlah buah
     * tertangkap, material, riwayat langkah, dan petunjuk kontrol.
     */
    private static List<String> buildInfoPanel(
            Board board,
            Color perspective,
            Layout layout,
            int targetHeight) {
        int innerWidth = layout.panelInnerWidth();
        List<String> lines = new ArrayList<>();
        lines.add(BORDER_FG + "╭" + "─".repeat(innerWidth) + "╮" + ANSI_RESET);

        // Giliran dan status permainan
        String stateBadge = "";
        switch (board.getGameStatus(perspective)) {
            case CHECKMATE -> stateBadge = "  " + ERROR_FG + "CHECKMATE!" + ANSI_RESET;
            case STALEMATE -> stateBadge = "  " + ACCENT_FG + "STALEMATE" + ANSI_RESET;
            case CHECK -> stateBadge = "  " + ERROR_FG + "CHECK!" + ANSI_RESET;
            case ONGOING -> { }
        }
        String turnLine = " Turn: " + HEADER_FG + perspective.displayName() + ANSI_RESET + stateBadge;
        lines.add(frameLine(turnLine, innerWidth));

        // Buah tertangkap dan selisih material
        int balance = board.getMaterialBalance(Color.WHITE);
        String whiteAdv = balance > 0 ? " (+" + balance + ")" : "";
        String blackAdv = balance < 0 ? " (+" + (-balance) + ")" : "";
        int maxCapSymbols = Math.max(5, (innerWidth - 15) / 2);
        lines.add(frameLine(
                " W cap: " + formatCaptured(board.getCapturedPieces(Color.WHITE), maxCapSymbols)
                        + ACCENT_FG + whiteAdv + ANSI_RESET,
                innerWidth));
        lines.add(frameLine(
                " B cap: " + formatCaptured(board.getCapturedPieces(Color.BLACK), maxCapSymbols)
                        + ACCENT_FG + blackAdv + ANSI_RESET,
                innerWidth));

        // Bagian riwayat langkah
        lines.add(BORDER_FG + "├─ Move History " + "─".repeat(Math.max(1, innerWidth - 15)) + "┤" + ANSI_RESET);

        boolean showControls = targetHeight >= 16;
        int fixedOtherRows = 6 + (showControls ? 3 : 0);
        int historyRowsCount = Math.max(4, targetHeight - fixedOtherRows);

        List<String> history = board.getMoveHistory();
        List<String> historyLines = formatMoveHistoryRows(history, historyRowsCount);
        for (String historyRow : historyLines) {
            lines.add(frameLine(" " + historyRow, innerWidth));
        }

        if (showControls) {
            lines.add(BORDER_FG + "├─ Controls " + "─".repeat(Math.max(1, innerWidth - 11)) + "┤" + ANSI_RESET);
            lines.add(frameLine(" " + MUTED_FG + "SAN: e4, Nf3, Bxc4, O-O" + ANSI_RESET, innerWidth));
            lines.add(frameLine(" " + MUTED_FG + "Tab: moves • new • quit" + ANSI_RESET, innerWidth));
        }

        lines.add(BORDER_FG + "╰" + "─".repeat(innerWidth) + "╯" + ANSI_RESET);
        return lines;
    }

    /**
     * Mengubah daftar riwayat langkah menjadi baris bernomor per pasangan
     * langkah Putih dan Hitam. Hanya riwayat terakhir yang ditampilkan jika
     * jumlah langkah melebihi tinggi panel.
     */
    private static List<String> formatMoveHistoryRows(List<String> history, int maxRows) {
        List<String> rows = new ArrayList<>();
        if (history.isEmpty()) {
            rows.add(MUTED_FG + "(no moves yet)" + ANSI_RESET);
            while (rows.size() < maxRows) {
                rows.add("");
            }
            return rows;
        }

        int totalPairs = (history.size() + 1) / 2;
        int startPair = Math.max(0, totalPairs - maxRows);
        for (int pairIndex = startPair; pairIndex < totalPairs; pairIndex++) {
            int whiteIdx = pairIndex * 2;
            int blackIdx = whiteIdx + 1;
            String whiteMove = history.get(whiteIdx);
            String blackMove = blackIdx < history.size() ? history.get(blackIdx) : "";
            rows.add(String.format("%2d. %-9s %-9s", pairIndex + 1, whiteMove, blackMove).trim());
        }
        while (rows.size() < maxRows) {
            rows.add("");
        }
        return rows;
    }

    /**
     * Mengubah daftar buah tertangkap menjadi simbol yang dipisahkan spasi.
     * Tampilan dibatasi agar tidak melampaui ukuran panel.
     */
    private static String formatCaptured(List<Piece> captured, int maxCount) {
        if (captured.isEmpty()) {
            return MUTED_FG + "-" + ANSI_RESET;
        }
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (Piece piece : captured) {
            if (count >= maxCount) {
                sb.append("…");
                break;
            }
            if (count > 0) {
                sb.append(' ');
            }
            sb.append(piece.getSymbol());
            count++;
        }
        return sb.toString();
    }

    /**
     * Membungkus satu baris konten di antara garis tepi panel.
     */
    private static String frameLine(String content, int innerWidth) {
        return BORDER_FG + "│" + ANSI_RESET
                + padRightVisible(truncateVisible(content, innerWidth), innerWidth)
                + BORDER_FG + "│" + ANSI_RESET;
    }

<<<<<<< HEAD:src/main/java/chess/BoardRenderer.java
    /**
     * Menghitung panjang teks yang benar-benar terlihat, tanpa kode warna ANSI
     * dan karakter penambah lebar simbol tertentu.
     */
    static int visibleLength(String text) {
=======
    public static int visibleLength(String text) {
>>>>>>> 339b03141e818bbc28c7caa0e1455f535558a52f:src/main/java/chess/ui/BoardRenderer.java
        String clean = ANSI_PATTERN.matcher(text).replaceAll("").replace("\uFE0E", "");
        return clean.length();
    }

    /**
     * Menambahkan spasi di kanan teks sampai mencapai lebar terlihat yang diminta.
     */
    private static String padRightVisible(String text, int targetWidth) {
        int len = visibleLength(text);
        if (len >= targetWidth) {
            return text;
        }
        return text + " ".repeat(targetWidth - len);
    }

    /**
     * Memotong teks berdasarkan panjang terlihat agar tidak melampaui lebar
     * maksimum terminal. Kode ANSI dipertahankan agar warna tetap berfungsi,
     * dan hasil dipotong diberi tanda elipsis.
     */
    private static String truncateVisible(String text, int maxVisible) {
        if (visibleLength(text) <= maxVisible) {
            return text;
        }
        StringBuilder sb = new StringBuilder();
        int visible = 0;
        int i = 0;
        while (i < text.length() && visible < maxVisible - 1) {
            char c = text.charAt(i);
            if (c == '\u001B') {
                int end = text.indexOf('m', i);
                if (end != -1) {
                    sb.append(text, i, end + 1);
                    i = end + 1;
                    continue;
                }
            }
            sb.append(c);
            if (c != '\uFE0E') {
                visible++;
            }
            i++;
        }
        sb.append('…').append(ANSI_RESET);
        return sb.toString();
    }
}
