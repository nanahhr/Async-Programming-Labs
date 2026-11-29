package Lab4.Task2;

import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;

// Сервiс для асинхронної генерацiї послiдовностi, обчислення середнього без min/max та детального асинхронного виводу промiжних i фiнальних даних
public class TrimmedMeanService {

    private static final int COUNT = 20;
    private static final int MIN_VALUE = 1;
    private static final int MAX_VALUE = 100;

    private final ExecutorService executor;

    // Незмінний об'єкт з проміжними підрахунками, щоб передавати деталі між кроками
    // ланцюжка
    public record CalculationSummary(
            long totalSum,
            int droppedMin,
            int droppedMax,
            long trimmedSum,
            int remainingCount,
            double trimmedMean) {
    }

    public TrimmedMeanService(ExecutorService executor) {
        this.executor = executor;
    }

    // 1. Асинхронне повiдомлення про старт роботи (runAsync)
    public CompletableFuture<Void> logStartAsync() {
        return CompletableFuture.runAsync(() -> System.out.printf(
                "[IНФО] Початок генерацiї послiдовностi з %d чисел у дiапазонi [%d; %d] у потоцi '%s'...%n",
                COUNT, MIN_VALUE, MAX_VALUE, Thread.currentThread().getName()), executor);
    }

    // 2. Асинхронна генерацiя 20 випадкових чисел у [1; 100] (supplyAsync)
    public CompletableFuture<int[]> generateSequenceAsync() {
        return CompletableFuture.supplyAsync(() -> {
            Random random = new Random();
            int[] values = new int[COUNT];
            for (int i = 0; i < COUNT; i++) {
                values[i] = random.nextInt(MAX_VALUE - MIN_VALUE + 1) + MIN_VALUE;
            }
            return values;
        }, executor);
    }

    // 3. Асинхронний вивiд початкової послiдовностi та короткої статичної довiдки
    // (thenApplyAsync)
    public CompletableFuture<int[]> printSequenceAsync(CompletableFuture<int[]> sequenceFuture) {
        return sequenceFuture.thenApplyAsync(values -> {
            System.out.println("[ПОЧАТКОВI ДАНI] Згенерована послiдовнiсть (20 елементiв): " + Arrays.toString(values));
            System.out.printf(
                    "[IНФО] Кiлькiсть елементiв для аналiзу: %d. Пiсля вiдкидання одного min та одного max залишиться %d елементiв.%n",
                    values.length, Math.max(0, values.length - 2));
            return values;
        }, executor);
    }

    // 4. Асинхронне обчислення середнього арифметичного без одного min та одного
    // max (thenApplyAsync)
    public CompletableFuture<CalculationSummary> calculateTrimmedMeanAsync(CompletableFuture<int[]> sequenceFuture) {
        return sequenceFuture.thenApplyAsync(values -> {
            if (values.length <= 2) {
                return new CalculationSummary(0L, 0, 0, 0L, 0, 0.0);
            }

            long totalSum = 0;
            int min = values[0];
            int max = values[0];

            // Знаходимо загальну суму та крайні значення масиву
            for (int v : values) {
                totalSum += v;
                if (v < min) {
                    min = v;
                }
                if (v > max) {
                    max = v;
                }
            }

            // Віднімаємо рівно одне мінімальне та одне максимальне значення
            long trimmedSum = totalSum - (long) min - (long) max;
            int remainingCount = values.length - 2;
            double mean = (double) trimmedSum / remainingCount;

            return new CalculationSummary(totalSum, min, max, trimmedSum, remainingCount, mean);
        }, executor);
    }

    // 5. Асинхронний вивiд деталей обчислень i фiнального результату
    // (thenAcceptAsync)
    public CompletableFuture<Void> printResultAsync(CompletableFuture<CalculationSummary> summaryFuture) {
        return summaryFuture.thenAcceptAsync(summary -> {
            System.out.printf("[ДЕТАЛI ОБЧИСЛЕНЬ] Загальна сума 20 чисел: %d | Вiдкинуто min = %d, max = %d%n",
                    summary.totalSum(), summary.droppedMin(), summary.droppedMax());
            System.out.printf("[ДЕТАЛI ОБЧИСЛЕНЬ] Сума %d елементiв пiсля вiдкидання: %d%n",
                    summary.remainingCount(), summary.trimmedSum());
            System.out.printf("[РЕЗУЛЬТАТ] Середнє арифметичне без одного min та одного max: %.2f%n",
                    summary.trimmedMean());
        }, executor);
    }

    // 6. Асинхронне повiдомлення про завершення ланцюжка операцiй (thenRunAsync)
    public CompletableFuture<Void> logEndAsync(CompletableFuture<Void> resultFuture) {
        return resultFuture.thenRunAsync(
                () -> System.out.println("[IНФО] Усi асинхроннi операцiї обчислення успiшно завершено."), executor);
    }
}