package chess;

import chess.model.Color;
import chess.model.GameStatus;
import chess.model.Move;
import chess.ui.BoardRenderer;
import org.jline.reader.Candidate;
import org.jline.reader.Completer;
import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.UserInterruptException;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

public class Main {

    private static final List<String> COMMANDS = List.of("help", "new", "reset", "resign", "quit", "exit");

    public static void main(String[] args) throws IOException {
        boolean interactive = System.console() != null;
        if (!interactive) {
            Logger.getLogger("org.jline").setLevel(Level.SEVERE);
        }

        Board board = new Board();
        Color[] turnHolder = {Color.WHITE};
        String statusMessage = null;
        boolean statusIsError = false;

        try (Terminal terminal = interactive
                ? TerminalBuilder.builder().system(true).build()
                : TerminalBuilder.builder().system(false).streams(System.in, System.out).dumb(true).build()) {

            Completer completer = (reader, line, candidates) -> {
                for (String san : board.getLegalSanMoves(turnHolder[0])) {
                    candidates.add(new Candidate(san));
                }
                for (String cmd : COMMANDS) {
                    candidates.add(new Candidate(cmd));
                }
            };

            LineReader reader = LineReaderBuilder.builder()
                    .terminal(terminal)
                    .completer(completer)
                    .option(LineReader.Option.DISABLE_EVENT_EXPANSION, true)
                    .build();

            while (true) {
                Color currentTurn = turnHolder[0];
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

                int termWidth = interactive && terminal.getWidth() > 0 ? terminal.getWidth() : 80;
                int termHeight = interactive && terminal.getHeight() > 0 ? terminal.getHeight() : 24;
                BoardRenderer.Layout layout = BoardRenderer.computeLayout(termWidth, termHeight);
                String promptIndent = interactive ? " ".repeat(layout.leftMargin()) : "";

                terminal.writer().print(
                        BoardRenderer.render(board, currentTurn, statusMessage, statusIsError, interactive, termWidth, termHeight));
                terminal.flush();

                if (checkmate || stalemate) {
                    break;
                }

                String rawInput;
                try {
                    rawInput = reader.readLine(promptIndent + currentTurn.displayName() + " to move > ");
                } catch (UserInterruptException | EndOfFileException e) {
                    terminal.writer().println("\n" + promptIndent + "Game exited.");
                    terminal.flush();
                    break;
                }

                if (rawInput == null) {
                    break;
                }
                String trimmed = rawInput.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }

                String command = trimmed.toLowerCase();
                if (command.equals("quit") || command.equals("exit")) {
                    terminal.writer().println("Game exited.");
                    terminal.flush();
                    break;
                }
                if (command.equals("resign")) {
                    terminal.writer().println(currentTurn.displayName() + " resigns. "
                            + currentTurn.opposite().displayName() + " wins!");
                    terminal.flush();
                    break;
                }
                if (command.equals("new") || command.equals("reset")) {
                    board.resetBoard();
                    turnHolder[0] = Color.WHITE;
                    statusMessage = "Started a new game.";
                    statusIsError = false;
                    continue;
                }
                if (command.equals("help")) {
                    statusMessage = "SAN: e4, Nf3, Bxc4, exd5, Nbd2, e8=Q, O-O | Coords: e2e4 | Cmds: new, resign, quit";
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
    }

    private static char promptPromotion(LineReader reader, Terminal terminal, String promptIndent) {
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
            String trimmed = input.trim().toLowerCase();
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
