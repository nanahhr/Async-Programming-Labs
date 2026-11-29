package Lab2;

import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

// Керує чергою замовлень на моніторі кухні, станом відкриття/закриття,
// паралельною перевіркою продуктів та фоновим списанням інгредієнтів
public class Kitchen {
    // Потокобезпечна черга замовлень, які пройшли перевірку складів і чекають
    // кухарів
    private final Queue<String> monitorQueue = new ConcurrentLinkedQueue<>();
    // Потокобезпечний прапорець: чи відкрита кухня для нових замовлень
    private final AtomicBoolean isOpen = new AtomicBoolean(true);
    private final DishCatalog catalog;
    private final ExecutorService checkPool;
    private final ExecutorService accountingPool;

    // Підключаємо каталог рецептів та пули потоків для перевірок і бухгалтерського
    // обліку
    public Kitchen(DishCatalog catalog, ExecutorService checkPool, ExecutorService accountingPool) {
        this.catalog = catalog;
        this.checkPool = checkPool;
        this.accountingPool = accountingPool;
    }

    // Приймає замовлення і паралельно перевіряє наявність продуктів у холодильнику
    // та на складі
    public void submitOrderAsync(String order) {
        // Якщо кухня вже закрита - одразу відхиляємо замовлення
        if (!isOpen.get()) {
            System.out.println("  x ВІДХИЛЕНО (кухня закрита): " + order);
            return;
        }

        DishCatalog.DishRecipe recipe = catalog.getRecipe(order);

        // 1. Задача перевірки холодильника гарячого цеху
        Callable<Boolean> fridgeCheck = () -> {
            Thread.sleep(250);
            return catalog.checkHotFridge(recipe);
        };

        // 2. Задача перевірки центрального складу
        Callable<Boolean> warehouseCheck = () -> {
            Thread.sleep(350);
            return catalog.checkCentralWarehouse(recipe);
        };

        // Запускаємо обидві перевірки одночасно у checkPool
        Future<Boolean> fridgeFuture = checkPool.submit(fridgeCheck);
        Future<Boolean> warehouseFuture = checkPool.submit(warehouseCheck);

        try {
            // Отримуємо результати обох перевірок і перевіряємо статус Future
            boolean okFridge = !fridgeFuture.isCancelled() && fridgeFuture.get();
            boolean okWarehouse = !warehouseFuture.isCancelled() && warehouseFuture.get();

            System.out.printf("  [ПЕРЕВІРКА ПРОДУКТІВ: %s] Холодильник(done=%s, cancelled=%s): %s | " +
                    "Склад(done=%s, cancelled=%s): %s%n",
                    order,
                    fridgeFuture.isDone(), fridgeFuture.isCancelled(), okFridge ? "OK" : "НЕМАЄ",
                    warehouseFuture.isDone(), warehouseFuture.isCancelled(), okWarehouse ? "OK" : "НЕМАЄ");

            // Повторно перевіряємо, чи кухня не закрилась, поки тривала перевірка
            if (!isOpen.get()) {
                System.out.println("  x ВІДХИЛЕНО (кухня закрилася під час перевірки): " + order);
                return;
            }

            // Передаємо страву на монітор лише якщо продуктів вистачає в обох місцях
            if (okFridge && okWarehouse) {
                monitorQueue.add(order);
                System.out.println("  + На монітор кухні передано замовлення: " + order);
            } else {
                System.out.println("  ! ВІДМОВА В ПРИГОТУВАННІ (недостатньо інгредієнтів): " + order);
            }
        } catch (InterruptedException e) {
            // Якщо потік перервали — відновлюємо прапорець і скасовуємо обидві задачі
            // перевірки
            Thread.currentThread().interrupt();
            fridgeFuture.cancel(true);
            warehouseFuture.cancel(true);
        } catch (ExecutionException e) {
            System.err
                    .println("  ! Помилка під час перевірки складів для '" + order + "': " + e.getCause().getMessage());
        }
    }

    // Запускає списання продуктів і розрахунок собівартості у фоновому пулі, щоб не
    // затримувати видачу
    public Future<Double> scheduleWriteOffAsync(String dishName) {
        DishCatalog.DishRecipe recipe = catalog.getRecipe(dishName);
        Callable<Double> writeOffTask = () -> {
            Thread.sleep(300);
            catalog.writeOffIngredients(recipe);
            double cost = recipe.ingredients().stream()
                    .mapToDouble(DishCatalog.IngredientUsage::totalCost)
                    .sum();
            System.out.printf(
                    "  [ОБЛІК/ФОН] Списано інгредієнти за техкартою для '%s'. Собівартість порції: %.2f грн%n",
                    dishName, cost);
            return cost;
        };
        return accountingPool.submit(writeOffTask);
    }

    // Забирає наступне замовлення з черги монітора (або повертає null, якщо черга
    // порожня)
    public String getNextOrder() {
        return monitorQueue.poll();
    }

    // Перевіряє, чи на моніторі кухні ще є замовлення для приготування
    public boolean hasOrders() {
        return !monitorQueue.isEmpty();
    }

    // Повертає поточний стан кухні (відкрита чи закрита)
    public boolean isOpen() {
        return isOpen.get();
    }

    // Закриває кухню: нові замовлення більше не приймаються
    public void closeKitchen() {
        isOpen.set(false);
        System.out.println("\n------------------------------------------------------------------");
        System.out.println("   ПОДІЯ: КУХНЯ ЗАЧИНЕНА. Нові замовлення більше не приймаються.");
        System.out.println("------------------------------------------------------------------\n");
    }
}