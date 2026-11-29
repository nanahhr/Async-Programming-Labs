package Lab2;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;

// Потік кухаря: бере замовлення з монітора кухні, паралельно готує складники,
// об'єднує їх, сповіщає офіціанта та запускає фонове списання продуктів
public class Cook implements Runnable {
    private final String name;
    private final Semaphore stoveSemaphore;
    private final Kitchen kitchen;
    private final DishCatalog catalog;
    private final ExecutorService prepPool;
    private final ExecutorService notificationPool;

    // Передаємо кухарю потрібні сервіси та пули потоків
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
            // Працюємо, поки кухня відкрита або на моніторі ще залишились прийняті
            // замовлення
            while (kitchen.isOpen() || kitchen.hasOrders()) {
                String order = kitchen.getNextOrder();
                if (order == null) {
                    // Якщо замовлень поки немає - трохи чекаємо і пробуємо знову
                    Thread.sleep(200);
                    continue;
                }

                String threadName = Thread.currentThread().getName();
                System.out.printf("[ЗАМОВЛЕННЯ: %s] Кухар %s узяв страву: %s%n", threadName, name, order);

                DishCatalog.DishRecipe recipe = catalog.getRecipe(order);
                List<Future<String>> componentFutures = new ArrayList<>();

                // 1. Запускаємо кожен складник страви як окрему паралельну задачу (Callable ->
                // Future)
                for (int i = 0; i < recipe.components().size(); i++) {
                    String component = recipe.components().get(i);
                    boolean needsStove = (i == 0); // Перший компонент займає місце на плиті через семафор

                    Callable<String> componentTask = () -> {
                        if (needsStove) {
                            // Беремо дозвіл на плиту (якщо всі 4 місця зайняті - чекаємо)
                            stoveSemaphore.acquire();
                            try {
                                System.out.printf("  [ПЛИТА: %s] '%s' готується на плиті [ВІЛЬНО: %d/4]%n",
                                        component, order, stoveSemaphore.availablePermits());
                                Thread.sleep(1000);
                                return component + " (готово на плиті)";
                            } finally {
                                // Обов'язково звільняємо місце на плиті навіть у разі помилки/переривання
                                stoveSemaphore.release();
                            }
                        } else {
                            // Інші частини страви готуються паралельно без очікування плити
                            System.out.printf("  [ПАРАЛЕЛЬНО: %s] '%s' готується поза плитою%n",
                                    component, order);
                            Thread.sleep(700);
                            return component + " (готово)";
                        }
                    };

                    // Відправляємо задачу в пул приготування і зберігаємо Future
                    componentFutures.add(prepPool.submit(componentTask));
                }

                // 2. Чекаємо завершення всіх складників і збираємо їх у єдиний список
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
                    // Забираємо готовий результат складника
                    assembledParts.add(future.get());
                }

                if (failed) {
                    continue;
                }

                // 3. Об'єднуємо всі готові частини страви
                System.out.printf("[ШЕФ-КУХАР: %s] Кухар %s об'єднав компоненти для '%s': %s%n",
                        threadName, name, order, assembledParts);

                // 4. Асинхронно сповіщаємо офіціанта в окремому пулі, щоб не гальмувати кухаря
                notificationPool.submit(() -> System.out
                        .printf("  >> [СПОВІЩЕННЯ ОФІЦІАНТУ] Страва '%s' готова до видачі гостю!%n", order));

                // 5. Запускаємо списання інгредієнтів і підрахунок собівартості у фоні
                Future<Double> writeOffFuture = kitchen.scheduleWriteOffAsync(order);
                System.out.printf("  [СТАТУС СПИСАННЯ: %s] Задача обліку запущена (isDone=%s, isCancelled=%s)%n",
                        order, writeOffFuture.isDone(), writeOffFuture.isCancelled());
            }
        } catch (InterruptedException e) {
            // Відновлюємо статус переривання потоку та виводимо повідомлення
            Thread.currentThread().interrupt();
            System.err.printf("[ПЕРЕРВАНО] Потік кухаря %s перервано.%n", name);
        } catch (ExecutionException e) {
            // Помилка, яка виникла всередині однієї з асинхронних задач
            System.err.printf("[ПОМИЛКА ПРИГОТУВАННЯ] Кухар %s: %s%n", name, e.getCause().getMessage());
        } finally {
            // Повідомляємо про завершення роботи потоку кухаря після виходу з циклу
            System.out.printf("[ЗМІНА ЗАВЕРШЕНА] Кухар %s завершив роботу.%n", name);
        }
    }
}