package Lab3.Task1;

import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;

// Підрахунок простих чисел через Work Stealing (ForkJoinPool)
// Вільні потоки самі "крадуть" підзадачі у завантажених потоків
public class PrimeCounterWorkStealing {

    // Рекурсивна задача, яка ділить рядки матриці навпіл, поки їх не стане <=
    // ROW_THRESHOLD
    private static class WorkStealingPrimeTask extends RecursiveTask<Long> {
        private static final int ROW_THRESHOLD = 16; // Поріг рядків для прямого підрахунку
        private final int[][] matrix;
        private final int startRow;
        private final int endRow;

        WorkStealingPrimeTask(int[][] matrix, int startRow, int endRow) {
            this.matrix = matrix;
            this.startRow = startRow;
            this.endRow = endRow;
        }

        @Override
        protected Long compute() {
            int rowCount = endRow - startRow;

            // Базовий випадок: рахуємо прості числа напряму у вибраних рядках
            if (rowCount <= ROW_THRESHOLD) {
                long count = 0;
                for (int r = startRow; r < endRow; r++) {
                    for (int val : matrix[r]) {
                        if (PrimeMath.isPrime(val)) {
                            count++;
                        }
                    }
                }
                return count;
            }

            // Ділимо діапазон рядків на дві підзадачі
            int mid = startRow + rowCount / 2;
            WorkStealingPrimeTask leftTask = new WorkStealingPrimeTask(matrix, startRow, mid);
            WorkStealingPrimeTask rightTask = new WorkStealingPrimeTask(matrix, mid, endRow);

            leftTask.fork(); // Запускаємо ліву підзадачу асинхронно в пулі
            long rightResult = rightTask.compute();
            long leftResult = leftTask.join();// Праву рахуємо в поточному потоці
            return leftResult + rightResult;// Чекаємо результат лівої підзадачі
        }
    }

    // Запускає підрахунок у ForkJoinPool і коректно закриває пул після роботи
    public static long countPrimes(int[][] matrix) {
        int parallelism = Math.max(2, Runtime.getRuntime().availableProcessors());
        ForkJoinPool pool = new ForkJoinPool(parallelism);
        try {
            return pool.invoke(new WorkStealingPrimeTask(matrix, 0, matrix.length));
        } finally {
            pool.shutdown();
        }
    }
}