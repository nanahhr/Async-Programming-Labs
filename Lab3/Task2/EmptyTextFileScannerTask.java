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

public class EmptyTextFileScannerTask extends RecursiveTask<Long> {
    private static final Set<String> TARGET_EXTENSIONS = Set.of(".txt", ".md", ".csv", ".log");

    private final Path dir;

    public EmptyTextFileScannerTask(Path dir) {
        this.dir = dir;
    }

    @Override
    protected Long compute() {
        long emptyCount = 0;
        List<EmptyTextFileScannerTask> subDirTasks = new ArrayList<>();

        try (Stream<Path> entries = Files.list(dir)) {
            List<Path> entryList = entries.toList();
            for (Path entry : entryList) {
                if (Files.isDirectory(entry) && !Files.isSymbolicLink(entry)) {
                    EmptyTextFileScannerTask subTask = new EmptyTextFileScannerTask(entry);
                    subTask.fork();
                    subDirTasks.add(subTask);
                } else if (Files.isRegularFile(entry) && isTargetTextFile(entry)) {
                    if (isEmptyFile(entry)) {
                        emptyCount++;
                    }
                }
            }
        } catch (IOException | SecurityException e) {
            System.err.println("Попередження під час читання '" + dir + "': " + e.getMessage());
        }

        for (EmptyTextFileScannerTask task : subDirTasks) {
            emptyCount += task.join();
        }
        return emptyCount;
    }

    private static boolean isTargetTextFile(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        for (String ext : TARGET_EXTENSIONS) {
            if (name.endsWith(ext)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isEmptyFile(Path file) {
        try {
            return Files.size(file) == 0L;
        } catch (IOException | SecurityException e) {
            return false;
        }
    }

    public static long countEmptyTextFiles(Path rootDir) {
        ForkJoinPool pool = new ForkJoinPool();
        try {
            return pool.invoke(new EmptyTextFileScannerTask(rootDir));
        } finally {
            pool.shutdown();
        }
    }
}