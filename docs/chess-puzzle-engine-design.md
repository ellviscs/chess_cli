# Chess Puzzle Engine — API Contracts & Team Architecture

Dokumen ini berisi rancangan **Chess Puzzle AI / Search & Evaluation Engine** untuk menentukan *best next move*, membuktikan *forced mate*, mengevaluasi posisi papan, serta menilai kualitas langkah pemain (*best* vs *blunder* beserta garis balasan lawan), sambil memanfaatkan struktur data & algoritma **Tree**, **Sort**, dan **Graph**.

---

## 1. Arsitektur & Peran Tree, Sort, dan Graph

```mermaid
flowchart LR
    Caller["Puzzle Mode / CLI"] --> Search["Tim 4: Game Tree Search (Minimax + Alpha-Beta + IDDFS)"]
    Search --> Order["Tim 3: Move Ordering (Max-Heap + Quick/MergeSort)"]
    Search --> Eval["Tim 2: Position Evaluator & Grader"]
    Search --> Graph["Tim 1: Attack-Defense Graph & Transposition DAG"]
    Eval --> Graph
    Order --> Graph
    Search --> Board["chess.Board (Engine Aturan Catur)"]
```

| Struktur / Algoritma | Lokasi di Engine | Fungsi Nyata di Catur |
| :--- | :--- | :--- |
| **Tree** (*N-ary Game Tree*, **Minimax + Alpha-Beta Pruning**, **Iterative Deepening DFS**, **Quiescence Search**) | Tim 4 (`chess.engine.search`) | Menjelajahi pohon kemungkinan langkah hingga kedalaman $d$ ply untuk menemukan langkah terbaik, *forced mate in N*, dan *refutation* jika langkah pemain salah. |
| **Sort** (**Binary Max-Heap / PriorityQueue**, **MergeSort / QuickSort** + heuristik **MVV-LVA**, *Killer Move*, *History*) | Tim 3 (`chess.engine.ordering`) | Mengurutkan langkah kandidat sebelum cabang tree dijelajahi agar *Alpha-Beta Pruning* memotong cabang secara maksimal (dari $O(b^d)$ mendekati $O(b^{d/2})$), serta me-ranking Top-K langkah terbaik. |
| **Graph** (**Directed Attack-Defense Graph**, **BFS Shortest Path**, **Ray/Path Pin-Fork Detection**, & **Transposition DAG / Zobrist Hash**) | Tim 1 (`chess.engine.graph`) | Memodelkan relasi serang/lindungi antar bidak ($G=(V,E)$), menghitung jarak ancaman Kuda/Raja via **BFS**, mendeteksi taktik (*fork*, *pin*, *hanging piece*), dan meng-cache posisi transposisi pada *Game DAG*. |

---

## 2. Kontrak API Bersama (`chess.engine.model` & `chess.engine.api`)

### A. Prasyarat Minimal di [`Board.java`](../src/main/java/chess/Board.java) (PR #0)
Saat ini `Board.java` baru memiliki `getLegalSanMoves(Color)` yang relatif lambat untuk *tree search* karena membangun string SAN. Sebelum ke-4 tim mulai bekerja paralel, tambahkan 3 method ringan di `Board`:
- `public List<Move> getLegalMoves(Color color)` — menghasilkan daftar `Move` legal murni (termasuk 4 varian promosi) tanpa konversi string.
- `public Board copy()` — *deep copy* papan (termasuk `hasMoved`, `enPassantTarget`, `lastMove`) agar simulasi *search* tidak merusak papan utama. *(Opsional untuk optimasi lanjut: `makeMoveFast` / `unmakeMove`.)*
- `public List<Move> getCaptureAndCheckMoves(Color color)` — dipakai *Quiescence Search* di *leaf node*.

### B. Data Models (`chess.engine.model`)

```java
package chess.engine.model;

import chess.model.Color;
import chess.model.Move;
import chess.model.Position;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Skor evaluasi dalam satuan centipawn (100 = 1 pion; ±100_000 = skakmat). */
public record EvaluationScore(
        int centipawns,          // sudut pandang sisi yang sedang melangkah (atau selalu White)
        Integer mateInPlies      // non-null jika forced mate terdeteksi (mis. +3 = mate dalam 2 langkah)
) {
    public static final int MATE_SCORE = 100_000;
    public boolean isMate() { return mateInPlies != null; }
}

/** Hasil evaluasi untuk 1 kandidat langkah. */
public record EvaluatedMove(
        Move move,
        String san,
        EvaluationScore score,
        List<Move> principalVariation   // garis lanjutan terbaik (PV) dari langkah ini
) {}

/** Konfigurasi batas pencarian Tree Search. */
public record SearchConfig(
        int maxDepth,            // mis. 4 atau 5 ply
        long timeLimitMs,        // batas waktu untuk Iterative Deepening (mis. 2000 ms)
        boolean useQuiescence,   // aktifkan Quiescence Search untuk hindari Horizon Effect
        boolean useTransposition // aktifkan cache Transposition DAG
) {
    public static SearchConfig defaultPuzzle() {
        return new SearchConfig(4, 2000L, true, true);
    }
}

/** Output utama Game Tree Search. */
public record SearchResult(
        Move bestMove,
        String bestMoveSan,
        EvaluationScore bestScore,
        List<Move> principalVariation,
        List<EvaluatedMove> rankedMoves, // sudah terurut terbaik -> terburuk (dari Tim 3)
        int depthReached,
        long nodesVisited,
        long alphaBetaCutoffs,
        long transpositionHits,
        long elapsedMs
) {}

/** Klasifikasi kualitas langkah pemain di mode Puzzle. */
public enum MoveGrade {
    BEST,        // langkah optimal / forced mate tercepat (CPL == 0)
    EXCELLENT,   // CPL 1..25 cp
    GOOD,        // CPL 26..75 cp
    INACCURACY,  // CPL 76..150 cp
    MISTAKE,     // CPL 151..300 cp
    BLUNDER      // CPL > 300 cp atau membuang skakmat
}

/** Hasil evaluasi engine atas langkah yang dicoba pemain di puzzle. */
public record PuzzleMoveEvaluation(
        Move playerMove,
        String playerMoveSan,
        MoveGrade grade,
        boolean solvesStep,             // true jika langkah ini optimal / menyelesaikan taktik
        int centipawnLoss,
        EvaluationScore beforeScore,
        EvaluationScore afterScore,
        Move bestMove,                  // langkah terbaik menurut engine
        String bestMoveSan,
        Move bestOpponentReply,         // balasan terbaik lawan (atau refutation jika pemain salah)
        String bestOpponentReplySan,
        List<Move> refutationLine       // garis lanjutan untuk menjelaskan kenapa langkah salah/benar
) {}

/** Representasi Directed Graph serang/lindungi antar petak di papan. */
public record AttackGraph(
        Map<Position, Set<Position>> attacksFrom,  // adjacency list: u -> semua petak yang diserang bidak di u
        Map<Position, Set<Position>> attackedBy,   // reverse adjacency list: v -> semua bidak yang menyerang v
        Map<Position, Set<Position>> defendedBy,   // v -> semua bidak sekutu yang melindungi v
        Set<Position> pinnedPieces,                // bidak yang ter-pin (hasil ray/path analysis)
        Set<Position> hangingPieces,               // bidak diserang tapi tidak terlindungi / kalah tukar
        Map<Position, Set<Position>> forkTargets   // bidak -> >= 2 target bernilai tinggi yang diserang sekaligus
) {}

/** Entri cache untuk Game DAG (Transposition Table). */
public enum BoundType { EXACT, LOWER_BOUND, UPPER_BOUND }

public record TranspositionEntry(
        long zobristKey,
        int depth,
        int score,
        BoundType boundType,
        Move bestMove
) {}
```

### C. Kontrak Interface (`chess.engine.api`)

```java
package chess.engine.api;

import chess.Board;
import chess.engine.model.*;
import chess.model.Color;
import chess.model.Move;
import chess.model.Position;
import java.util.List;
import java.util.Optional;

/** Kontrak Tim 1 — Graph Taktik, BFS Jarak & Transposition DAG */
public interface AttackGraphAnalyzer {
    AttackGraph build(Board board);
    int knightShortestPath(Position from, Position to);            // BFS pada graph langkah Kuda
    int kingZoneAttackWeight(AttackGraph graph, Board board, Color defender);
    int staticExchangeEval(AttackGraph graph, Board board, Position targetSquare, Color attacker);
}

public interface ZobristHasher {
    long hash(Board board, Color sideToMove);
}

public interface TranspositionTable {
    Optional<TranspositionEntry> probe(long zobristKey);
    void store(TranspositionEntry entry);
    void clear();
    int size();
}

/** Kontrak Tim 2 — Evaluasi Statis Posisi & Penilaian Kualitas Langkah Puzzle */
public interface BoardEvaluator {
    /** Mengembalikan skor dari sudut pandang perspective (positif = unggul). */
    int evaluate(Board board, Color perspective);
    /** Evaluasi cepat dengan memanfaatkan AttackGraph yang sudah dibangun. */
    int evaluate(Board board, AttackGraph graph, Color perspective);
}

public interface MoveQualityGrader {
    MoveGrade classify(EvaluationScore bestScore, EvaluationScore playerScore);
    int computeCentipawnLoss(EvaluationScore bestScore, EvaluationScore playerScore);
}

/** Kontrak Tim 3 — Move Ordering & Sorting untuk Optimasi Alpha-Beta */
public interface MoveOrderer {
    /** Mengurutkan langkah kandidat terbaik lebih dulu (MVV-LVA, TT move, Killer, History). */
    List<Move> orderMoves(Board board, List<Move> legalMoves, Color turn, Move ttBestMove, int ply);
    /** Mencatat Killer Move & History score ketika terjadi beta-cutoff di Tree Search. */
    void recordCutoff(Move move, int ply, int depth);
    void clearHeuristics();
    /** Mengurutkan hasil akhir evaluasi langkah dari skor tertinggi ke terendah. */
    List<EvaluatedMove> sortEvaluatedMoves(List<EvaluatedMove> moves);
}

/** Kontrak Tim 4 — Core Game Tree Search & Puzzle Solver (Facade Utama) */
public interface ChessSearchEngine {
    /** Cari langkah terbaik & garis PV dari posisi board saat ini. */
    SearchResult searchBestMove(Board board, Color sideToMove, SearchConfig config);

    /** Evaluasi langkah pemain di puzzle: beri grade, CPL, & balasan/refutation terbaik lawan. */
    PuzzleMoveEvaluation evaluatePlayerMove(Board board, Color playerColor, Move playerMove, SearchConfig config);

    /** Cari paksaan skakmat dalam maksimal maxMoves langkah (mis. Mate in 2 -> maxPlies = 3). */
    Optional<List<Move>> findForcedMate(Board board, Color attacker, int maxMoves);
}
```

---

## 3. Pembagian Engine Menjadi 4 Bagian Tim + Tingkat Kesulitan

| Bagian | Package & Kontrak | Algoritma & Struktur Data Utama | Tingkat Kesulitan |
| :--- | :--- | :--- | :--- |
| **1. Tactical Graph & State DAG** | `chess.engine.graph`<br>`AttackGraphAnalyzer`, `ZobristHasher`, `TranspositionTable` | **Directed Graph** (*Adjacency List* serang/lindungi), **BFS** (*Knight shortest path*), **Ray/Path Analysis** (*Pin*, *Fork*, *Hanging Piece*, *SEE*), **Zobrist Hashing** + **Hash Table** (*Transposition DAG*) | **Menengah–Tinggi (`★★★★☆`)** |
| **2. Position Evaluator & Grader** | `chess.engine.eval`<br>`BoardEvaluator`, `MoveQualityGrader` | **Heuristic Evaluation**, **2D Matrix Lookup (Piece-Square Tables)**, analisis struktur pion & fase permainan (*middlegame vs endgame*), kalkulasi *Centipawn Loss* & grading langkah puzzle | **Menengah (`★★★☆☆`)** |
| **3. Move Ordering & Sorting** | `chess.engine.ordering`<br>`MoveOrderer` | **QuickSort / MergeSort** (implementasi deterministik) + **Binary Max-Heap (`PriorityQueue`)**, **MVV-LVA**, *Killer Move Table*, *History Heuristic*, dan ranking Top-K `EvaluatedMove` | **Mudah–Menengah (`★★☆☆☆`)** |
| **4. Game Tree Search & Solver** | `chess.engine.search`<br>`ChessSearchEngine` | **N-ary Game Tree**, **Minimax + Alpha-Beta Pruning** (DFS), **Iterative Deepening DFS (IDDFS)**, **Quiescence Search**, *Principal Variation* extraction, & *Puzzle Refutation/Forced Mate Solver* | **Tinggi (`★★★★★`)** |

---

### Detail Tugas & Definition of Done (DoD) Tiap Anggota

#### Bagian 1 — Tactical Graph & State DAG (`★★★★☆`)
- **Lingkup**:
  - Membangun `AttackGraph` (directed graph $V \le 64$ petak) dengan adjacency list `attacksFrom`, `attackedBy`, `defendedBy`.
  - **BFS** `knightShortestPath(from, to)` pada graph langkah Kuda 8×8 untuk fitur jarak serangan Kuda & analisis taktik.
  - Deteksi taktik dari graph: **Hanging Pieces** (diserang lawan & tidak terlindungi), **Fork** (`out-degree` ke bidak lawan bernilai lebih tinggi $\ge 2$), **Pin** (ray dari Benteng/Gajah/Menteri menembus tepat 1 bidak lawan menuju Raja), dan **SEE** (*Static Exchange Evaluation*) pada 1 petak target.
  - **Zobrist Hashing** 64-bit deterministik (seed tetap) untuk `[64][12]` bidak + giliran + hak castling + file en passant, serta `TranspositionTable`.
- **Unit Test**: Posisi dengan pin, fork kuda, bidak menggantung, jarak BFS Kuda (`a1->h8 = 6` langkah), dan verifikasi 2 urutan langkah berbeda menuju posisi sama menghasilkan **Zobrist hash identik** (transposisi).

#### Bagian 2 — Position Evaluator & Move Grader (`★★★☆☆`)
- **Lingkup**:
  - `HeuristicBoardEvaluator implements BoardEvaluator`:
    - Bobot material (`Pawn=100, Knight=320, Bishop=330, Rook=500, Queen=900`).
    - **Piece-Square Tables (PST)** untuk tiap jenis bidak (otomatis di-mirror untuk Hitam), termasuk perbedaan King middlegame (aman di sudut) vs endgame (aktif ke tengah).
    - Struktur pion (*doubled*, *isolated*, *passed pawn* bonus) + mobilitas + integrasi sinyal `AttackGraph` dari Tim 1 (penalti *hanging piece* & *pinned piece*, penalti ancaman ke zona Raja).
  - `DefaultMoveQualityGrader implements MoveQualityGrader`: menghitung *Centipawn Loss* & klasifikasi `BEST` sampai `BLUNDER` (termasuk kasus khusus saat salah satu skor adalah `mateInPlies`).
- **Unit Test**: Posisi awal bernilai `0` (simetris), unggul 1 Menteri bernilai sekitar `+900`, Kuda di `e4` lebih tinggi dari `a1`, *passed pawn* di rank 7 bernilai tinggi, serta grading langkah `BEST` vs `BLUNDER`.

#### Bagian 3 — Move Ordering & Sorting (`★★☆☆☆`)
- **Lingkup**:
  - `HeuristicMoveOrderer implements MoveOrderer`:
    - Memberi prioritas skor tiap langkah:
      1. `ttBestMove` dari `TranspositionTable` (prioritas tertinggi).
      2. **MVV-LVA** untuk langkah makan (`10 * victimValue - attackerValue`, sehingga Pion makan Menteri dievaluasi sebelum Menteri makan Pion).
      3. Promosi pion & langkah skak.
      4. *Killer Moves* (2 slot per `ply`) & *History Heuristic* (`int[64][64]` untuk langkah *quiet* yang sering memicu cutoff).
    - Mengurutkan langkah memakai **MergeSort / QuickSort** (atau **Binary Max-Heap**) dan menyediakan `sortEvaluatedMoves(...)` untuk ranking hasil akhir.
- **Unit Test**: Verifikasi `ttBestMove` selalu di indeks `0`, `PxQ` selalu di atas `QxP`, promosi di atas langkah biasa, *killer move* naik prioritas setelah `recordCutoff`, dan benchmark pengurangan node saat dipakai bersama Alpha-Beta.

#### Bagian 4 — Game Tree Search & Puzzle Solver (`★★★★★` — *Core Integrator*)
- **Lingkup**:
  - `AlphaBetaSearchEngine implements ChessSearchEngine`:
    - **Minimax (Negamax) + Alpha-Beta Pruning** pada *Game Tree*, memanggil `MoveOrderer` (Tim 3), `TranspositionTable` (Tim 1), dan `BoardEvaluator` (Tim 2).
    - **Iterative Deepening DFS** (`depth = 1 .. maxDepth`) dengan pengecekan `timeLimitMs` agar responsif.
    - **Quiescence Search** di `depth == 0` (hanya menelusuri langkah makan agar tidak tertipu *Horizon Effect*).
    - Rekonstruksi **Principal Variation (PV)** dan deteksi jarak skakmat (`MATE_SCORE - ply` agar engine selalu memilih **skakmat tercepat**).
    - Implementasi `evaluatePlayerMove(...)` (bandingkan langkah pemain vs `bestMove`, cari balasan terbaik lawan / *refutation line*) dan `findForcedMate(...)` (Mate in 1, Mate in 2, Mate in 3).
- **Unit Test**: Menyelesaikan puzzle **Mate in 1**, **Mate in 2**, **Taktik Fork/Win Queen**; membuktikan Alpha-Beta + Move Ordering mengunjungi jauh lebih sedikit node dibanding Minimax murni (`nodesVisited` & `alphaBetaCutoffs`), serta `evaluatePlayerMove` menandai langkah salah sebagai `BLUNDER` dengan *refutation* yang tepat.

---

## 4. Alur Eksekusi Tim

1. **PR #0 (Kontrak Bersama)**: Tambah 3 method dasar di [`Board.java`](../src/main/java/chess/Board.java) (`getLegalMoves`, `copy`, `getCaptureAndCheckMoves`) + buat semua file kontrak di `chess.engine.model` dan `chess.engine.api`.
2. **Kerja Paralel di 4 Branch**:
   - `feat/engine-graph` (Tim 1 — `★★★★☆`)
   - `feat/engine-eval` (Tim 2 — `★★★☆☆`)
   - `feat/engine-ordering` (Tim 3 — `★★☆☆☆`)
   - `feat/engine-search` (Tim 4 — `★★★★★`, dapat diuji lebih awal dengan evaluator & orderer stub)
3. **Benchmark & Integrasi**: Buat 1 test integrasi yang membandingkan metrik `nodesVisited`, `alphaBetaCutoffs`, `transpositionHits`, dan `elapsedMs` (dengan vs tanpa Move Ordering & Transposition Table).

---

## 5. Panduan Belajar Per Modul
- **Tim 1 (Graph & Transposition DAG)**: [graph.md](./graph.md)
- **Tim 2 (Position Evaluator & Move Grader)**: [evaluation.md](./evaluation.md)
- **Tim 3 (Sort & Move Ordering)**: [sort.md](./sort.md)
- **Tim 4 (Tree & Game Tree Search)**: [tree.md](./tree.md)

