package Lab2;

import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

public class Kitchen {
    private final Queue<String> monitorQueue = new ConcurrentLinkedQueue<>();
    private final AtomicBoolean isOpen = new AtomicBoolean(true);
    private final DishCatalog catalog;
    private final ExecutorService checkPool;
    private final ExecutorService accountingPool;

    public Kitchen(DishCatalog catalog, ExecutorService checkPool, ExecutorService accountingPool) {
        this.catalog = catalog;
        this.checkPool = checkPool;
        this.accountingPool = accountingPool;
    }

    // Пункт 1: Два паралельні завдання (холодильник гарячого цеху + центральний
    // склад)
    public void submitOrderAsync(String order) {
        if (!isOpen.get()) {
            System.out.println("  x ВIДХИЛЕНО (кухня закрита): " + order);
            return;
        }

        DishCatalog.DishRecipe recipe = catalog.getRecipe(order);

        Callable<Boolean> fridgeCheck = () -> {
            Thread.sleep(250);
            return catalog.checkHotFridge(recipe);
        };

        Callable<Boolean> warehouseCheck = () -> {
            Thread.sleep(350);
            return catalog.checkCentralWarehouse(recipe);
        };

        Future<Boolean> fridgeFuture = checkPool.submit(fridgeCheck);
        Future<Boolean> warehouseFuture = checkPool.submit(warehouseCheck);

        // Очікуємо завершення обох паралельних перевірок та перевіряємо isDone()
        // /isCancelled()
        try {
            while (!fridgeFuture.isDone() || !warehouseFuture.isDone()) {
                Thread.sleep(50);
            }

            boolean okFridge = !fridgeFuture.isCancelled() && fridgeFuture.get();
            boolean okWarehouse = !warehouseFuture.isCancelled() && warehouseFuture.get();

            System.out.printf("  [ПЕРЕВIРКА ПРОДУКТIВ: %s] Холодильник(done=%s, cancelled=%s): %s | " +
                    "Склад(done=%s, cancelled=%s): %s%n",
                    order,
                    fridgeFuture.isDone(), fridgeFuture.isCancelled(), okFridge ? "OK" : "НЕМАЄ",
                    warehouseFuture.isDone(), warehouseFuture.isCancelled(), okWarehouse ? "OK" : "НЕМАЄ");

            if (!isOpen.get()) {
                System.out.println("  x ВIДХИЛЕНО (кухня закрилася пiд час перевiрки): " + order);
                return;
            }

            if (okFridge && okWarehouse) {
                monitorQueue.add(order);
                System.out.println("  + На монiтор кухнi передано замовлення: " + order);
            } else {
                System.out.println("  ! ВIДМОВА В ПРИГОТУВАННI (недостатньо iнгредiєнтiв): " + order);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fridgeFuture.cancel(true);
            warehouseFuture.cancel(true);
        } catch (ExecutionException e) {
            System.err
                    .println("  ! Помилка пiд час перевiрки складiв для '" + order + "': " + e.getCause().getMessage());
        }
    }

    // Пункт 3: Фонове списання продуктів та перерахунок собівартості без затримки
    // видачі страви
    public Future<Double> scheduleWriteOffAsync(String dishName) {
        DishCatalog.DishRecipe recipe = catalog.getRecipe(dishName);
        Callable<Double> writeOffTask = () -> {
            Thread.sleep(300);
            catalog.writeOffIngredients(recipe);
            double cost = recipe.ingredients().stream()
                    .mapToDouble(DishCatalog.IngredientUsage::totalCost)
                    .sum();
            System.out.printf(
                    "  [ОБЛIК/ФОН] Списано iнгредiєнти за техкартою для '%s'. Собiвартiсть порцiї: %.2f грн%n",
                    dishName, cost);
            return cost;
        };
        return accountingPool.submit(writeOffTask);
    }

    public String getNextOrder() {
        return monitorQueue.poll();
    }

    public boolean hasOrders() {
        return !monitorQueue.isEmpty();
    }

    public boolean isOpen() {
        return isOpen.get();
    }

    public void closeKitchen() {
        isOpen.set(false);
        System.out.println("\n------------------------------------------------------------------");
        System.out.println("   ПОДIЯ: КУХНЯ ЗАЧИНЕНА. Новi замовлення бiльше не приймаються.");
        System.out.println("------------------------------------------------------------------\n");
    }
}