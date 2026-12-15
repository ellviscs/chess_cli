package chess.ui;

import chess.puzzle.PuzzleLevel;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Renders the startup gamemode menu and puzzle level selector in the terminal.
 */
public final class MenuRenderer {

    private static final String TITLE_FG = "\u001B[1;38;5;255m";
    private static final String TEXT_FG = "\u001B[38;5;252m";
    private static final String ACCENT_FG = "\u001B[38;5;179m";
    private static final String BORDER_FG = "\u001B[38;5;240m";
    private static final String MUTED_FG = "\u001B[38;5;245m";
    private static final String INFO_FG = "\u001B[38;5;108m";
    private static final String ERROR_FG = "\u001B[38;5;167m";
    private static final String ANSI_RESET = "\u001B[0m";
    private static final String CLEAR_SCREEN = "\u001B[2J\u001B[H";
    private static final Pattern ANSI_PATTERN = Pattern.compile("\u001B\\[[0-9;]*m");

    private MenuRenderer() {
    }

    public static int computeMenuMargin(int termWidth, int boxWidth) {
        int effectiveWidth = termWidth > 0 ? termWidth : 80;
        return Math.max(0, (effectiveWidth - boxWidth) / 2);
    }

    public static int mainMenuBoxWidth(int termWidth) {
        int effectiveWidth = termWidth > 0 ? termWidth : 80;
        if (effectiveWidth >= 120) {
            return 74;
        }
        return effectiveWidth >= 90
                ? 64
                : Math.min(64, Math.max(40, effectiveWidth - 4));
    }

    public static int levelMenuBoxWidth(int termWidth) {
        int effectiveWidth = termWidth > 0 ? termWidth : 80;
        return Math.min(88, Math.max(48, effectiveWidth - 4));
    }

    public static String renderMainMenu(
            boolean clearScreen,
            int termWidth,
            int termHeight,
            String message,
            boolean isError) {
        int effectiveWidth = termWidth > 0 ? termWidth : 80;
        int effectiveHeight = termHeight > 0 ? termHeight : 24;
        int boxWidth = mainMenuBoxWidth(effectiveWidth);
        int innerWidth = boxWidth - 2;
        int leftMargin = computeMenuMargin(effectiveWidth, boxWidth);
        boolean spacious = effectiveHeight >= 24;
        int topMargin = spacious
                ? Math.max(0, (effectiveHeight - 16) / 2)
                : Math.max(0, (effectiveHeight - 11) / 3);
        String margin = " ".repeat(leftMargin);

        StringBuilder out = new StringBuilder();
        if (clearScreen) {
            out.append(CLEAR_SCREEN);
            if (topMargin > 0) {
                out.append("\n".repeat(topMargin));
            }
        }

        out.append(margin).append(BORDER_FG).append("┌").append("─".repeat(innerWidth)).append("┐").append(ANSI_RESET).append('\n');
        if (spacious) {
            out.append(margin).append(frameLine("", innerWidth)).append('\n');
        }
        out.append(margin).append(frameLine("  " + TITLE_FG + "CHOOSE GAMEMODE" + ANSI_RESET, innerWidth)).append('\n');
        if (spacious) {
            out.append(margin).append(frameLine("", innerWidth)).append('\n');
        }
        out.append(margin).append(BORDER_FG).append("├").append("─".repeat(innerWidth)).append("┤").append(ANSI_RESET).append('\n');
        out.append(margin).append(frameLine("", innerWidth)).append('\n');

        appendMenuOption(out, margin, innerWidth, "1", "Single Player");
        if (spacious) {
            out.append(margin).append(frameLine("", innerWidth)).append('\n');
        }
        appendMenuOption(out, margin, innerWidth, "2", "Two Player");
        if (spacious) {
            out.append(margin).append(frameLine("", innerWidth)).append('\n');
        }
        appendMenuOption(out, margin, innerWidth, "3", "Puzzle Mode");
        if (spacious) {
            out.append(margin).append(frameLine("", innerWidth)).append('\n');
        }
        appendMenuOption(out, margin, innerWidth, "4", "Quit");

        out.append(margin).append(frameLine("", innerWidth)).append('\n');
        out.append(margin).append(BORDER_FG).append("└").append("─".repeat(innerWidth)).append("┘").append(ANSI_RESET).append('\n');

        if (message != null && !message.isBlank()) {
            int maxMsgWidth = Math.max(20, effectiveWidth - leftMargin);
            String color = isError ? ERROR_FG : INFO_FG;
            out.append(margin).append(color).append(truncateVisible(message, maxMsgWidth)).append(ANSI_RESET).append('\n');
        }
        return out.toString();
    }

    private static void appendMenuOption(
            StringBuilder out,
            String margin,
            int innerWidth,
            String key,
            String label) {
        String row = "    " + ACCENT_FG + key + ANSI_RESET + "   " + TEXT_FG + label + ANSI_RESET;
        out.append(margin).append(frameLine(row, innerWidth)).append('\n');
    }

    public static String renderPuzzleLevelSelect(
            List<PuzzleLevel> levels,
            Set<Integer> solvedLevels,
            int defaultLevel,
            boolean clearScreen,
            int termWidth,
            int termHeight,
            String message,
            boolean isError) {
        int effectiveWidth = termWidth > 0 ? termWidth : 80;
        int effectiveHeight = termHeight > 0 ? termHeight : 24;
        int boxWidth = levelMenuBoxWidth(effectiveWidth);
        int innerWidth = boxWidth - 2;
        int leftMargin = computeMenuMargin(effectiveWidth, boxWidth);
        boolean spacious = effectiveHeight >= 28;
        int topMargin = Math.max(0, (effectiveHeight - (levels.size() + (spacious ? 10 : 8))) / 3);
        String margin = " ".repeat(leftMargin);

        StringBuilder out = new StringBuilder();
        if (clearScreen) {
            out.append(CLEAR_SCREEN);
            if (topMargin > 0) {
                out.append("\n".repeat(topMargin));
            }
        }

        String leftTitle = "  " + TITLE_FG + "PUZZLE MODE" + ANSI_RESET;
        String rightSolved = MUTED_FG + solvedLevels.size() + "/" + levels.size() + " solved  " + ANSI_RESET;
        int gap = Math.max(1, innerWidth - visibleLength(leftTitle) - visibleLength(rightSolved));
        String headerContent = leftTitle + " ".repeat(gap) + rightSolved;

        out.append(margin).append(BORDER_FG).append("┌").append("─".repeat(innerWidth)).append("┐").append(ANSI_RESET).append('\n');
        out.append(margin).append(frameLine(headerContent, innerWidth)).append('\n');
        out.append(margin).append(BORDER_FG).append("├").append("─".repeat(innerWidth)).append("┤").append(ANSI_RESET).append('\n');
        if (spacious) {
            out.append(margin).append(frameLine("", innerWidth)).append('\n');
        }
        out.append(margin).append(frameLine(
                "  " + MUTED_FG + "#   Done  Level   Moves  Depth  Goal" + ANSI_RESET,
                innerWidth)).append('\n');

        for (PuzzleLevel level : levels) {
            boolean solved = solvedLevels.contains(level.level());
            String statusText = solved ? INFO_FG + "[x]" + ANSI_RESET : MUTED_FG + "[ ]" + ANSI_RESET;
            String catColor = switch (level.category()) {
                case EASY -> INFO_FG;
                case MEDIUM -> ACCENT_FG;
                case HARD -> ERROR_FG;
            };
            String row = String.format(" %s%2d%s   %s   %s%-6s%s   %-2d     %s%-2d%s     %s%s%s",
                    ACCENT_FG, level.level(), ANSI_RESET,
                    statusText,
                    catColor, level.category().displayName(), ANSI_RESET,
                    level.maxMoves(),
                    MUTED_FG, level.minimaxDepth(), ANSI_RESET,
                    TEXT_FG, level.description(), ANSI_RESET);
            out.append(margin).append(frameLine(row, innerWidth)).append('\n');
        }

        if (spacious) {
            out.append(margin).append(frameLine("", innerWidth)).append('\n');
        }
        out.append(margin).append(BORDER_FG).append("└").append("─".repeat(innerWidth)).append("┘").append(ANSI_RESET).append('\n');

        int maxMsgWidth = Math.max(20, effectiveWidth - leftMargin);
        if (message != null && !message.isBlank()) {
            String color = isError ? ERROR_FG : INFO_FG;
            out.append(margin).append(color).append(truncateVisible(message, maxMsgWidth)).append(ANSI_RESET).append('\n');
        } else {
            out.append(margin).append(MUTED_FG).append(truncateVisible("1-10 select   menu   quit", maxMsgWidth)).append(ANSI_RESET).append('\n');
        }
        return out.toString();
    }

    private static String frameLine(String content, int innerWidth) {
        return BORDER_FG + "│" + ANSI_RESET
                + padRightVisible(truncateVisible(content, innerWidth), innerWidth)
                + BORDER_FG + "│" + ANSI_RESET;
    }

    public static int visibleLength(String text) {
        return ANSI_PATTERN.matcher(text).replaceAll("").length();
    }

    private static String padRightVisible(String text, int targetWidth) {
        int len = visibleLength(text);
        if (len >= targetWidth) {
            return text;
        }
        return text + " ".repeat(targetWidth - len);
    }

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
            visible++;
            i++;
        }
        sb.append('…').append(ANSI_RESET);
        return sb.toString();
    }
}
