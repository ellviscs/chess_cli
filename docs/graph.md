# Graph & Transposition DAG Guide (Tim 1 — `chess.engine.graph`)

Panduan belajar untuk modul **Tactical Graph & State DAG** (`AttackGraphAnalyzer`, `ZobristHasher`, `TranspositionTable`) pada rancangan [Chess Puzzle Engine](./chess-puzzle-engine-design.md).

---

## 1. Fondasi Struktur Data Graph yang Wajib Dikuasai

1. **Representasi Directed Graph ($G = (V, E)$)**
   - **Vertex ($V$)**: 64 petak papan (`Position(row, col)` dari `0..7`).
   - **Directed Edge ($u \to v$)**: bidak di petak $u$ **menyerang** (jika lawan) atau **melindungi** (jika sekutu) petak $v$.
   - **Adjacency List**: `Map<Position, Set<Position>>` jauh lebih hemat memori dibanding matriks $64 \times 64$ untuk papan yang jarang.
2. **Reverse Graph & Degree**
   - `attacksFrom`: `u -> {petak yang diserang u}` (*out-degree* = jangkauan serangan bidak di `u`).
   - `attackedBy` & `defendedBy`: *reverse adjacency list* `v -> {bidak yang mengarah ke v}` (*in-degree* = jumlah penyerang/pelindung pada petak `v`).
3. **BFS (*Breadth-First Search*)**
   - Menelusuri graph lapis demi lapis memakai `Queue<Position>` dan `boolean[8][8] visited` untuk mencari **jarak minimum (shortest path)** pada graph tak berbobot (*unweighted*).
4. **DAG (*Directed Acyclic Graph*) untuk Ruang State**
   - Dua urutan langkah berbeda (mis. `1. e4 e5 2. Nf3 Nc6` vs `1. Nf3 Nc6 2. e4 e5`) mencapai posisi papan yang **identik**.
   - Artinya pohon permainan catur sebenarnya membentuk **DAG**; node yang sama cukup dievaluasi sekali lalu disimpan di *Transposition Table*.

---

## 2. Penerapan Graph di Chess Engine

### A. Knight Shortest Path dengan BFS
Contoh mencari jumlah langkah minimum Kuda dari `from` ke `to`:
```java
int knightShortestPath(Position from, Position to) {
    if (from.equals(to)) return 0;
    int[][] deltas = {{-2,-1},{-2,1},{-1,-2},{-1,2},{1,-2},{1,2},{2,-1},{2,1}};
    boolean[][] visited = new boolean[8][8];
    Queue<Position> queue = new ArrayDeque<>();

    visited[from.row()][from.col()] = true;
    queue.add(from);

    int steps = 0;
    while (!queue.isEmpty()) {
        int levelSize = queue.size();
        steps++;
        for (int i = 0; i < levelSize; i++) {
            Position cur = queue.poll();
            for (int[] d : deltas) {
                Position next = new Position(cur.row() + d[0], cur.col() + d[1]);
                if (!next.isValid() || visited[next.row()][next.col()]) continue;
                if (next.equals(to)) return steps;
                visited[next.row()][next.col()] = true;
                queue.add(next);
            }
        }
    }
    return -1;
}
```

### B. Deteksi Taktik dari `AttackGraph`
1. **Hanging Piece**: vertex bidak $v$ di mana `attackedBy.get(v)` tidak kosong dan `defendedBy.get(v)` kosong (atau diserang oleh bidak yang nilainya lebih murah).
2. **Fork**: vertex bidak $u$ yang memiliki minimal 2 target berbeda $v_1, v_2 \in \text{attacksFrom}(u)$ berisi bidak lawan bernilai lebih tinggi (atau Raja, atau tidak terlindungi).
3. **Pin (*Ray / Path Traversal*)**:
   - Dari tiap `Rook`, `Bishop`, atau `Queen` milik sisi $C$, telusuri arah sinarnya (`stepRow, stepCol`):
     - Catat bidak pertama yang ditemui; jika milik lawan, teruskan sinar di belakangnya.
     - Jika sebelum mentok batas papan/bidak lain sinar itu langsung mengenai **Raja lawan**, maka bidak pertama tersebut berstatus **pinned**!
4. **King Zone Attack Weight**:
   - Hitung jumlah & bobot penyerang lawan pada 8 petak di sekitar Raja (`kingZone`) menggunakan `attackedBy`.
5. **SEE (*Static Exchange Evaluation*)**:
   - Untuk satu petak `targetSquare`, simulasikan pertukaran berantai dengan selalu memilih penyerang/pelindung **termurah** yang tersedia (mirip pertarungan bergantian di satu vertex).

### C. Zobrist Hashing & Transposition Table (Game DAG)
- Siapkan tabel angka acak 64-bit deterministik (pakai `new Random(SEED)` agar selalu konsisten antar run):
  - `long[64][12] pieceKeys` (64 petak × 12 jenis bidak Putih/Hitam)
  - `long blackToMoveKey`
  - `long[16] castlingKeys` (4 bit hak castling: WK, WQ, BK, BQ)
  - `long[8] enPassantFileKeys`
- Nilai hash posisi dihitung dengan operasi **XOR (`^`)**:
  ```java
  long h = 0L;
  for (int sq = 0; sq < 64; sq++) {
      if (pieceAtSq != null) {
          h ^= pieceKeys[sq][pieceIndex(pieceAtSq)];
      }
  }
  if (sideToMove == Color.BLACK) h ^= blackToMoveKey;
  h ^= castlingKeys[castlingMask(board)];
  if (board.getEnPassantTarget() != null) {
      h ^= enPassantFileKeys[board.getEnPassantTarget().col()];
  }
  ```
- Pada `TranspositionTable`: simpan `TranspositionEntry(zobristKey, depth, score, boundType, bestMove)`:
  - `EXACT`: nilai pasti dalam jendela `(alpha, beta)`.
  - `LOWER_BOUND`: terjadi *beta-cutoff* (skor sebenarnya $\ge$ `score`).
  - `UPPER_BOUND`: tidak ada langkah menaikkan `alpha` (skor sebenarnya $\le$ `score`).

---

## 3. Jebakan Umum (*Common Pitfalls*)
- **Pawn attack vs Pawn move**: bidak Pion menyerang **diagonal** saja, bukan lurus ke depan! Saat membangun `AttackGraph`, edge serangan Pion harus tepat 2 arah diagonal depannya (termasuk ke petak kosong karena mengontrol petak Raja).
- **Lupa `sideToMove` / `enPassant` di Zobrist Hash**: dua posisi papan yang sama persis tetapi berbeda giliran (Putih vs Hitam) atau berbeda hak castling **tidak boleh** dianggap transposisi yang sama.
- **Memakai `TranspositionEntry` dari depth lebih dangkal**: di `ChessSearchEngine`, hasil `probe` hanya boleh memotong cabang jika `entry.depth() >= currentDepth`, sedangkan `entry.bestMove()` tetap aman dipakai untuk *Move Ordering* pada depth berapa pun.

---

## 4. Checklist Kontrak (`AttackGraphAnalyzer`, `ZobristHasher`, `TranspositionTable`)
- [ ] `build(board)` menghasilkan `AttackGraph` akurat (serangan pion diagonal, tidak menembus penghalang, `pinnedPieces`, `hangingPieces`, `forkTargets`).
- [ ] `knightShortestPath(from, to)` mengembalikan jarak BFS tepat (mis. `a1 -> h8 = 6`, `a1 -> a1 = 0`).
- [ ] `staticExchangeEval(...)` menghitung keuntungan/kerugian tukar bidak di 1 petak.
- [ ] `ZobristHasher.hash(...)` deterministik dan menghasilkan hash **identik** untuk transposisi urutan langkah berbeda.
- [ ] `TranspositionTable` mendukung `probe`, `store`, `clear`, `size` dengan kebijakan penggantian yang aman (*replace if deeper or always replace*).
