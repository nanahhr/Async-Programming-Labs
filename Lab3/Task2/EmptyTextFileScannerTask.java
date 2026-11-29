package Lab3.Task2;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;
import java.util.stream.Stream;

// Рекурсивна задача для ForkJoinPool: обходить директорії паралельно та рахує
// кількість повністю порожніх (0 байт) текстових файлів із потрібним розширенням
public class EmptyTextFileScannerTask extends RecursiveTask<Long> {
    // Перелік цільових розширень текстових файлів, які перевіряємо
    private static final Set<String> TARGET_EXTENSIONS = Set.of(".txt", ".md", ".csv", ".log");

    // Поточна папка, яку сканує ця задача
    private final Path dir;

    public EmptyTextFileScannerTask(Path dir) {
        this.dir = dir;
    }

    @Override
    protected Long compute() {
        long emptyCount = 0; // Лічильник порожніх файлів у поточній директорії + підкаталогах
        List<EmptyTextFileScannerTask> subDirTasks = new ArrayList<>(); // Підзадачі для вкладених папок

        // Відкриваємо список елементів усередині директорії і автоматично закриваємо
        // потік після читання
        try (Stream<Path> entries = Files.list(dir)) {
            List<Path> entryList = entries.toList();
            for (Path entry : entryList) {
                // Якщо це звичайна папка (і не символічне посилання, щоб уникнути зациклення) —
                // запускаємо підзадачу
                if (Files.isDirectory(entry) && !Files.isSymbolicLink(entry)) {
                    EmptyTextFileScannerTask subTask = new EmptyTextFileScannerTask(entry);
                    subTask.fork(); // Відправляємо підзадачу в пул для паралельного сканування
                    subDirTasks.add(subTask);
                } else if (Files.isRegularFile(entry) && isTargetTextFile(entry)) {
                    // Якщо це звичайний файл потрібного типу — перевіряємо, чи має він розмір 0
                    // байт
                    if (isEmptyFile(entry)) {
                        emptyCount++;
                    }
                }
            }
        } catch (IOException | SecurityException e) {
            // Якщо до якоїсь папки немає доступу або сталася помилка читання — виводимо
            // попередження і йдемо далі
            System.err.println("Попередження під час читання '" + dir + "': " + e.getMessage());
        }

        // Чекаємо завершення всіх підзадач для підпапок та додаємо їхні результати до
        // загального лічильника
        for (EmptyTextFileScannerTask task : subDirTasks) {
            emptyCount += task.join();
        }
        return emptyCount;
    }

    // Перевіряє, чи закінчується назва файлу на одне з дозволених розширень (без
    // урахування регістру)
    private static boolean isTargetTextFile(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        for (String ext : TARGET_EXTENSIONS) {
            if (name.endsWith(ext)) {
                return true;
            }
        }
        return false;
    }

    // Перевіряє, чи файл порожній (0 байт); при помилці доступу повертає false
    private static boolean isEmptyFile(Path file) {
        try {
            return Files.size(file) == 0L;
        } catch (IOException | SecurityException e) {
            return false;
        }
    }

    // Створює ForkJoinPool, запускає сканування кореневої папки та коректно
    // закриває пул
    public static long countEmptyTextFiles(Path rootDir) {
        ForkJoinPool pool = new ForkJoinPool();
        try {
            return pool.invoke(new EmptyTextFileScannerTask(rootDir));
        } finally {
            pool.shutdown();
        }
    }
}