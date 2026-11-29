package Lab4.Task2;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

// Точка входу для Завдання 2 : виконує генерацію, обчислення та вивід асинхронно і виводить загальний час роботи усіх асинхронних операцій
public class Main {
    public static void main(String[] args) {
        System.out.println("=== ПР4. Варiант 8. Завдання 2: Середнє зi зрiзаними min та max ===\n");

        ExecutorService pool = Executors.newFixedThreadPool(4);
        TrimmedMeanService service = new TrimmedMeanService(pool);

        try {
            long startNs = System.nanoTime();

            CompletableFuture<Void> pipeline = service.logStartAsync()
                    .thenCompose(ignored -> {
                        CompletableFuture<int[]> sequence = service.generateSequenceAsync();
                        CompletableFuture<int[]> printedSequence = service.printSequenceAsync(sequence);
                        CompletableFuture<TrimmedMeanService.CalculationSummary> summary = service
                                .calculateTrimmedMeanAsync(printedSequence);
                        CompletableFuture<Void> printedResult = service.printResultAsync(summary);
                        return service.logEndAsync(printedResult);
                    });

            pipeline.join();

            double totalTimeMs = (System.nanoTime() - startNs) / 1_000_000.0;
            System.out.printf("%n[ЗАГАЛЬНИЙ ЧАС] Час роботи усiх асинхронних операцiй: %.3f мс%n", totalTimeMs);
        } finally {
            shutdownPool(pool);
        }
    }

    private static void shutdownPool(ExecutorService pool) {
        pool.shutdown();
        try {
            if (!pool.awaitTermination(5, TimeUnit.SECONDS)) {
                pool.shutdownNow();
            }
        } catch (InterruptedException e) {
            pool.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}