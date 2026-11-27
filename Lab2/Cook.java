package Lab2;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;

public class Cook implements Runnable {
    private final String name;
    private final Semaphore stoveSemaphore;
    private final Kitchen kitchen;
    private final DishCatalog catalog;
    private final ExecutorService prepPool;
    private final ExecutorService notificationPool;

    public Cook(String name,
            Semaphore stoveSemaphore,
            Kitchen kitchen,
            DishCatalog catalog,
            ExecutorService prepPool,
            ExecutorService notificationPool) {
        this.name = name;
        this.stoveSemaphore = stoveSemaphore;
        this.kitchen = kitchen;
        this.catalog = catalog;
        this.prepPool = prepPool;
        this.notificationPool = notificationPool;
    }

    @Override
    public void run() {
        try {
            // Допрацьовуємо замовлення з монітора навіть після закриття кухні, якщо вони
            // вже прийняті
            while (kitchen.isOpen() || kitchen.hasOrders()) {
                String order = kitchen.getNextOrder();
                if (order == null) {
                    Thread.sleep(200);
                    continue;
                }

                String threadName = Thread.currentThread().getName();
                System.out.printf("[ЗАМОВЛЕННЯ: %s] Кухар %s узяв страву: %s%n", threadName, name, order);

                DishCatalog.DishRecipe recipe = catalog.getRecipe(order);
                List<Future<String>> componentFutures = new ArrayList<>();

                // Пункт 2: Паралельне приготування складників страви через Callable + Future
                for (int i = 0; i < recipe.components().size(); i++) {
                    String component = recipe.components().get(i);
                    boolean needsStove = (i == 0); // Перший складник (наприклад, котлета) займає семафор плити

                    Callable<String> componentTask = () -> {
                        if (needsStove) {
                            stoveSemaphore.acquire();
                            try {
                                System.out.printf("  [ПЛИТА: %s] '%s' готується на плитi [ВIЛЬНО: %d/4]%n",
                                        component, order, stoveSemaphore.availablePermits());
                                Thread.sleep(1000);
                                return component + " (готово на плитi)";
                            } finally {
                                stoveSemaphore.release();
                            }
                        } else {
                            // Су-шеф / інший потік паралельно готує інші складники (булку, соус)
                            System.out.printf("  [ПАРАЛЕЛЬНО: %s] '%s' готується поза плитою%n",
                                    component, order);
                            Thread.sleep(700);
                            return component + " (готово)";
                        }
                    };

                    componentFutures.add(prepPool.submit(componentTask));
                }

                // Збираємо готові складники через Future та перевіряємо isDone() /isCancelled()
                List<String> assembledParts = new ArrayList<>();
                boolean failed = false;

                for (Future<String> future : componentFutures) {
                    while (!future.isDone() && !future.isCancelled()) {
                        Thread.sleep(50);
                    }
                    if (future.isCancelled()) {
                        failed = true;
                        System.out.printf("  ! Компонент для '%s' було скасовано (isCancelled=true)%n", order);
                        break;
                    }
                    assembledParts.add(future.get());
                }

                if (failed) {
                    continue;
                }

                // Об'єднання готових компонентів шеф-кухарем
                System.out.printf("[ШЕФ-КУХАР: %s] Кухар %s об'єднав компоненти для '%s': %s%n",
                        threadName, name, order, assembledParts);

                // Асинхронне сповіщення офіціанту про готовність страви
                notificationPool.submit(() -> System.out
                        .printf("  >> [СПОВIЩЕННЯ ОФIЦIАНТУ] Страва '%s' готова до видачi гостю!%n", order));

                // Фонове списання продуктів та перерахунок собівартості
                Future<Double> writeOffFuture = kitchen.scheduleWriteOffAsync(order);
                System.out.printf("  [СТАТУС СПИСАННЯ: %s] Задача облiку запущена (isDone=%s, isCancelled=%s)%n",
                        order, writeOffFuture.isDone(), writeOffFuture.isCancelled());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.printf("[ПЕРЕРВАНО] Потiк кухаря %s перервано.%n", name);
        } catch (ExecutionException e) {
            System.err.printf("[ПОМИЛКА ПРИГОТУВАННЯ] Кухар %s: %s%n", name, e.getCause().getMessage());
        } finally {
            System.out.printf("[ЗМIНА ЗАВЕРШЕНА] Кухар %s завершив роботу.%n", name);
        }
    }
}