package Lab3.Task1;

import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;

// Підрахунок простих чисел за підходом Work Stealing (ForkJoinPool):
// задачі рекурсивно діляться навпіл, а вільні потоки можуть "вкрасти" підзадачі у зайнятих
public class PrimeCounterWorkStealing {

    // Рекурсивна задача з результатом типу Long: ділить діапазон рядків, поки їх не
    // стане <= ROW_THRESHOLD
    private static class WorkStealingPrimeTask extends RecursiveTask<Long> {
        private static final int ROW_THRESHOLD = 16; // Максимальна кількість рядків для прямого підрахунку без
                                                     // подальшого ділення
        private final int[][] matrix;
        private final int startRow;
        private final int endRow;

        // Зберігаємо матрицю та межі рядків [startRow; endRow) для цієї підзадачі
        WorkStealingPrimeTask(int[][] matrix, int startRow, int endRow) {
            this.matrix = matrix;
            this.startRow = startRow;
            this.endRow = endRow;
        }

        @Override
        protected Long compute() {
            int rowCount = endRow - startRow;

            // Базовий випадок: рядків небагато, тому рахуємо прості числа напряму в
            // поточному потоці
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

            // Якщо рядків забагато — ділимо діапазон на дві половини (ліву і праву
            // підзадачі)
            int mid = startRow + rowCount / 2;
            WorkStealingPrimeTask leftTask = new WorkStealingPrimeTask(matrix, startRow, mid);
            WorkStealingPrimeTask rightTask = new WorkStealingPrimeTask(matrix, mid, endRow);

            leftTask.fork(); // Відправляємо ліву підзадачу у чергу пулу, щоб її міг виконати вільний потік
            long rightResult = rightTask.compute(); // Праву підзадачу рахуємо одразу у поточному потоці
            long leftResult = leftTask.join(); // Чекаємо завершення лівої підзадачі та забираємо її результат
            return leftResult + rightResult; // Повертаємо суму простих чисел з обох частин
        }
    }

    // Створює ForkJoinPool, запускає кореневу задачу і коректно закриває пул після
    // виконання
    public static long countPrimes(int[][] matrix) {
        // Обираємо рівень паралелізму не менше 2, але підлаштований під кількість ядер
        // процесора
        int parallelism = Math.max(2, Runtime.getRuntime().availableProcessors());
        ForkJoinPool pool = new ForkJoinPool(parallelism);
        try {
            // Запускаємо підрахунок для всієї матриці від 0 до matrix.length і чекаємо
            // фінальний результат
            return pool.invoke(new WorkStealingPrimeTask(matrix, 0, matrix.length));
        } finally {
            // Закриваємо пул потоків, щоб не залишалося зайвих активних потоків
            pool.shutdown();
        }
    }
}