package Lab5.Task1;

import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadLocalRandom;

// Сервiс для паралельних запитiв до 4 серверiв та обчислення суми їхнiх вiдповiдей
public class ServerSumService {

    private final ExecutorService executor;

    public ServerSumService(ExecutorService executor) {
        this.executor = executor;
    }

    // Асинхронний запит до одного сервера: повертає випадкове число iз захистом вiд
    // помилок
    public CompletableFuture<Integer> fetchNumberFromServerAsync(String serverName, int min, int max) {
        return CompletableFuture.supplyAsync(() -> {
            Random random = ThreadLocalRandom.current();
            int delayMs = random.nextInt(250) + 100; // Iмiтуємо рiзну затримку мережевої вiдповiдi
            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Запит до " + serverName + " перервано", e);
            }
            int value = random.nextInt(max - min + 1) + min;
            System.out.printf("  [%s] Вiдповiдь за %d мс: число = %d (потiк: %s)%n",
                    serverName, delayMs, value, Thread.currentThread().getName());
            return value;
        }, executor).handle((val, ex) -> {
            // Якщо пiд час запиту виник виняток — повертаємо безпечне резервне значення 0
            if (ex != null) {
                System.err.printf("  [%s] Помилка запиту (%s), використано резерв 0%n",
                        serverName, ex.getMessage());
                return 0;
            }
            return val;
        });
    }

    // Використовуємо thenCompose(): спочатку асинхронно отримуємо ID сесiї, а потiм
    // за ним
    // запускаємо 4 паралельнi запити до серверiв (бо наступний крок сам повертає
    // CompletableFuture)
    public CompletableFuture<List<Integer>> fetchAllServersAfterSessionAsync(List<String> serverNames) {
        return CompletableFuture.supplyAsync(() -> {
            System.out.println("[КРОК 1] Отримуємо ID сесiї для паралельного опитування серверiв...");
            return "SRV-SESSION-8";
        }, executor).thenCompose(sessionId -> {
            System.out.printf("[КРОК 2] Сесiю %s активовано. Запускаємо 4 паралельнi запити...%n", sessionId);

            // Створюємо 4 паралельнi асинхроннi завдання (по одному на кожен сервер)
            List<CompletableFuture<Integer>> serverTasks = serverNames.stream()
                    .map(name -> fetchNumberFromServerAsync(name, 10, 100))
                    .toList();

            // Використовуємо allOf(): нам потрiбно дочекатися завершення УСIХ 4 серверiв
            // перед пiдрахунком суми
            CompletableFuture<Void> allServersDone = CompletableFuture.allOf(
                    serverTasks.toArray(new CompletableFuture[0]));

            // Пiсля завершення усiх завдань забираємо кожне число через join() (воно вже
            // готове)
            return allServersDone.thenApplyAsync(ignored -> serverTasks.stream()
                    .map(CompletableFuture::join)
                    .toList(), executor);
        });
    }

    // Використовуємо anyOf(): повертає результат першого паралельного завдання, яке
    // вiдповiло найшвидше
    public CompletableFuture<Object> fetchFirstFastestMetricAsync(List<String> serverNames) {
        List<CompletableFuture<Integer>> pingTasks = serverNames.stream()
                .map(name -> fetchNumberFromServerAsync(name + "-Пiнг", 1, 50))
                .toList();
        return CompletableFuture.anyOf(pingTasks.toArray(new CompletableFuture[0]));
    }

    // Асинхронно обчислює суму всiх чисел, отриманих вiд 4 серверiв
    public CompletableFuture<Integer> calculateSumAsync(CompletableFuture<List<Integer>> numbersFuture) {
        return numbersFuture.thenApplyAsync(numbers -> {
            int sum = 0;
            for (int number : numbers) {
                sum += number;
            }
            return sum;
        }, executor);
    }
}