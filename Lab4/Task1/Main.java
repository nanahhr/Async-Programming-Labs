package Lab4.Task1;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

// Точка входу для Завдання 1: запускає асинхронний ланцюжок розрахунку прайс-листа
public class Main {
    public static void main(String[] args) {
        System.out.println("=== ПР4. Варiант 8. Завдання 1: Асинхронний розрахунок прайс-листа ===\n");

        ExecutorService pool = Executors.newFixedThreadPool(4);
        PriceListService service = new PriceListService(pool);

        try {
            long totalStartNs = System.nanoTime();

            CompletableFuture<Void> pipeline = service.logInitializationAsync()
                    .thenCompose(ignored -> {
                        CompletableFuture<int[]> initial = service.generatePricesAsync();
                        CompletableFuture<int[]> printedInitial = service.printInitialPricesAsync(initial);
                        CompletableFuture<double[]> discounted = service.applyDiscountAsync(printedInitial);
                        CompletableFuture<double[]> withTax = service.applyTaxAsync(discounted);
                        CompletableFuture<Void> printedFinal = service.printFinalPricesAsync(withTax);
                        return service.logCompletionAsync(printedFinal);
                    });

            pipeline.join();

            double totalElapsedMs = (System.nanoTime() - totalStartNs) / 1_000_000.0;
            System.out.printf("%n[ПIДСУМОК] Загальний час роботи сценарiю: %.3f мс%n", totalElapsedMs);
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