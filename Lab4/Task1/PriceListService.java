package Lab4.Task1;

import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;

// Сервіс з бізнес-логікою генерації цін, застосування знижки, нарахування податку та асинхронного виводу
public class PriceListService {

    private static final int ITEM_COUNT = 10;
    private static final int MIN_PRICE = 100;
    private static final int MAX_PRICE = 1000;
    private static final double DISCOUNT_MULTIPLIER = 0.90; // Знижка 10% -> залишається 90%
    private static final double TAX_MULTIPLIER = 1.20; // Податок 20% -> множимо на 1.20

    private final ExecutorService executor;

    public PriceListService(ExecutorService executor) {
        this.executor = executor;
    }

    // Асинхронно фіксує старт формування прайс-листа (runAsync)
    public CompletableFuture<Void> logInitializationAsync() {
        long startNs = System.nanoTime();
        return CompletableFuture.runAsync(() -> {
            System.out.printf("[СТАРТ] Iнiцiалiзацiя розрахунку прайс-листа у потоцi '%s'%n",
                    Thread.currentThread().getName());
        }, executor).thenRunAsync(() -> {
            double elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0;
            System.out.printf("[ЧАС] Задача iнiцiалiзацiї виконана за %.3f мс%n%n", elapsedMs);
        }, executor);
    }

    // Асинхронно генерує масив із 10 цілих цін у діапазоні [100; 1000]
    // (supplyAsync)
    public CompletableFuture<int[]> generatePricesAsync() {
        long startNs = System.nanoTime();
        return CompletableFuture.supplyAsync(() -> {
            Random random = new Random();
            int[] prices = new int[ITEM_COUNT];
            for (int i = 0; i < ITEM_COUNT; i++) {
                prices[i] = random.nextInt(MAX_PRICE - MIN_PRICE + 1) + MIN_PRICE;
            }
            return prices;
        }, executor).thenApplyAsync(prices -> {
            double elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0;
            System.out.printf("[ЧАС] Задача генерацiї початкових цiн виконана за %.3f мс%n", elapsedMs);
            return prices;
        }, executor);
    }

    // Асинхронно виводить початковий масив цін на екран (thenAcceptAsync)
    public CompletableFuture<int[]> printInitialPricesAsync(CompletableFuture<int[]> pricesFuture) {
        return pricesFuture.thenApplyAsync(prices -> {
            long startNs = System.nanoTime();
            CompletableFuture
                    .runAsync(() -> System.out.println("Початковi цiни товарiв: " + Arrays.toString(prices)), executor)
                    .join();
            double elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0;
            System.out.printf("[ЧАС] Асинхронний вивiд початкових цiн виконано за %.3f мс%n", elapsedMs);
            return prices;
        }, executor);
    }

    // Асинхронно застосовує знижку 10% та перетворює масив у double[]
    // (thenApplyAsync)
    public CompletableFuture<double[]> applyDiscountAsync(CompletableFuture<int[]> pricesFuture) {
        return pricesFuture.thenApplyAsync(prices -> {
            long startNs = System.nanoTime();
            double[] discounted = new double[prices.length];
            for (int i = 0; i < prices.length; i++) {
                discounted[i] = prices[i] * DISCOUNT_MULTIPLIER;
            }
            double elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0;
            System.out.printf("[ЧАС] Задача застосування знижки 10%% виконана за %.3f мс%n", elapsedMs);
            return discounted;
        }, executor);
    }

    // Наступним thenApplyAsync() додає 20% податку до цін зі знижкою
    public CompletableFuture<double[]> applyTaxAsync(CompletableFuture<double[]> discountedFuture) {
        return discountedFuture.thenApplyAsync(discounted -> {
            long startNs = System.nanoTime();
            double[] finalPrices = new double[discounted.length];
            for (int i = 0; i < discounted.length; i++) {
                finalPrices[i] = discounted[i] * TAX_MULTIPLIER;
            }
            double elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0;
            System.out.printf("[ЧАС] Задача нарахування податку 20%% виконана за %.3f мс%n", elapsedMs);
            return finalPrices;
        }, executor);
    }

    // Асинхронно виводить фінальні ціни з текстом "Ціни до сплати: ...""
    // (thenAcceptAsync)
    public CompletableFuture<Void> printFinalPricesAsync(CompletableFuture<double[]> finalPricesFuture) {
        return finalPricesFuture.thenAcceptAsync(finalPrices -> {
            long startNs = System.nanoTime();
            String formatted = Arrays.stream(finalPrices)
                    .mapToObj(p -> String.format("%.2f", p))
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("");
            System.out.println("Цiни до сплати: [" + formatted + "]");
            double elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0;
            System.out.printf("[ЧАС] Асинхронний вивiд фiнальних цiн виконано за %.3f мс%n", elapsedMs);
        }, executor);
    }

    // Фіксує завершення формування прайсу після виводу фінальних цін (thenRunAsync)
    public CompletableFuture<Void> logCompletionAsync(CompletableFuture<Void> printFinalFuture) {
        long startNs = System.nanoTime();
        return printFinalFuture.thenRunAsync(() -> {
            System.out.println("[ЗАВЕРШЕНО] Формування прайс-листа успiшно завершено.");
            double elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0;
            System.out.printf("[ЧАС] Задача фiксацiї завершення виконана за %.3f мс%n", elapsedMs);
        }, executor);
    }
}