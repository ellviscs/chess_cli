package chess.puzzle;

import chess.Main;
import chess.engine.model.PuzzleMoveEvaluation;
import chess.model.Color;
import chess.model.Move;
import chess.ui.BoardRenderer;
import chess.ui.MenuRenderer;
import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.UserInterruptException;
import org.jline.terminal.Terminal;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * Menjalankan alur interaktif Mode Puzzle di terminal sesuai flowchart permainan:
 * pilih level -> selesaikan tantangan -> apakah berhasil -> lanjut/ulangi/keluar.
 */
public final class PuzzleCliRunner {

    public enum FlowAction {
        MAIN_MENU,
        EXIT_APP
    }

    private enum ChallengeNext {
        NEXT_LEVEL,
        RETRY_LEVEL,
        LEVEL_SELECT,
        MAIN_MENU,
        EXIT_APP
    }

    private static final List<String> PUZZLE_COMMANDS = List.of(
            "hint", "retry", "reset", "levels", "menu", "help", "quit", "exit");

    private static final List<String> LEVEL_SELECT_COMMANDS = List.of(
            "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "menu", "quit", "exit");

    private PuzzleCliRunner() {
    }

    public static FlowAction run(
            Terminal terminal,
            LineReader reader,
            boolean interactive,
            AtomicReference<Supplier<List<String>>> completerRef,
            Set<Integer> solvedLevels) {

        String menuMessage = null;
        boolean menuIsError = false;

        while (true) {
            int defaultLevel = findDefaultLevel(solvedLevels);
            Integer selectedLevel = promptLevelSelection(
                    terminal, reader, interactive, completerRef, solvedLevels, defaultLevel, menuMessage, menuIsError);
            if (selectedLevel == null) {
                return FlowAction.EXIT_APP;
            }
            if (selectedLevel == 0) {
                return FlowAction.MAIN_MENU;
            }

            int currentLevel = selectedLevel;
            menuMessage = null;
            menuIsError = false;

            while (true) {
                Optional<PuzzleLevel> levelOpt = PuzzleRepository.getByLevel(currentLevel);
                if (levelOpt.isEmpty()) {
                    break;
                }

                ChallengeNext next = runChallenge(
                        terminal, reader, interactive, completerRef, solvedLevels, levelOpt.get());

                switch (next) {
                    case NEXT_LEVEL -> currentLevel++;
                    case RETRY_LEVEL -> { /* ulangi currentLevel */ }
                    case LEVEL_SELECT -> {
                        currentLevel = -1;
                    }
                    case MAIN_MENU -> {
                        return FlowAction.MAIN_MENU;
                    }
                    case EXIT_APP -> {
                        return FlowAction.EXIT_APP;
                    }
                }

                if (currentLevel < 1) {
                    break;
                }
            }
        }
    }

    private static int findDefaultLevel(Set<Integer> solvedLevels) {
        for (PuzzleLevel level : PuzzleRepository.getAll()) {
            if (!solvedLevels.contains(level.level())) {
                return level.level();
            }
        }
        return 1;
    }

    /**
     * @return level 1..10, {@code 0} untuk kembali ke menu utama, atau {@code null} untuk keluar aplikasi.
     */
    private static Integer promptLevelSelection(
            Terminal terminal,
            LineReader reader,
            boolean interactive,
            AtomicReference<Supplier<List<String>>> completerRef,
            Set<Integer> solvedLevels,
            int defaultLevel,
            String initialMessage,
            boolean initialIsError) {

        String message = initialMessage;
        boolean isError = initialIsError;
        List<PuzzleLevel> levels = PuzzleRepository.getAll();

        while (true) {
            completerRef.set(() -> LEVEL_SELECT_COMMANDS);
            int termWidth = Main.termWidth(terminal, interactive);
            int termHeight = Main.termHeight(terminal, interactive);
            int boxWidth = MenuRenderer.levelMenuBoxWidth(termWidth);
            int leftMargin = MenuRenderer.computeMenuMargin(termWidth, boxWidth);
            String promptIndent = interactive ? " ".repeat(leftMargin) : "";

            terminal.writer().print(MenuRenderer.renderPuzzleLevelSelect(
                    levels, solvedLevels, defaultLevel, interactive, termWidth, termHeight, message, isError));
            terminal.flush();

            String rawInput;
            try {
                rawInput = reader.readLine(promptIndent + "Level (1-" + levels.size() + ") [" + defaultLevel + "] > ");
            } catch (UserInterruptException | EndOfFileException e) {
                terminal.writer().println("\n" + promptIndent + "Game exited.");
                terminal.flush();
                return null;
            }

            if (rawInput == null) {
                return null;
            }
            String trimmed = rawInput.trim().toLowerCase();
            if (trimmed.isEmpty()) {
                return defaultLevel;
            }
            if (trimmed.equals("quit") || trimmed.equals("exit")) {
                terminal.writer().println("Game exited.");
                terminal.flush();
                return null;
            }
            if (trimmed.equals("menu") || trimmed.equals("back")) {
                return 0;
            }

            try {
                int chosen = Integer.parseInt(trimmed);
                if (chosen >= 1 && chosen <= levels.size()) {
                    return chosen;
                }
            } catch (NumberFormatException ignored) {
                // Ditangani oleh pesan error di bawah.
            }

            message = "Invalid level. Enter 1-" + levels.size() + ", 'menu', or 'quit'.";
            isError = true;
        }
    }

    private static ChallengeNext runChallenge(
            Terminal terminal,
            LineReader reader,
            boolean interactive,
            AtomicReference<Supplier<List<String>>> completerRef,
            Set<Integer> solvedLevels,
            PuzzleLevel level) {

        PuzzleSession session = PuzzleSession.start(level);
        String statusMessage = "Level " + level.level() + " (" + level.category().displayName() + "): " + level.description();
        boolean statusIsError = false;

        while (true) {
            Color playerColor = session.getPlayerColor();
            completerRef.set(() -> {
                List<String> suggestions = new java.util.ArrayList<>(session.getBoard().getLegalSanMoves(playerColor));
                suggestions.addAll(PUZZLE_COMMANDS);
                return suggestions;
            });

            int termWidth = Main.termWidth(terminal, interactive);
            int termHeight = Main.termHeight(terminal, interactive);
            int leftMargin = BoardRenderer.computeLeftMargin(termWidth, termHeight);
            String promptIndent = interactive ? " ".repeat(leftMargin) : "";

            terminal.writer().print(BoardRenderer.render(
                    session.getBoard(),
                    playerColor,
                    statusMessage,
                    statusIsError,
                    interactive,
                    termWidth,
                    termHeight,
                    session.toPuzzleInfo()));
            terminal.flush();

            if (session.getState().isTerminal()) {
                return handleTerminalDecision(terminal, reader, promptIndent, solvedLevels, level, session.getState());
            }

            String rawInput;
            try {
                rawInput = reader.readLine(promptIndent + "Level " + level.level() + " (" + playerColor.displayName() + ") > ");
            } catch (UserInterruptException | EndOfFileException e) {
                terminal.writer().println("\n" + promptIndent + "Game exited.");
                terminal.flush();
                return ChallengeNext.EXIT_APP;
            }

            if (rawInput == null) {
                return ChallengeNext.EXIT_APP;
            }
            String trimmed = rawInput.trim();
            if (trimmed.isEmpty()) {
                continue;
            }

            String command = trimmed.toLowerCase();
            if (command.equals("quit") || command.equals("exit")) {
                terminal.writer().println("Game exited.");
                terminal.flush();
                return ChallengeNext.EXIT_APP;
            }
            if (command.equals("menu")) {
                return ChallengeNext.MAIN_MENU;
            }
            if (command.equals("levels")) {
                return ChallengeNext.LEVEL_SELECT;
            }
            if (command.equals("retry") || command.equals("reset")) {
                session.reset();
                statusMessage = "Puzzle reset. " + level.description();
                statusIsError = false;
                continue;
            }
            if (command.equals("help")) {
                statusMessage = "SAN: e4, Nf3, O-O | Cmds: hint, retry, levels, menu, quit";
                statusIsError = false;
                continue;
            }
            if (command.equals("hint")) {
                Optional<PuzzleSession.HintResult> hintOpt = session.getHint();
                if (hintOpt.isPresent()) {
                    PuzzleSession.HintResult hint = hintOpt.get();
                    String mateTag = hint.forcedMate() ? " (Forced Mate!)" : "";
                    String pvText = String.join(" ", hint.pvSan());
                    statusMessage = "Hint: " + hint.bestMoveSan() + mateTag + (pvText.isEmpty() ? "" : " | PV: " + pvText);
                    statusIsError = false;
                } else {
                    statusMessage = "No hint available for this position.";
                    statusIsError = true;
                }
                continue;
            }

            var resolution = session.getBoard().resolveMove(trimmed, playerColor);
            if (!resolution.isSuccess()) {
                statusMessage = "Illegal move: " + resolution.error();
                statusIsError = true;
                continue;
            }

            Move move = resolution.move();
            if (session.getBoard().isPromotionMove(move, playerColor) && move.promotion() == null) {
                char promoChoice = Main.promptPromotion(reader, terminal, promptIndent);
                move = new Move(move.from(), move.to(), promoChoice);
            }

            PuzzleSession.TurnOutcome outcome = session.playPlayerMove(move);
            if (!outcome.accepted()) {
                statusMessage = "Illegal move: " + outcome.error();
                statusIsError = true;
                continue;
            }

            statusMessage = formatTurnStatus(level, session, outcome);
            statusIsError = outcome.state().isTerminal() && !outcome.state().isSolved();
        }
    }

    private static String formatTurnStatus(
            PuzzleLevel level,
            PuzzleSession session,
            PuzzleSession.TurnOutcome outcome) {
        PuzzleMoveEvaluation eval = outcome.evaluation();
        String bestHint = (eval != null && eval.bestMoveSan() != null)
                ? " Best: " + eval.bestMoveSan()
                : "";

        return switch (outcome.state()) {
            case SOLVED -> "Solved in " + session.getMovesUsed()
                    + (session.getMovesUsed() == 1 ? " move" : " moves")
                    + (eval != null ? " (" + eval.grade() + ")." : ".");
            case FAILED_OUT_OF_MOVES -> "Out of moves (played " + outcome.playerMoveSan() + ")." + bestHint;
            case FAILED_STALEMATE -> "Stalemate (draw)." + bestHint;
            case FAILED_CHECKMATED -> "Checkmated by AI.";
            case IN_PROGRESS -> {
                String evalTag = eval != null
                        ? " [" + eval.grade() + ", CPL " + eval.centipawnLoss() + "]"
                        : "";
                String replyTag = outcome.aiReplySan() != null
                        ? " | AI: " + session.getMovesUsed() + "... " + outcome.aiReplySan()
                        : "";
                yield session.getMovesUsed() + ". " + outcome.playerMoveSan() + evalTag + replyTag;
            }
        };
    }

    private static ChallengeNext handleTerminalDecision(
            Terminal terminal,
            LineReader reader,
            String promptIndent,
            Set<Integer> solvedLevels,
            PuzzleLevel level,
            PuzzleSession.PuzzleState state) {

        if (state.isSolved()) {
            solvedLevels.add(level.level());
            boolean hasNext = level.level() < PuzzleRepository.totalLevels();
            if (!hasNext) {
                terminal.writer().println(promptIndent + "Congratulations! All 10 puzzle levels completed!");
                terminal.flush();
            }

            String prompt = hasNext
                    ? promptIndent + "Solved! Continue to Level " + (level.level() + 1) + "? (y/n/levels/menu) [y]: "
                    : promptIndent + "All 10 levels cleared! Play again? (y/n/menu) [n]: ";

            while (true) {
                String answer = readDecision(terminal, reader, promptIndent, prompt);
                if (answer == null) {
                    return ChallengeNext.EXIT_APP;
                }
                if (answer.isEmpty()) {
                    return hasNext ? ChallengeNext.NEXT_LEVEL : ChallengeNext.EXIT_APP;
                }
                if (answer.equals("y") || answer.equals("ya") || answer.equals("yes")) {
                    return hasNext ? ChallengeNext.NEXT_LEVEL : ChallengeNext.LEVEL_SELECT;
                }
                if (answer.equals("levels")) {
                    return ChallengeNext.LEVEL_SELECT;
                }
                if (answer.equals("menu")) {
                    return ChallengeNext.MAIN_MENU;
                }
                if (answer.equals("n") || answer.equals("tidak") || answer.equals("no")
                        || answer.equals("quit") || answer.equals("exit")) {
                    terminal.writer().println("Game exited.");
                    terminal.flush();
                    return ChallengeNext.EXIT_APP;
                }
                terminal.writer().println(promptIndent + "Please enter y, n, levels, or menu.");
                terminal.flush();
            }
        }

        String retryPrompt = promptIndent + "Challenge failed. Retry Level " + level.level() + "? (y/n/levels/menu) [y]: ";
        while (true) {
            String answer = readDecision(terminal, reader, promptIndent, retryPrompt);
            if (answer == null) {
                return ChallengeNext.EXIT_APP;
            }
            if (answer.isEmpty() || answer.equals("y") || answer.equals("ya") || answer.equals("yes")) {
                return ChallengeNext.RETRY_LEVEL;
            }
            if (answer.equals("levels")) {
                return ChallengeNext.LEVEL_SELECT;
            }
            if (answer.equals("menu")) {
                return ChallengeNext.MAIN_MENU;
            }
            if (answer.equals("n") || answer.equals("tidak") || answer.equals("no")
                    || answer.equals("quit") || answer.equals("exit")) {
                terminal.writer().println("Game exited.");
                terminal.flush();
                return ChallengeNext.EXIT_APP;
            }
            terminal.writer().println(promptIndent + "Please enter y, n, levels, or menu.");
            terminal.flush();
        }
    }

    private static String readDecision(
            Terminal terminal,
            LineReader reader,
            String promptIndent,
            String prompt) {
        try {
            String input = reader.readLine(prompt);
            return input == null ? null : input.trim().toLowerCase();
        } catch (UserInterruptException | EndOfFileException e) {
            terminal.writer().println("\n" + promptIndent + "Game exited.");
            terminal.flush();
            return null;
        }
    }
}
