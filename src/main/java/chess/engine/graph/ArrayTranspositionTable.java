package chess.engine.graph;

import chess.engine.api.TranspositionTable;
import chess.engine.model.TranspositionEntry;

import java.util.Arrays;
import java.util.Optional;

/**
 * Implementasi TranspositionTable berbasis array berukuran tetap
 * dengan kebijakan Depth-Preferred Replacement.
 */
public class ArrayTranspositionTable implements TranspositionTable {
    // 1 << 16 artinya 2 pangkat 16 = 65.536 slot penyimpanan
    private static final int DEFAULT_CAPACITY = 1 << 16;

    private final TranspositionEntry[] table;
    private final int mask;
    private int size;

    public ArrayTranspositionTable() {
        this(DEFAULT_CAPACITY);
    }

    public ArrayTranspositionTable(int capacity) {
        if (capacity <= 0 || (capacity & (capacity - 1)) != 0) {
            throw new IllegalArgumentException("Capacity harus bilangan positif pangkat 2 (misal: 8, 16, 65536)");
        }
        this.table = new TranspositionEntry[capacity];
        this.mask = capacity - 1;
        this.size = 0;
    }

    @Override
    public Optional<TranspositionEntry> probe(long zobristKey) {
        int index = indexFor(zobristKey);
        TranspositionEntry entry = table[index];

        if (entry == null || entry.zobristKey() != zobristKey) {
            return Optional.empty();
        }
        return Optional.of(entry);
    }

    @Override
    public void store(TranspositionEntry entry) {
        if (entry == null) {
            return;
        }

        int index = indexFor(entry.zobristKey());
        TranspositionEntry existing = table[index];

        // Jika slot masih kosong, langsung simpan dan tambah jumlah isi (size)
        if (existing == null) {
            table[index] = entry;
            size++;
            return;
        }

        // Jika slot sudah terisi, timpa hanya jika data baru sama dalam atau lebih dalam
        if (entry.depth() >= existing.depth()) {
            table[index] = entry;
        }
    }

    @Override
    public void clear() {
        Arrays.fill(table, null);
        size = 0;
    }

    @Override
    public int size() {
        return size;
    }

    private int indexFor(long zobristKey) {
        return (int) (zobristKey & mask);
    }
}