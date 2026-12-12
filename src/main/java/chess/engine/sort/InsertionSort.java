package chess.engine.sort;

import java.util.Comparator;
import java.util.List;

public class InsertionSort {
    public static <T> void sort(List<T> list, Comparator<T> comparator, boolean ascending) {
        if (list == null || list.size() <= 1) return;
        for (int i = 0; i < list.size(); i++) {
            T key = list.get(i);
            int j = i - 1;
            if (ascending) {
                while (j >= 0 && comparator.compare(list.get(j), key) > 0) {
                    list.set(j + 1, list.get(j));
                    j--;
                }
            } else {
                while (j >= 0 && comparator.compare(list.get(j), key) < 0) {
                    list.set(j + 1, list.get(j));
                    j--;
                }
            }
            list.set(j + 1, key);
        }
    }
}
