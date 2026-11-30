package Lab5.Task2;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

// Точка входу для Завдання 2: формує рядок прогнозу погоди через thenCombineAsync()
public class Main {
    public static void main(String[] args) {
        System.out.println("=== ПР5. Варiант 8. Завдання 2: Рядок прогнозу погоди (thenCombine) ===\n");

        ExecutorService pool = Executors.newFixedThreadPool(4);
        WeatherForecastService service = new WeatherForecastService(pool);

        try {
            // Запускаємо ланцюжок: старт (runAsync) -> складання прогнозу (thenCompose)
            // -> асинхронний вивід рядка прогнозу (thenAcceptAsync) -> пiдсумок
            // (thenRunAsync)
            CompletableFuture<Void> pipeline = CompletableFuture
                    .runAsync(() -> System.out.println("[СТАРТ] Паралельно зчитуємо температуру та вологiсть..."), pool)
                    .thenCompose(ignored -> service.buildWeatherForecastAsync("Киiв"))
                    .thenAcceptAsync(forecastLine -> System.out.println("\n[ПРОГНОЗ ПОГОДИ] " + forecastLine), pool)
                    .thenRunAsync(() -> System.out.println("[ЗАВЕРШЕНО] Рядок прогнозу сформовано."), pool);

            pipeline.join();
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