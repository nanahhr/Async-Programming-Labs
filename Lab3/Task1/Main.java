package Lab3.Task1;

import java.util.Random;
import java.util.Scanner;
import java.util.concurrent.ExecutionException;

// Точка входу для Завдання 1: зчитує параметри масиву, генерує числа,
// запускає Work Stealing та Work Dealing і заміряє час роботи обох підходів
public class Main {
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        System.out.println("=== ПР3. Завдання 1: Пiдрахунок простих чисел у двовимірному масивi ===");

        // Зчитуємо розміри матриці та діапазон випадкових чисел із перевіркою
        // коректності
        int rows = readPositiveInt(scanner, "Введiть кiлькiсть рядкiв матрицi (наприклад, 500): ", 1, 10_000);
        int cols = readPositiveInt(scanner, "Введiть кiлькiсть стовпцiв матрицi (наприклад, 500): ", 1, 10_000);
        int minVal = readInt(scanner, "Введiть мiнiмальне значення генерацiї: ");
        int maxVal = readInt(scanner, "Введiть максимальне значення генерацiї: ");

        // Не дозволяємо задати максимальне значення меншим за мінімальне
        while (maxVal < minVal) {
            System.out.println("Помилка: максимальне значення не може бути меншим за мiнiмальне.");
            maxVal = readInt(scanner, "Введіть коректне максимальне значення: ");
        }

        // Генеруємо матрицю та виводимо її лише якщо вона невелика
        int[][] matrix = generateMatrix(rows, cols, minVal, maxVal);
        System.out.printf("Згенеровано масив розмiром %d x %d (усього %d елементiв).%n",
                rows, cols, (long) rows * cols);

        if (rows <= 25 && cols <= 25) {
            printMatrix(matrix);
        } else {
            System.out.println("(Масив великий - вивiд усiх елементiв пропущено для зручностi читання логiв.)");
        }

        try {
            // Запускаємо підрахунок через Work Stealing (ForkJoinPool) і заміряємо час
            long startStealing = System.nanoTime();
            long primesStealing = PrimeCounterWorkStealing.countPrimes(matrix);
            long timeStealingNs = System.nanoTime() - startStealing;

            // Запускаємо підрахунок через Work Dealing (FixedThreadPool) і заміряємо час
            long startDealing = System.nanoTime();
            long primesDealing = PrimeCounterWorkDealing.countPrimes(matrix);
            long timeDealingNs = System.nanoTime() - startDealing;

            // Порівнюємо результати та час виконання (переводимо наносекунди в мілісекунди)
            System.out.println("\n--- Результати ---");
            System.out.printf("Work Stealing (ForkJoinPool): знайдено простих чисел = %d | час = %.3f мс%n",
                    primesStealing, timeStealingNs / 1_000_000.0);
            System.out.printf("Work Dealing (FixedThreadPool): знайдено простих чисел = %d | час = %.3f мс%n",
                    primesDealing, timeDealingNs / 1_000_000.0);

            if (primesStealing == 0) {
                System.out.println("Примiтка: простих чисел у згенерованому масивi не знайдено.");
            }
        } catch (InterruptedException e) {
            // Відновлюємо прапорець переривання потоку, якщо виконання зупинили ззовні
            Thread.currentThread().interrupt();
            System.err.println("Виконання було перервано.");
        } catch (ExecutionException e) {
            // Виводимо причину помилки, яка виникла всередині паралельної задачі
            System.err.println("Помилка виконання підзадачi: " + e.getCause().getMessage());
        }
    }

    // Зчитує ціле число в заданих межах [min; max] і відкидає неправильний ввід
    private static int readPositiveInt(Scanner scanner, String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            if (scanner.hasNextInt()) {
                int val = scanner.nextInt();
                if (val >= min && val <= max) {
                    return val;
                }
                System.out.printf("Введiть число в межах від %d до %d.%n", min, max);
            } else {
                System.out.println("Помилка вводу: очiкується цiле число.");
                scanner.next(); // Прибираємо некоректний токен зі сканера
            }
        }
    }

    // Зчитує будь-яке коректне ціле число (може бути від'ємним, нулем або додатним)
    private static int readInt(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            if (scanner.hasNextInt()) {
                return scanner.nextInt();
            }
            System.out.println("Помилка вводу: очiкується цiле число.");
            scanner.next(); // Прибираємо некоректний токен зі сканера
        }
    }

    // Заповнює двовимірний масив випадковими числами у діапазоні [minVal; maxVal]
    // включно
    private static int[][] generateMatrix(int rows, int cols, int minVal, int maxVal) {
        Random random = new Random();
        int[][] matrix = new int[rows][cols];
        long span = (long) maxVal - (long) minVal + 1L;
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                long offset = Math.floorMod(random.nextLong(), span);
                matrix[i][j] = (int) (minVal + offset);
            }
        }
        return matrix;
    }

    // Вирівняно друкує матрицю в консоль
    private static void printMatrix(int[][] matrix) {
        System.out.println("Згенерований масив:");
        for (int[] row : matrix) {
            for (int v : row) {
                System.out.printf("%5d", v);
            }
            System.out.println();
        }
    }
}