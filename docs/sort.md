# Sort & Move Ordering Guide (Tim 3 — `chess.engine.ordering`)

Panduan belajar untuk modul **Move Ordering & Sorting** (`MoveOrderer`) pada rancangan [Chess Puzzle Engine](./chess-puzzle-engine-design.md).

---

## 1. Visualisasi Pipeline Move Ordering & Binary Max-Heap

```mermaid
flowchart LR
    L["35 Langkah Legal"] --> S["Beri Skor Prioritas (TT -> MVV-LVA -> Promo -> Killer -> History)"]
    S --> H["Build Max-Heap / Sort"]
    H --> P["Ambil Langkah Teratas (#1)"]
    P --> AB{"Alpha-Beta Cutoff?"}
    AB -- "Ya (alpha >= beta)" --> CUT["Stop! Sisa 34 langkah tidak perlu diuji"]
    AB -- "Tidak" --> NEXT["Ambil langkah berikutnya (#2, #3, ...)"] --> AB
```

```mermaid
flowchart TD
    H0["[0] 1,000,000 | e4 (TT Best Move)"] --> H1["[1] 108,900 | PxQ (MVV-LVA)"]
    H0 --> H2["[2] 80,000 | Nf3 (Killer Move)"]
    H1 --> H3["[3] 100,100 | QxP (MVV-LVA)"]
    H1 --> H4["[4] 95,000 | e8=Q (Promotion)"]
    H2 --> H5["[5] 1,200 | Bc4 (History)"]
    H2 --> H6["[6] 0 | a3 (Quiet Move)"]
```

---

## 2. Fondasi Algoritma Sorting yang Wajib Dikuasai

1. **Kompleksitas & Karakteristik Sorting**
   - $O(n^2)$ (*Insertion Sort*, *Selection Sort*) vs $O(n \log n)$ (*MergeSort*, *QuickSort*, *HeapSort*).
   - **Stable Sort** (urutan elemen bernilai sama dipertahankan) vs **Unstable Sort**.
   - **Comparator di Java**: membandingkan dua kandidat berdasarkan skor integer tanpa *overflow* (`Integer.compare(scoreB, scoreA)` untuk urutan menurun, bukan `scoreB - scoreA`).
2. **MergeSort & QuickSort (*Divide and Conquer*)**
   - Memahami cara membagi daftar langkah dan menggabungkan / mempartisi berdasarkan skor prioritas.
   - Cocok jika tim ingin mengimplementasikan algoritma sorting deterministik sendiri untuk mengurutkan `List<EvaluatedMove>` atau `List<Move>`.
3. **Insertion Sort untuk Ukuran Kecil**
   - Dalam satu posisi catur biasanya hanya ada ~20–40 langkah legal. Pada array kecil, *Insertion Sort* sering sangat cepat karena alokasi memorinya minim.
4. **Binary Max-Heap (`PriorityQueue`) & *Lazy Move Picking***
   - Operasi `heapify` $O(n)$ dan ekstraksi elemen terbaik `poll()` $O(\log n)$.
   - **Keuntungan besar di Alpha-Beta**: jika langkah urutan ke-1 sudah memicu *beta-cutoff*, sisa ~30 langkah di cabang itu tidak pernah perlu dikeluarkan atau di-sort penuh!

---

## 3. Mengapa Move Ordering Menentukan Kecepatan Engine?

| Skenario Urutan Langkah | Jumlah Node yang Dijelajahi ($b=35, d=4$) |
| :--- | :--- |
| Urutan terburuk (langkah jelek dulu) | $\approx b^d = 1.500.625$ node |
| Urutan optimal (langkah terbaik dulu) | $\approx 2 \cdot b^{d/2} \approx 2.450$ node |

Artinya, **algoritma sort & heuristik dari Tim 3 menentukan apakah kedalaman 4–5 ply berjalan dalam hitungan milidetik atau detik.**

---

## 4. Heuristik Prioritas Langkah Catur

Urutkan kandidat langkah dari prioritas tertinggi ke terendah:

### 1) `ttBestMove` (Langkah Terbaik dari Transposition Table)
- Jika posisi saat ini pernah dievaluasi di depth lebih dangkal (mis. dari *Iterative Deepening*), `ttBestMove` hampir selalu tetap menjadi langkah terbaik → beri skor tertinggi (mis. `1_000_000`).

### 2) MVV-LVA (*Most Valuable Victim – Least Valuable Attacker*)
Untuk setiap langkah makan (*capture*), beri skor berdasarkan nilai korban dikurangi nilai penyerang:
$$\text{score} = 100\_000 + (10 \times \text{value}(\text{victim})) - \text{value}(\text{attacker})$$

| Contoh Langkah Makan | Nilai Korban | Nilai Penyerang | Skor MVV-LVA |
| :--- | :---: | :---: | :---: |
| Pion makan Menteri (`PxQ`) | 900 | 100 | `108_900` |
| Kuda makan Menteri (`NxQ`) | 900 | 320 | `108_680` |
| Menteri makan Menteri (`QxQ`) | 900 | 900 | `108_100` |
| Pion makan Benteng (`PxR`) | 500 | 100 | `104_900` |
| Menteri makan Pion (`QxP`) | 100 | 900 | `100_100` |

*Jangan lupa kasus **En Passant**: pada en passant, petak tujuan (`move.to()`) bernilai `null`, sedangkan korban adalah Pion di baris asal (`new Position(move.from().row(), move.to().col())`)!*

### 3) Promosi Pion & Langkah Skak
- Promosi ke Menteri (`=Q`) memberi lonjakan materi sangat besar → prioritaskan tinggi (mis. `95_000` + bobot jenis promosi).
- Langkah yang memberi **skak** (opsional jika dicek cepat) sering menjadi langkah paksa di puzzle (*forcing moves*).

### 4) *Killer Moves* (Langkah Tenang yang Memicu Cutoff)
- Simpan maksimal **2 slot Killer Move per `ply`** (`Move[MAX_PLY][2]`).
- Ketika langkah non-capture menyebabkan *beta-cutoff*, `ChessSearchEngine` memanggil `recordCutoff(move, ply, depth)`.
- Pada node saudara di `ply` yang sama, langkah yang cocok dengan slot killer diberi bonus skor (mis. `80_000` untuk slot 0, `70_000` untuk slot 1).

### 5) *History Heuristic*
- Tabel `int[2][64][64]` (`[color][fromSquare][toSquare]` atau `[64][64]`).
- Setiap kali langkah non-capture memicu *beta-cutoff* di kedalaman `depth`, tambahkan `history[fromIndex][toIndex] += depth * depth`.
- Langkah tenang yang sering bagus di berbagai posisi otomatis naik di atas langkah acak lainnya.

### 6) Ranking Akhir `EvaluatedMove` (`sortEvaluatedMoves`)
- Mengurutkan hasil evaluasi seluruh langkah legal dari skor terbaik ke terburuk:
  - Forced mate menang positif diurutkan berdasarkan `mateInPlies` **terkecil** (M1 sebelum M2).
  - Skor biasa diurutkan berdasarkan `centipawns` **terbesar**.
  - Forced mate kalah negatif diurutkan berdasarkan `mateInPlies` **terbesar** (tahan selama mungkin).

---

## 5. Jebakan Umum (*Common Pitfalls*)
- **Integer overflow saat menulis Comparator**: hindari `return bScore - aScore;` jika skor bisa mendekati `Integer.MAX_VALUE` / `MIN_VALUE`; selalu gunakan `Integer.compare(bScore, aScore)`.
- **Membuang langkah yang tidak diprioritaskan**: `orderMoves` hanya boleh **mengubah urutan**, tidak boleh menghapus atau menambah langkah dari `legalMoves`.
- **Menyimpan langkah makan ke tabel Killer**: Killer Move khusus untuk langkah *quiet* (non-capture), karena capture sudah otomatis diprioritaskan oleh MVV-LVA.
- **Lupa memanggil `clearHeuristics()`** antar pencarian independen (atau saat reset game).

---

## 6. Checklist Kontrak (`MoveOrderer`)
- [ ] `orderMoves(board, legalMoves, turn, ttBestMove, ply)` selalu mengembalikan permutasi lengkap dari `legalMoves` dengan `ttBestMove` di urutan pertama.
- [ ] `recordCutoff(move, ply, depth)` memperbarui *Killer Move* (maks 2 per `ply`, tidak duplikat) dan *History Table*.
- [ ] `clearHeuristics()` membersihkan *Killer* dan *History* dengan aman.
- [ ] `sortEvaluatedMoves(moves)` menggunakan algoritma sorting deterministik dan menangani perbandingan `EvaluationScore` (normal vs forced mate).
- [ ] Unit test JUnit 5 menguji urutan `ttBestMove > PxQ > QxP > quiet`, efek `recordCutoff`, dan ranking `EvaluatedMove`.
