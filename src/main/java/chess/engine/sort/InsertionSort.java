package chess.engine.sort;

import java.util.List;

public class InsertionSort {
    public static void sort(List<Integer> list) {
        if (list == null || list.size() <= 1) return;
        int[] arr = new int[list.size()];
        for (int i = 0; i <list.size(); i++) {
            arr[i] = list.get(i);
        }
        for (int i = 0; i < arr.length; i++) {
            int key = arr[i];
            int j = i - 1;
            while (j >= 0 && arr[j] > key) {
                arr[j + 1] = arr[j];
                j -= 1;
            }
            arr[j + 1] = key;
        }
        list.clear();
        for (int i = 0; i < arr.length; i++) {
            list.add(i, arr[i]);
        }
    }
}
