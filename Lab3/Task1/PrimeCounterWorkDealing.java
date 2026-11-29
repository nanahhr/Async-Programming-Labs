package Lab3.Task1;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

// Підрахунок простих чисел за схемою Work Dealing:
// головний потік заздалегідь розбиває рядки матриці на шматки та роздає їх пулу потоків
public class PrimeCounterWorkDealing {

    // Рахує кількість простих чисел у матриці паралельно за допомогою
    // ExecutorService
    public static long countPrimes(int[][] matrix) throws InterruptedException, ExecutionException {
        int totalRows = matrix.length;
        // Якщо рядків немає — одразу повертаємо 0
        if (totalRows == 0) {
            return 0L;
        }

        // Беремо стільки потоків, скільки є ядер процесора, але не більше ніж рядків у
        // матриці
        int threads = Math.min(totalRows, Math.max(1, Runtime.getRuntime().availableProcessors()));
        // Створюємо пул із фіксованою кількістю робочих потоків
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        // Тут зберігатимемо "обіцянки" (Future) з результатами кожного потоку
        List<Future<Long>> futures = new ArrayList<>(threads);

        try {
            // Ділимо рядки порівну між потоками: базовий розмір блоку + по 1 рядку для
            // перших 'remainder' потоків
            int baseChunk = totalRows / threads;
            int remainder = totalRows % threads;
            int currentStart = 0;

            for (int i = 0; i < threads; i++) {
                int chunkSize = baseChunk + (i < remainder ? 1 : 0);
                int startRow = currentStart;
                int endRow = startRow + chunkSize;
                currentStart = endRow; // Наступний блок почнеться з кінця поточного

                // На випадок порожнього діапазону пропускаємо ітерацію
                if (startRow >= endRow) {
                    continue;
                }

                // Створюємо задачу (Callable), яка поверне кількість простих чисел у своєму
                // шматку рядків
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

                // Відправляємо задачу у пул і зберігаємо Future для подальшого отримання
                // результату
                futures.add(executor.submit(chunkTask));
            }

            // Чекаємо завершення кожного потоку через future.get() і додаємо його результат
            // до загальної суми
            long totalPrimes = 0;
            for (Future<Long> future : futures) {
                totalPrimes += future.get();
            }
            return totalPrimes;
        } finally {
            // Закриваємо пул потоків після роботи, щоб не залишати активних фонових потоків
            executor.shutdown();
        }
    }
}