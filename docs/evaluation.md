# Position Evaluation & Move Grader Guide (Tim 2 — `chess.engine.eval`)

Panduan belajar untuk modul **Position Evaluator & Move Quality Grader** (`BoardEvaluator`, `MoveQualityGrader`) pada rancangan [Chess Puzzle Engine](./chess-puzzle-engine-design.md).

---

## 1. Visualisasi Pipeline Evaluasi & Piece-Square Table (PST)

```mermaid
flowchart LR
    B["Board State"] --> M["Material (+100..+900)"]
    B --> P["PST 8x8 Matrix"]
    B --> PS["Pawn Structure (Passed/Doubled/Isolated)"]
    B --> AG["AttackGraph (Hanging/Pinned/KingZone)"]
    M --> SUM["Total Centipawn Score"]
    P --> SUM
    PS --> SUM
    AG --> SUM
    SUM --> GR["MoveQualityGrader (CPL -> BEST..BLUNDER)"]
```

Contoh matriks **Knight Piece-Square Table (`row 0 = rank 8` s.d. `row 7 = rank 1`)** untuk Putih (untuk Hitam gunakan cermin `KNIGHT_PST[7 - row][col]`):

```text
       a    b    c    d    e    f    g    h
  8 [ -50, -40, -30, -30, -30, -30, -40, -50 ]  <- row 0 (pinggir lemah)
  7 [ -40, -20,   0,   0,   0,   0, -20, -40 ]  <- row 1
  6 [ -30,   0, +10, +15, +15, +10,   0, -30 ]  <- row 2
  5 [ -30,  +5, +15, +20, +20, +15,  +5, -30 ]  <- row 3 (kontrol pusat +20)
  4 [ -30,   0, +15, +20, +20, +15,   0, -30 ]  <- row 4 (kontrol pusat +20)
  3 [ -30,  +5, +10, +15, +15, +10,  +5, -30 ]  <- row 5
  2 [ -40, -20,   0,  +5,  +5,   0, -20, -40 ]  <- row 6
  1 [ -50, -40, -30, -30, -30, -30, -40, -50 ]  <- row 7 (baris awal)
```

---

## 2. Konsep Inti yang Wajib Dikuasai

1. **Satuan Centipawn (cp)**
   - `100 cp` = nilai 1 Pion.
   - Bobot dasar materi:
     - Pion = `100`
     - Kuda = `320`
     - Gajah = `330` *(sedikit di atas Kuda pada posisi terbuka; pasangan 2 Gajah sering diberi bonus +30 cp)*
     - Benteng = `500`
     - Menteri = `900`
   - Evaluasi **selalu harus simetris**: pada posisi awal permainan, `evaluate(board, WHITE) == 0` dan `evaluate(board, BLACK) == 0`.
2. **2D Matrix Lookup & Mirroring (*Piece-Square Tables* / PST)**
   - Nilai bidak tidak hanya bergantung jenisnya, tetapi juga posisinya di papan `8×8`:
     - Kuda di pusat (`d4, e4, d5, e5`) jauh lebih kuat daripada di pinggir (`a1, h8`).
     - Pion pusat (`d4, e4`) dan pion maju dekat promosi (rank 6–7) bernilai lebih tinggi.
     - **Mirroring**: jika tabel PST ditulis dari sudut pandang Putih (`row 0 = rank 8`, `row 7 = rank 1`), maka untuk bidak Hitam cukup akses baris cermin `pst[7 - row][col]`.
3. **Fase Permainan (*Middlegame vs Endgame*)**
   - **Middlegame** (Menteri/Benteng masih banyak): Raja harus aman di sudut hasil castling (`g1`/`c1`) dengan pelindung pion di depannya.
   - **Endgame** (materi non-raja menipis, mis. tanpa Menteri): Raja harus aktif maju ke pusat papan untuk mendukung pion!

---

## 3. Komponen Evaluasi Statis (`BoardEvaluator`)

Gabungkan beberapa sinyal ringan agar cepat dipanggil di jutaan *leaf node*:

1. **Material Balance**: selisih jumlah nilai materi sisi `perspective` dikurangi lawan.
2. **Piece-Square Table (PST)**: bonus/penalti posisi tiap bidak di papan.
3. **Struktur Pion**:
   - **Doubled Pawn** (≥ 2 pion sekutu di file yang sama): penalti kecil (`-15 cp`).
   - **Isolated Pawn** (tidak ada pion sekutu di file kiri maupun kanan): penalti (`-15 cp`).
   - **Passed Pawn** (tidak ada pion lawan di file yang sama maupun file sebelahnya di depan pion ini): bonus progresif makin besar di rank 5–7 (`+20` sampai `+100 cp`).
4. **Mobilitas & Keamanan Raja**:
   - Penalti jika Raja berada di file terbuka tanpa pelindung pion di middlegame.
   - Bonus untuk Benteng di *open file* / *semi-open file* dan di rank ke-7 (`row 1` untuk Putih).
5. **Integrasi `AttackGraph` dari Tim 1 (`evaluate(board, graph, perspective)`)**:
   - **Hanging Piece**: penalti jika ada bidak bernilai tinggi yang diserang lawan tanpa perlindungan.
   - **Pinned Piece**: penalti sedang karena bidak ter-pin kehilangan mobilitas.
   - **King Zone Pressure**: gunakan `kingZoneAttackWeight(graph, board, defender)` untuk menilai seberapa bahaya ancaman ke Raja.

---

## 4. Penilaian Kualitas Langkah Puzzle (`MoveQualityGrader`)

Digunakan untuk memberi umpan balik apakah langkah pemain akurat atau blunder:

### A. Menghitung *Centipawn Loss (CPL)*
- Misal sebelum melangkah, skor terbaik langkah optimal menurut engine adalah $S_{\text{best}}$, dan setelah langkah pemain skor terbaiknya adalah $S_{\text{player}}$ (keduanya dari sudut pandang pemain).
- $\text{CPL} = \max(0, S_{\text{best}} - S_{\text{player}})$.

### B. Penanganan Kasus Khusus Skakmat (`mateInPlies`)
Jangan langsung mengurangi angka `100_000` secara mentah dengan angka biasa tanpa aturan jelas:
- Jika `bestScore.isMate()` positif (ada skakmat paksa) dan `playerScore` **tidak mate** → otomatis **`BLUNDER`** (membuang kemenangan paksa!), meski keunggulan materi masih positif.
- Jika `bestScore` dan `playerScore` sama-sama mate menang:
  - Jika `playerScore.mateInPlies() <= bestScore.mateInPlies()` → **`BEST`**.
  - Jika sedikit lebih lambat (mis. mate dalam 3 padahal ada mate dalam 2) → **`EXCELLENT`** atau **`GOOD`**.
- Jika `playerScore.isMate()` negatif (langkah pemain justru membuat dirinya kena skakmat lawan padahal sebelumnya tidak) → **`BLUNDER`**.

### C. Ambang Klasifikasi Standar
- `BEST`: CPL `0`
- `EXCELLENT`: CPL `1 .. 25`
- `GOOD`: CPL `26 .. 75`
- `INACCURACY`: CPL `76 .. 150`
- `MISTAKE`: CPL `151 .. 300`
- `BLUNDER`: CPL `> 300` (atau membuang forced mate / masuk ke forced mate)

---

## 5. Jebakan Umum (*Common Pitfalls*)
- **Evaluasi tidak simetris**: kalau `evaluate(initialBoard, WHITE) != 0`, berarti ada tabel PST yang salah arah baris (`row 0` tertukar dengan `row 7`)! Pastikan di repo ini `row 0 = rank 8` (sisi Hitam) dan `row 7 = rank 1` (sisi Putih).
- **Evaluasi terlalu lambat**: hindari memanggil `board.getLegalMoves()` penuh di setiap leaf node hanya untuk menghitung mobilitas; manfaatkan `AttackGraph` atau hitung cepat per bidak.
- **Lupa perspektif sudut pandang**: pastikan `evaluate(board, BLACK) == -evaluate(board, WHITE)`.

---

## 6. Checklist Kontrak (`BoardEvaluator`, `MoveQualityGrader`)
- [ ] `evaluate(board, WHITE) == -evaluate(board, BLACK)` selalu berlaku (*zero-sum symmetry*).
- [ ] Posisi awal mengembalikan `0`.
- [ ] PST untuk semua 6 bidak + mirroring Hitam sudah terverifikasi (`row 0 = rank 8`, `row 7 = rank 1`).
- [ ] `evaluate(board, graph, perspective)` memanfaatkan sinyal taktis dari `AttackGraph` (`hangingPieces`, `pinnedPieces`, `kingZoneAttackWeight`).
- [ ] `MoveQualityGrader` mengklasifikasikan `BEST` hingga `BLUNDER` dengan akurat termasuk kasus transisi `mateInPlies`.
