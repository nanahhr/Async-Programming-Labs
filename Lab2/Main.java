package Lab2;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

public class Main {
    public static void main(String[] args) {
        System.out.println("==================================================================");
        System.out.println("          АСИНХРОННА ОБРОБКА ЗАМОВЛЕНЬ НА КУХНI          ");
        System.out.println("==================================================================\n");

        // Семафор плити (максимум 4 одночасні процеси на плиті, чесна черга)
        Semaphore stoveSemaphore = new Semaphore(4, true);
        DishCatalog catalog = new DishCatalog();

        // Окремі пули потоків для перевірки складів, приготування складників, сповіщень
        // та обліку
        ExecutorService checkPool = Executors.newFixedThreadPool(3);
        ExecutorService prepPool = Executors.newFixedThreadPool(6);
        ExecutorService notificationPool = Executors.newCachedThreadPool();
        ExecutorService accountingPool = Executors.newFixedThreadPool(2);

        Kitchen kitchen = new Kitchen(catalog, checkPool, accountingPool);

        // Демонстрація Future.cancel(), isCancelled() та isDone()
        Future<String> demoCancelledTask = prepPool.submit(() -> {
            Thread.sleep(2000);
            return "Скасована пiдготовка";
        });
        demoCancelledTask.cancel(true);
        System.out.printf("[ТЕСТ FUTURE] isCancelled=%s, isDone=%s%n%n",
                demoCancelledTask.isCancelled(), demoCancelledTask.isDone());

        // Початкові замовлення (включно зі стравою, для якої не вистачає інгредієнтів)
        kitchen.submitOrderAsync("Бургер Шефа");
        kitchen.submitOrderAsync("Стейк з лосося");
        kitchen.submitOrderAsync("Пiца Маргарита");
        kitchen.submitOrderAsync("Трюфельний стейк");

        // Окремі потоки кухарів (Runnable + Thread)
        Thread cook1 = new Thread(new Cook("Катерина", stoveSemaphore, kitchen, catalog, prepPool, notificationPool),
                "Cook-1");
        Thread cook2 = new Thread(new Cook("Олег", stoveSemaphore, kitchen, catalog, prepPool, notificationPool),
                "Cook-2");

        cook1.start();
        cook2.start();

        try {
            Thread.sleep(1500);
            System.out.println("\n--- Додаткове замовлення пiд час роботи ---");
            kitchen.submitOrderAsync("Бургер Шефа");

            Thread.sleep(2000);
            kitchen.closeKitchen();
            kitchen.submitOrderAsync("Пiца Маргарита"); // Має бути відхилено через закриту кухню

            cook1.join();
            cook2.join();

            // Демонстрація отримання результату з Future від фонового списання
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
            shutdownExecutor(checkPool);
            shutdownExecutor(prepPool);
            shutdownExecutor(notificationPool);
            shutdownExecutor(accountingPool);
        }

        catalog.printAccountingSummary();
        System.out.println("\n==================================================================");
        System.out.println("               СИМУЛЯЦiЮ УСПiШНО ЗАВЕРШЕНО                 ");
        System.out.println("==================================================================");
    }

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