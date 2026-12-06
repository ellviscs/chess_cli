# Chess CLI (Java) Raka Ganteng

A terminal-based two-player chess game built with **Maven** and **JLine 3**.

## Features
- Interactive **JLine 3** prompt with **Tab-autocomplete** for legal SAN moves & commands, plus input history (`↑` / `↓`)
- 2-column ANSI TUI with Unicode board framing (`╭─╮│╰─╯`), Unicode piece symbols (`♔ ♕ ♖ ♗ ♘ ♙` / `♚ ♛ ♜ ♝ ♞ ♟︎`), last-move & check highlights, captured pieces, material balance, and SAN move history
- Supports both **Standard Algebraic Notation (SAN)** (`e4`, `Nf3`, `Bxc4`, `exd5`, `Nbd2`, `e8=Q`, `O-O`) and coordinate notation (`e2e4`, `e7e8q`)
- Full basic rules: turn enforcement, path-blocking, Castling (short & long), Pawn promotion, En passant, Check, Checkmate, and Stalemate
- CLI commands: `help`, `new` / `reset`, `resign`, `quit` / `exit`

## Requirements
- **Java 17+**
- **Maven 3.8+** (tested with Maven 3.9 & JDK 25)

## Build & Run

Build the executable fat JAR:
```bash
mvn package
```

Run the game:
```bash
java -jar target/chess-cli.jar
```

### Move Notation & Commands
- SAN move: `e4`, `Nf3`, `Bxc4`, `exd5`, `Nbd2` (disambiguation), `e8=Q` (promotion)
- Coordinate move: `<from><to>`, e.g. `e2e4`, or `<from><to><piece>`, e.g. `e7e8q`
- Castling: `O-O` / `0-0` / `e1g1` (short) and `O-O-O` / `0-0-0` / `e1c1` (long)
- `new` / `reset`: Start a new game
- `resign`: Forfeit the current game
- `quit` / `exit`: Exit the application
- `help`: Show available commands

## Running Tests

```bash
mvn test
```
