package Lab5.Task1;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

// Точка входу для Завдання 1 (Варiант 8): демонструє allOf(), thenCompose() та anyOf()
public class Main {
    public static void main(String[] args) {
        System.out.println("=== ПР5. Варiант 8. Завдання 1: 4 паралельнi сервери та сума чисел ===\n");

        // Створюємо пул потокiв для асинхронних задач (щоб не перевантажувати загальний
        // пул)
        ExecutorService pool = Executors.newFixedThreadPool(4);
        ServerSumService service = new ServerSumService(pool);
        List<String> servers = List.of("Сервер-1", "Сервер-2", "Сервер-3", "Сервер-4");

        try {
            // 1. Демонстрацiя anyOf(): беремо першу швидку вiдповiдь серед паралельних
            // завдань
            CompletableFuture<String> fastestMessage = service.fetchFirstFastestMetricAsync(servers)
                    .thenApplyAsync(firstResult -> "Перша найшвидша вiдповiдь: " + firstResult, pool);

            // 2. Основне завдання (thenCompose + allOf): чекаємо 4 сервери та рахуємо суму
            CompletableFuture<List<Integer>> numbersFuture = service.fetchAllServersAfterSessionAsync(servers);
            CompletableFuture<Integer> sumFuture = service.calculateSumAsync(numbersFuture);

            // Виводимо результат anyOf(), як тiльки вiн з'явиться
            fastestMessage.thenAcceptAsync(msg -> System.out.println("\n[ANY_OF] " + msg), pool).join();

            // Дочiкуємося усiх 4 серверiв та обчисленої суми
            List<Integer> receivedNumbers = numbersFuture.join();
            int totalSum = sumFuture.join();

            // Асинхронний вивід результатiв та фiнальне повiдомлення через thenRunAsync()
            CompletableFuture.runAsync(() -> {
                System.out.println("[РЕЗУЛЬТАТ] Числа з 4 серверiв: " + receivedNumbers);
                System.out.println("[РЕЗУЛЬТАТ] Сума всiх отриманих чисел: " + totalSum);
            }, pool).thenRunAsync(() -> System.out.println("[ЗАВЕРШЕНО] Завдання 1 виконано."), pool).join();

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