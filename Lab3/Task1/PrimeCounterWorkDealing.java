package Lab3.Task1;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

// Підрахунок простих чисел у матриці за підходом Work Dealing:
// головний потік наперед ділить рядки на блоки та віддає їх потокам пулу ExecutorService
public class PrimeCounterWorkDealing {

    public static long countPrimes(int[][] matrix) throws InterruptedException, ExecutionException {
        int totalRows = matrix.length;
        // Якщо матриця порожня — повертаємо 0 одразу
        if (totalRows == 0) {
            return 0L;
        }

        // Кількість потоків не перевищує кількість рядків і доступних ядер процесора
        int threads = Math.min(totalRows, Math.max(1, Runtime.getRuntime().availableProcessors()));
        // Створюємо фіксований пул потоків для паралельної обробки блоків
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        // Список Future, щоб пізніше забрати результати кожного потоку
        List<Future<Long>> futures = new ArrayList<>(threads);

        try {
            // Рівномірно ділимо всі рядки між потоками: базовий розмір + по 1 рядку на
            // залишок
            int baseChunk = totalRows / threads;
            int remainder = totalRows % threads;
            int currentStart = 0;

            for (int i = 0; i < threads; i++) {
                int chunkSize = baseChunk + (i < remainder ? 1 : 0);
                int startRow = currentStart;
                int endRow = startRow + chunkSize;
                currentStart = endRow;

                // Пропускаємо порожній діапазон, якщо він раптом утворився
                if (startRow >= endRow) {
                    continue;
                }

                // Окрема задача для потоку: рахує прості числа у своєму діапазоні рядків
                Callable<Long> chunkTask = () -> {
                    long localCount = 0;
                    for (int r = startRow; r < endRow; r++) {
                        for (int val : matrix[r]) {
                            if (PrimeMath.isPrime(val)) {
                                localCount++;
                            }
                        }
                    }
                    return localCount;
                };

                // Відправляємо задачу в пул потоків
                futures.add(executor.submit(chunkTask));
            }

            // Чекаємо завершення всіх задач і підсумовуємо знайдені прості числа
            long totalPrimes = 0;
            for (Future<Long> future : futures) {
                totalPrimes += future.get();
            }
            return totalPrimes;
        } finally {
            // Закриваємо пул потоків, щоб не залишалося активних фонових потоків
            executor.shutdown();
        }
    }
}