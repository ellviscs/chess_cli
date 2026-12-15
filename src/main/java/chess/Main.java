package chess;

import chess.engine.api.ChessSearchEngine;
import chess.engine.model.SearchConfig;
import chess.engine.model.SearchResult;
import chess.engine.search.AlphaBetaSearchEngine;
import chess.model.Color;
import chess.model.GameStatus;
import chess.model.Move;
import chess.puzzle.PuzzleCliRunner;
import chess.ui.BoardRenderer;
import chess.ui.MenuRenderer;
import org.jline.reader.Candidate;
import org.jline.reader.Completer;
import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.UserInterruptException;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Titik masuk aplikasi terminal chess CLI.
 *
 * <p>Class ini menyediakan menu pemilihan mode permainan di awal (Mode Normal vs AI,
 * Mode Normal 2 Pemain, dan Mode Puzzle 10 Level) serta mengatur terminal JLine,
 * giliran pemain, perintah pengguna, dan interaksi promosi pion.</p>
 */
public class Main {

    /** Daftar perintah mode normal yang ditampilkan sebagai saran pelengkapan otomatis. */
    private static final List<String> NORMAL_COMMANDS = List.of(
            "help", "new", "reset", "resign", "menu", "quit", "exit");

    private static final List<String> MENU_COMMANDS = List.of(
            "1", "2", "3", "4", "single", "two", "pvp", "puzzle", "quit", "exit");

    private static final boolean IS_WINDOWS = System.getProperty("os.name", "")
            .toLowerCase(Locale.ROOT)
            .contains("win");

    /**
     * Memulai aplikasi terminal Chess CLI dengan menu pemilihan mode permainan.
     *
     * @param args argumen baris perintah yang diterima aplikasi
     * @throws IOException jika proses terminal atau keluaran terminal gagal
     */
    public static void main(String[] args) throws IOException {
        boolean interactive = System.console() != null;
        if (!interactive) {
            Logger.getLogger("org.jline").setLevel(Level.SEVERE);
        }

        try (Terminal terminal = createTerminal(interactive)) {
            boolean richTerminal = interactive && !isDumbTerminal(terminal);

            AtomicReference<Supplier<List<String>>> completerRef = new AtomicReference<>(() -> MENU_COMMANDS);

            Completer completer = (reader, line, candidates) -> {
                for (String suggestion : completerRef.get().get()) {
                    candidates.add(new Candidate(suggestion));
                }
            };

            LineReader reader = LineReaderBuilder.builder()
                    .terminal(terminal)
                    .completer(completer)
                    .option(LineReader.Option.DISABLE_EVENT_EXPANSION, true)
                    .build();

            Set<Integer> solvedPuzzleLevels = new HashSet<>();
            String menuMessage = null;
            boolean menuError = false;

            while (true) {
                completerRef.set(() -> MENU_COMMANDS);
                int w = termWidth(terminal, richTerminal);
                int h = termHeight(terminal, richTerminal);
                int boxWidth = MenuRenderer.mainMenuBoxWidth(w);
                int leftMargin = MenuRenderer.computeMenuMargin(w, boxWidth);
                String promptIndent = richTerminal ? " ".repeat(leftMargin) : "";

                terminal.writer().print(MenuRenderer.renderMainMenu(richTerminal, w, h, menuMessage, menuError));
                terminal.flush();

                String rawChoice;
                try {
                    rawChoice = reader.readLine(promptIndent + "Select (1-4) > ");
                } catch (UserInterruptException | EndOfFileException e) {
                    terminal.writer().println("\n" + promptIndent + "Game exited.");
                    terminal.flush();
                    break;
                }

                if (rawChoice == null) {
                    break;
                }
                String choice = rawChoice.trim().toLowerCase(Locale.ROOT);
                if (choice.isEmpty()) {
                    continue;
                }

                menuMessage = null;
                menuError = false;

                PuzzleCliRunner.FlowAction action;
                if (choice.equals("1") || choice.equals("single") || choice.equals("single player")
                        || choice.equals("singleplayer") || choice.equals("normal") || choice.equals("ai")
                        || choice.equals("vs ai")) {
                    action = runNormalMode(terminal, reader, richTerminal, completerRef, true);
                } else if (choice.equals("2") || choice.equals("two") || choice.equals("two player")
                        || choice.equals("twoplayer") || choice.equals("pvp") || choice.equals("2p")) {
                    action = runNormalMode(terminal, reader, richTerminal, completerRef, false);
                } else if (choice.equals("3") || choice.equals("puzzle")) {
                    action = PuzzleCliRunner.run(terminal, reader, richTerminal, completerRef, solvedPuzzleLevels);
                } else if (choice.equals("4") || choice.equals("quit") || choice.equals("exit")) {
                    terminal.writer().println("Game exited.");
                    terminal.flush();
                    break;
                } else {
                    menuMessage = "Invalid option: '" + rawChoice.trim() + "'. Choose 1, 2, 3, or 4.";
                    menuError = true;
                    continue;
                }

                if (action == PuzzleCliRunner.FlowAction.EXIT_APP) {
                    break;
                }
            }
        }
    }

    private static PuzzleCliRunner.FlowAction runNormalMode(
            Terminal terminal,
            LineReader reader,
            boolean interactive,
            AtomicReference<Supplier<List<String>>> completerRef,
            boolean vsAi) {

        Board board = new Board();
        Color humanColor = Color.WHITE;
        Color aiColor = Color.BLACK;
        ChessSearchEngine engine = vsAi ? new AlphaBetaSearchEngine() : null;
        SearchConfig aiConfig = vsAi ? new SearchConfig(4, 2000L, true, true) : null;

        Color[] turnHolder = {Color.WHITE};
        String statusMessage = null;
        boolean statusIsError = false;

        while (true) {
            Color currentTurn = turnHolder[0];
            Color perspective = vsAi ? humanColor : currentTurn;
            GameStatus status = board.getGameStatus(currentTurn);
            boolean checkmate = status == GameStatus.CHECKMATE;
            boolean stalemate = status == GameStatus.STALEMATE;

            if (checkmate) {
                statusMessage = "Checkmate! " + currentTurn.opposite().displayName() + " wins.";
                statusIsError = false;
            } else if (stalemate) {
                statusMessage = "Stalemate! The game is a draw.";
                statusIsError = false;
            }

            completerRef.set(() -> {
                List<String> suggestions = new ArrayList<>(board.getLegalSanMoves(turnHolder[0]));
                suggestions.addAll(NORMAL_COMMANDS);
                return suggestions;
            });

            int w = termWidth(terminal, interactive);
            int h = termHeight(terminal, interactive);
            int effectiveLeftMargin = BoardRenderer.computeLeftMargin(w, h);
            String promptIndent = interactive ? " ".repeat(effectiveLeftMargin) : "";

            terminal.writer().print(BoardRenderer.render(
                    board, perspective, statusMessage, statusIsError, interactive, w, h));
            terminal.flush();

            if (checkmate || stalemate) {
                return PuzzleCliRunner.FlowAction.EXIT_APP;
            }

            if (vsAi && currentTurn == aiColor) {
                terminal.writer().println(promptIndent + "AI (Black) is thinking...");
                terminal.flush();

                SearchResult result = engine.searchBestMove(board, aiColor, aiConfig);
                if (result == null || result.bestMove() == null) {
                    terminal.writer().println(promptIndent + "AI failed to find a legal move.");
                    terminal.flush();
                    return PuzzleCliRunner.FlowAction.EXIT_APP;
                }

                Optional<String> aiError = board.makeMove(result.bestMove(), aiColor);
                if (aiError.isPresent()) {
                    terminal.writer().println(promptIndent + "AI error: " + aiError.get());
                    terminal.flush();
                    return PuzzleCliRunner.FlowAction.EXIT_APP;
                }

                List<String> history = board.getMoveHistory();
                int moveNum = (history.size() + 1) / 2;
                String lastSan = history.get(history.size() - 1);
                statusMessage = "AI: " + moveNum + "... " + lastSan;
                statusIsError = false;
                turnHolder[0] = humanColor;
                continue;
            }

            String rawInput;
            try {
                rawInput = reader.readLine(promptIndent + currentTurn.displayName() + " to move > ");
            } catch (UserInterruptException | EndOfFileException e) {
                terminal.writer().println("\n" + promptIndent + "Game exited.");
                terminal.flush();
                return PuzzleCliRunner.FlowAction.EXIT_APP;
            }

            if (rawInput == null) {
                return PuzzleCliRunner.FlowAction.EXIT_APP;
            }
            String trimmed = rawInput.trim();
            if (trimmed.isEmpty()) {
                continue;
            }

            String command = trimmed.toLowerCase(Locale.ROOT);
            if (command.equals("quit") || command.equals("exit")) {
                terminal.writer().println("Game exited.");
                terminal.flush();
                return PuzzleCliRunner.FlowAction.EXIT_APP;
            }
            if (command.equals("menu")) {
                return PuzzleCliRunner.FlowAction.MAIN_MENU;
            }
            if (command.equals("resign")) {
                terminal.writer().println(currentTurn.displayName() + " resigns. "
                        + currentTurn.opposite().displayName() + " wins!");
                terminal.flush();
                return PuzzleCliRunner.FlowAction.EXIT_APP;
            }
            if (command.equals("new") || command.equals("reset")) {
                board.resetBoard();
                turnHolder[0] = Color.WHITE;
                statusMessage = "Started a new game.";
                statusIsError = false;
                continue;
            }
            if (command.equals("help")) {
                statusMessage = "SAN: e4, Nf3, Bxc4, exd5, Nbd2, e8=Q, O-O | Cmds: new, resign, menu, quit";
                statusIsError = false;
                continue;
            }

            Board.MoveResolution resolution = board.resolveMove(trimmed, currentTurn);
            if (!resolution.isSuccess()) {
                statusMessage = "Illegal move: " + resolution.error();
                statusIsError = true;
                continue;
            }

            Move move = resolution.move();
            if (board.isPromotionMove(move, currentTurn) && move.promotion() == null) {
                char promoChoice = promptPromotion(reader, terminal, promptIndent);
                move = new Move(move.from(), move.to(), promoChoice);
            }

            Optional<String> moveError = board.makeMove(move, currentTurn);
            if (moveError.isPresent()) {
                statusMessage = "Illegal move: " + moveError.get();
                statusIsError = true;
                continue;
            }

            List<String> history = board.getMoveHistory();
            int moveNum = (history.size() + 1) / 2;
            String lastSan = history.get(history.size() - 1);
            String prefix = currentTurn == Color.WHITE ? moveNum + ". " : moveNum + "... ";
            statusMessage = "Last move: " + prefix + lastSan;
            statusIsError = false;
            turnHolder[0] = currentTurn.opposite();
        }
    }

    private static Terminal createTerminal(boolean interactive) throws IOException {
        if (interactive) {
            try {
                return TerminalBuilder.builder()
                        .system(true)
                        .dumb(true)
                        .encoding(StandardCharsets.UTF_8)
                        .build();
            } catch (IOException | RuntimeException ignored) {
                // Fall back to a UTF-8 dumb terminal when native/system terminal setup fails.
            }
        }
        return TerminalBuilder.builder()
                .system(true)
                .type(Terminal.TYPE_DUMB)
                .dumb(true)
                .encoding(StandardCharsets.UTF_8)
                .build();
    }

    private static boolean isDumbTerminal(Terminal terminal) {
        if (terminal == null || terminal.getType() == null) {
            return true;
        }
        return terminal.getType().startsWith(Terminal.TYPE_DUMB);
    }

    public static int termWidth(Terminal terminal, boolean interactive) {
        if (interactive && terminal.getWidth() > 0) {
            return IS_WINDOWS ? Math.max(40, terminal.getWidth() - 1) : terminal.getWidth();
        }
        return 80;
    }

    public static int termHeight(Terminal terminal, boolean interactive) {
        return interactive && terminal.getHeight() > 0 ? terminal.getHeight() : 24;
    }

    /**
     * Meminta pemain memilih buah promosi ketika pion mencapai baris terakhir.
     *
     * <p>Input yang diterima adalah Q, R, B, atau N. Input kosong, interupsi,
     * atau EOF menggunakan pilihan default ratu. Input lain akan ditolak dan
     * pengguna diminta memasukkan pilihan kembali.</p>
     *
     * @param reader pembaca input JLine
     * @param terminal terminal tempat pesan ditampilkan
     * @param promptIndent spasi kiri agar prompt mengikuti margin papan
     * @return huruf pilihan promosi dalam bentuk huruf kecil
     */
    public static char promptPromotion(LineReader reader, Terminal terminal, String promptIndent) {
        while (true) {
            String input;
            try {
                input = reader.readLine(promptIndent + "Promote pawn to (Q/R/B/N) [Q]: ");
            } catch (UserInterruptException | EndOfFileException e) {
                return 'q';
            }
            if (input == null) {
                return 'q';
            }
            String trimmed = input.trim().toLowerCase(Locale.ROOT);
            if (trimmed.isEmpty()) {
                return 'q';
            }
            char choice = trimmed.charAt(0);
            if (trimmed.length() == 1 && (choice == 'q' || choice == 'r' || choice == 'b' || choice == 'n')) {
                return choice;
            }
            terminal.writer().println(promptIndent + "Please enter Q, R, B, or N.");
            terminal.flush();
        }
    }
}
