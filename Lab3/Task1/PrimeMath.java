package Lab3.Task1;

// Допоміжний клас для перевірки, чи є число простим
public class PrimeMath {
    public static boolean isPrime(int number) {
        if (number < 2) {
            return false;// 0, 1 та від'ємні числа не є простими
        }
        if (number == 2) {
            return true;// 2 — єдине парне просте число
        }
        if (number % 2 == 0) {
            return false;// інші парні числа не прості
        }

        // Достатньо перевірити дільники до квадратного кореня з числа
        int limit = (int) Math.sqrt(number);
        for (int i = 3; i <= limit; i += 2) {
            if (number % i == 0) {
                return false;
            }
        }
        return true;
    }
}