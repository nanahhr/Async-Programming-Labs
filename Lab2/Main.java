package Lab2;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

// Головний клас запуску симуляції кухні: створює спільні ресурси, пули потоків,
// кухарів, моделює робочу зміну, закриття кухні та коректне завершення потоків
public class Main {
    public static void main(String[] args) {
        System.out.println("==================================================================");
        System.out.println("          АСИНХРОННА ОБРОБКА ЗАМОВЛЕНЬ НА КУХНI          ");
        System.out.println("==================================================================\n");

        // Семафор плити: одночасно можуть готуватися максимум 4 компоненти, черга чесна
        // (FIFO)
        Semaphore stoveSemaphore = new Semaphore(4, true);
        // Каталог страв, рецептів і складських залишків
        DishCatalog catalog = new DishCatalog();

        // Окремі пули потоків під кожен тип асинхронних задач, щоб вони не блокували
        // одна одну:
        ExecutorService checkPool = Executors.newFixedThreadPool(3); // перевірка складів
        ExecutorService prepPool = Executors.newFixedThreadPool(6); // приготування складників страв
        ExecutorService notificationPool = Executors.newCachedThreadPool(); // швидкі сповіщення офіціанту
        ExecutorService accountingPool = Executors.newFixedThreadPool(2); // фонове списання та облік

        // Створюємо об'єкт кухні, передаючи каталог і пули для перевірок та обліку
        Kitchen kitchen = new Kitchen(catalog, checkPool, accountingPool);

        // Демонстрація роботи методів Future: скасування задачі (cancel), isCancelled()
        // та isDone()
        Future<String> demoCancelledTask = prepPool.submit(() -> {
            Thread.sleep(2000);
            return "Скасована пiдготовка";
        });
        demoCancelledTask.cancel(true); // Примусово скасовуємо задачу до завершення
        System.out.printf("[ТЕСТ FUTURE] isCancelled=%s, isDone=%s%n%n",
                demoCancelledTask.isCancelled(), demoCancelledTask.isDone());

        // Початкові замовлення клієнтів (останнє - з відсутнім продуктом, щоб показати
        // відмову)
        kitchen.submitOrderAsync("Бургер Шефа");
        kitchen.submitOrderAsync("Стейк з лосося");
        kitchen.submitOrderAsync("Пiца Маргарита");
        kitchen.submitOrderAsync("Трюфельний стейк");

        // Створюємо два окремі потоки-кухарі (Runnable + Thread)
        Thread cook1 = new Thread(new Cook("Катерина", stoveSemaphore, kitchen, catalog, prepPool, notificationPool),
                "Cook-1");
        Thread cook2 = new Thread(new Cook("Олег", stoveSemaphore, kitchen, catalog, prepPool, notificationPool),
                "Cook-2");

        // Запускаємо роботу кухарів
        cook1.start();
        cook2.start();

        try {
            // Імітуємо роботу кухні та надходження нового замовлення під час зміни
            Thread.sleep(1500);
            System.out.println("\n--- Додаткове замовлення пiд час роботи ---");
            kitchen.submitOrderAsync("Бургер Шефа");

            // Через 2 секунди зачиняємо кухню і пробуємо подати замовлення після закриття
            Thread.sleep(2000);
            kitchen.closeKitchen();
            kitchen.submitOrderAsync("Пiца Маргарита"); // Має бути відхилено, бо кухня закрита

            // Чекаємо, доки обидва кухарі дороблять уже прийняті страви та завершать зміну
            cook1.join();
            cook2.join();

            // Демонстрація перевірки завершення фінальної задачі в пулі обліку через Future
            Future<Double> finalAccountingFuture = accountingPool.submit(() -> {
                Thread.sleep(150);
                return 0.0;
            });
            while (!finalAccountingFuture.isDone()) {
                Thread.sleep(20);
            }
            System.out.printf(
                    "%n[ПЕРЕВIРКА FUTURE] Фiнальна задача облiку завершена: isDone=%s, isCancelled=%s, val=%.2f%n",
                    finalAccountingFuture.isDone(), finalAccountingFuture.isCancelled(), finalAccountingFuture.get());

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException e) {
            System.err.println("Помилка виконання Future: " + e.getCause().getMessage());
        } finally {
            // Обов'язково закриваємо всі пули потоків, щоб програма коректно завершилась
            shutdownExecutor(checkPool);
            shutdownExecutor(prepPool);
            shutdownExecutor(notificationPool);
            shutdownExecutor(accountingPool);
        }

        // Виводимо підсумковий звіт про списані продукти та загальну собівартість
        catalog.printAccountingSummary();
        System.out.println("\n==================================================================");
        System.out.println("               СИМУЛЯЦiЮ УСПiШНО ЗАВЕРШЕНО                 ");
        System.out.println("==================================================================");
    }

    // Допоміжний метод для коректного завершення роботи ExecutorService:
    // спочатку чекає завершення поточних задач (shutdown), а якщо не встигли за 5
    // сек — зупиняє примусово
    private static void shutdownExecutor(ExecutorService pool) {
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