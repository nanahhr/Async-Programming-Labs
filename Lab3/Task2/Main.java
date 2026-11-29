package Lab3.Task2;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Scanner;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

// Точка входу для Завдання 2: зчитує шлях до директорії, перевіряє його,
// запускає пошук порожніх текстових файлів через ExecutorService + Future та виводить результат
public class Main {
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        System.out.println("=== ПР3. Завдання 2: Пошук порожнiх текстових файлiв (.txt, .md, .csv, .log) ===");

        // Запитуємо шлях до каталогу, поки користувач не введе коректну існуючу
        // директорію
        Path targetDir = null;
        while (targetDir == null) {
            System.out.print("Введiть шлях до директорiї для перевiрки: ");
            String input = scanner.nextLine().trim();
            if (input.isEmpty()) {
                System.out.println("Помилка: шлях не може бути порожнiм.");
                continue;
            }
            Path candidate = Path.of(input);
            if (!Files.exists(candidate) || !Files.isDirectory(candidate)) {
                System.out.println("Помилка: вказана директорiя не iснує або не є каталогом.");
                continue;
            }
            targetDir = candidate; // Шлях валідний — зберігаємо і виходимо з циклу
        }

        // Створюємо однопотоковий ExecutorService для керуючого виклику задачі
        // сканування
        ExecutorService supervisorPool = Executors.newSingleThreadExecutor();
        try {
            final Path dirToScan = targetDir;
            long startNs = System.nanoTime(); // Фіксуємо час початку сканування

            // Відправляємо задачу у пул і отримуємо Future для очікування результату
            Future<Long> futureCount = supervisorPool
                    .submit(() -> EmptyTextFileScannerTask.countEmptyTextFiles(dirToScan));
            long emptyFilesCount = futureCount.get(); // Чекаємо завершення сканування та забираємо кількість файлів

            long elapsedMs = (System.nanoTime() - startNs) / 1_000_000; // Переводимо тривалість у мілісекунди

            System.out.printf("Кiлькiсть повнiстю порожнiх (0 байт) текстових файлiв (.txt, .md, .csv, .log): %d%n",
                    emptyFilesCount);
            System.out.printf("Час виконання: %d мс%n", elapsedMs);
        } catch (Exception e) {
            // Виводимо повідомлення про помилку, якщо сканування або очікування Future
            // завершилось збоєм
            System.err.println("Помилка сканування директорiї: " + e.getMessage());
        } finally {
            // Обов'язково зупиняємо пул потоків після завершення роботи
            supervisorPool.shutdown();
        }
    }
}