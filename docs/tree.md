# Tree & Game Tree Search Guide (Tim 4 — `chess.engine.search`)

Panduan belajar untuk modul **Game Tree Search & Puzzle Solver** (`ChessSearchEngine`) pada rancangan [Chess Puzzle Engine](./chess-puzzle-engine-design.md).

---

## 1. Visualisasi Game Tree & Alpha-Beta Pruning

```mermaid
flowchart TD
    R["Root: Posisi Puzzle (White to Move)"] --> M1["1. Qh5+ (MAX)"]
    R --> M2["1. Nf3 (MAX)"]
    R --> M3["1. Bc4 (MAX)"]

    M1 --> O1["1... g6 (MIN)"]
    M1 --> O2["1... Ke7 (MIN)"]
    O1 --> W1["2. Qxe5# (MAX): +99997 (Mate in 2)"]
    O2 --> W2["2. Qxe5# (MAX): +99999 (Mate in 1)"]

    M1 -. "alpha = +99997" .-> M2
    M2 --> O3["1... Nc6 (MIN): -120 (Lolos dari Mate!)"]
    M2 --> O4["Sisa cabang 1. Nf3 (PRUNED / Beta-Cutoff)"]
```

```mermaid
flowchart LR
    D1["Depth 1 (TT Best Move)"] --> D2["Depth 2 (Move Order Cepat)"] --> D3["Depth 3 (Mate in 2 Terbukti)"] --> Q["Leaf depth=0: Quiescence Search (Captures Only)"] --> E["BoardEvaluator (Posisi Tenang)"]
```

---

## 2. Fondasi Struktur Data Tree yang Wajib Dikuasai

1. **N-ary Tree (Pohon Bercabang Banyak)**
   - Setiap node adalah satu **posisi papan**, dan setiap *edge* adalah satu **langkah legal**.
   - Di catur, rata-rata *branching factor* ($b$) adalah ~30–35 langkah legal per posisi.
2. **Depth / Ply vs Full Move**
   - `1 ply` = 1 setengah langkah (hanya Putih *atau* hanya Hitam).
   - **Mate in 1 (M1)** = `1 ply` (`Pemain #`).
   - **Mate in 2 (M2)** = `3 ply` (`Pemain 1 → Lawan 1 → Pemain 2 #`).
   - **Mate in 3 (M3)** = `5 ply` (`Pemain 1 → Lawan 1 → Pemain 2 → Lawan 2 → Pemain 3 #`).
3. **Depth-First Search (DFS) & Backtracking**
   - Menelusuri satu cabang sampai kedalaman maksimum sebelum mundur (*backtrack*) ke cabang lain.
   - Pastikan state papan per cabang **terisolasi** (pakai `Board.copy()` pada [`Board.java`](../src/main/java/chess/Board.java) atau pola *make/unmake*) agar perubahan cabang A tidak merusak cabang B.
4. **Leaf Node & Terminal Node**
   - **Terminal Node**: permainan selesai (`isCheckmate` atau `isStalemate`) — tidak perlu rekursi lebih dalam.
   - **Leaf Node (`depth == 0`)**: batas kedalaman tercapai → panggil `BoardEvaluator` (atau lanjut ke *Quiescence Search*).

---

## 3. Algoritma Inti untuk Chess Puzzle Engine

### A. Minimax & Negamax
- **Minimax**: pemain `MAX` memilih nilai terbesar, pemain `MIN` memilih nilai terkecil.
- **Negamax** menyederhanakan implementasi menjadi 1 fungsi saja karena catur bersifat *zero-sum* ($\text{score}(A) = -\text{score}(B)$):
  ```java
  int negamax(Board board, Color turn, int depth, int alpha, int beta, int ply) {
      List<Move> legalMoves = board.getLegalMoves(turn);
      if (legalMoves.isEmpty()) {
          if (board.isInCheck(turn)) {
              // Sisi yang sedang giliran terkena skakmat!
              return -(EvaluationScore.MATE_SCORE - ply);
          }
          return 0; // Stalemate
      }

      if (depth == 0) {
          return quiescence(board, turn, alpha, beta, ply);
      }

      List<Move> ordered = moveOrderer.orderMoves(board, legalMoves, turn, ttMove, ply);
      int best = Integer.MIN_VALUE / 2;

      for (Move move : ordered) {
          Board next = board.copy();
          next.makeMove(move, turn);

          int score = -negamax(next, turn.opposite(), depth - 1, -beta, -alpha, ply + 1);
          best = Math.max(best, score);
          alpha = Math.max(alpha, score);

          if (alpha >= beta) {
              moveOrderer.recordCutoff(move, ply, depth);
              break; // Beta-cutoff (Alpha-Beta Pruning)
          }
      }
      return best;
  }
  ```

### B. Alpha-Beta Pruning
- `alpha`: skor minimum yang **sudah dijamin** bisa didapat pemain saat ini.
- `beta`: skor maksimum yang **diizinkan** oleh lawan (jika melebihi `beta`, lawan punya pilihan sebelumnya yang lebih baik untuk dirinya sehingga cabang ini tidak akan pernah terjadi).
- Kondisi `alpha >= beta` memangkas seluruh sisa anak node tanpa mengubah hasil akhir Minimax.
- Dengan *Move Ordering* yang baik (Tim 3), kompleksitas turun drastis dari $O(b^d)$ mendekati $O(b^{d/2})$.

### C. Mate-Distance Scoring & Dynamic Counter-Play (Mate in N)
- Memakai `-(MATE_SCORE - ply)` membuat engine **otomatis** berperilaku cerdas di mode puzzle:
  - **Saat menyerang**: selalu memilih **skakmat tercepat** (`ply` terkecil → skor paling tinggi).
  - **Saat bertahan (counter-play lawan)**:
    1. Jika pemain salah langkah di awal (mis. gagal M3), muncul cabang yang lolos dari mate (skor biasa seperti `-150` atau `+300` jauh lebih baik daripada `-99_995`). Engine lawan **otomatis memilih langkah counter untuk keluar dari ancaman mate**.
    2. Jika semua cabang tetap berakhir mate, engine lawan memilih perlawanan terlama (*longest resistance*).

### D. Iterative Deepening DFS (IDDFS)
- Menjalankan `negamax` berurutan untuk `depth = 1, 2, ..., maxDepth` sambil memeriksa `timeLimitMs`:
  - Selalu punya hasil terbaik valid kapan pun waktu habis.
  - Langkah terbaik dari `depth = d - 1` disimpan di `TranspositionTable` / dipakai `MoveOrderer` untuk mempercepat `depth = d` secara signifikan.

### E. Quiescence Search (Menghindari *Horizon Effect*)
- Jika `depth == 0` berhenti tepat setelah Menteri memakan Pion yang dilindungi, evaluasi statis akan mengira posisi unggul +900 padahal langkah berikutnya Menteri dimakan balik.
- Solusinya: di `depth == 0`, lanjutkan DFS **khusus langkah makan** (`getCaptureAndCheckMoves`) sampai posisi tenang (*quiet*).
- Jangan lupa gunakan **Stand Pat** (`int standPat = evaluator.evaluate(board, turn); if (standPat >= beta) return beta;`) karena di posisi tenang, pemain tidak wajib memakan jika posisi sudah cukup bagus.

### F. Principal Variation (PV) Extraction
- Simpan array/list `pv` dari setiap node atau rekonstruksi garis langkah terbaik dengan mengikuti entri `bestMove` dari `TranspositionTable` hingga kedalaman `depth` agar `SearchResult.principalVariation()` dan `PuzzleMoveEvaluation.refutationLine()` dapat dijelaskan ke pemain.

---

## 4. Jebakan Umum (*Common Pitfalls*)
- **Lupa negasi `-beta, -alpha` di Negamax**: batas atas & bawah wajib dibalik dan dinegasikan setiap turun 1 ply.
- **Salah tanda `MATE_SCORE`**: yang terkena skakmat adalah pihak yang **sedang mendapat giliran (`turn`)** dan punya `legalMoves.isEmpty() && isInCheck(turn)` → nilainya harus negatif (`-(MATE_SCORE - ply)`).
- **Mutasi `Board` tanpa copy**: memanggil `board.makeMove(...)` langsung tanpa `board.copy()` akan merusak posisi cabang saudara (*sibling*).
- **Melampaui batas waktu di tengah cabang**: cek batas waktu hanya setelah selesai minimal `depth = 1` agar `bestMove` tidak pernah `null`.

---

## 5. Checklist Kontrak (`ChessSearchEngine`)
- [ ] `searchBestMove(board, sideToMove, config)` mengembalikan `SearchResult` lengkap dengan `rankedMoves`, `principalVariation`, dan metrik (`nodesVisited`, `alphaBetaCutoffs`, `transpositionHits`).
- [ ] `evaluatePlayerMove(board, playerColor, playerMove, config)` menghitung `MoveGrade`, `centipawnLoss`, `solvesStep`, serta `bestOpponentReply` & `refutationLine`.
- [ ] `findForcedMate(board, attacker, maxMoves)` mendeteksi paksaan Mate in 1/2/3 dalam `2 * maxMoves - 1` ply.
- [ ] Unit test JUnit 5 mencakup Mate in 1, Mate in 2, taktik menang materi, perbandingan jumlah node dengan vs tanpa Alpha-Beta, serta refutation saat pemain salah langkah.
