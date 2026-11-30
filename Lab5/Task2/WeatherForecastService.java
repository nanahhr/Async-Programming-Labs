package Lab5.Task2;

import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadLocalRandom;

// Сервiс для паралельного отримання температури та вологостi й об'єднання їх у рядок прогнозу
public class WeatherForecastService {

    private final ExecutorService executor;

    public WeatherForecastService(ExecutorService executor) {
        this.executor = executor;
    }

    // Перше паралельне завдання: асинхронно отримує температуру повiтря (в °C)
    public CompletableFuture<Integer> getTemperatureAsync(String city) {
        return CompletableFuture.supplyAsync(() -> {
            Random random = ThreadLocalRandom.current();
            sleepQuietly(random.nextInt(250) + 100);
            int temperature = random.nextInt(36) - 5; // Дiапазон вiд -5 до +30 °C
            System.out.printf("  [ТЕМПЕРАТУРА] Мiсто %s: %+d °C (потiк: %s)%n",
                    city, temperature, Thread.currentThread().getName());
            return temperature;
        }, executor).exceptionally(ex -> 0); // Запасне значення 0 °C при помилцi
    }

    // Друге паралельне завдання: асинхронно отримує вологiсть повiтря (в %)
    public CompletableFuture<Integer> getHumidityAsync(String city) {
        return CompletableFuture.supplyAsync(() -> {
            Random random = ThreadLocalRandom.current();
            sleepQuietly(random.nextInt(250) + 100);
            int humidity = random.nextInt(61) + 30; // Дiапазон вiд 30% до 90%
            System.out.printf("  [ВОЛОГIСТЬ] Мiсто %s: %d%% (потiк: %s)%n",
                    city, humidity, Thread.currentThread().getName());
            return humidity;
        }, executor).exceptionally(ex -> 50); // Запасне значення 50% при помилцi
    }

    // Використовуємо thenCombineAsync(): температура та вологiсть збираються
    // незалежно i паралельно,
    // а коли обидва показники готовi - об'єднуємо їх у готовий рядок прогнозу
    // погоди
    public CompletableFuture<String> buildWeatherForecastAsync(String city) {
        CompletableFuture<Integer> tempFuture = getTemperatureAsync(city);
        CompletableFuture<Integer> humidityFuture = getHumidityAsync(city);

        return tempFuture.thenCombineAsync(humidityFuture, (temp, humidity) -> {
            String note = (temp >= 18 && humidity <= 75)
                    ? "Комфортна погода для прогулянки"
                    : "Погода прохолодна або вологiсть пiдвищена";
            return String.format("Прогноз погоди (%s): температура %+d °C, вологiсть %d%%. %s.",
                    city, temp, humidity, note);
        }, executor);
    }

    private void sleepQuietly(int millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Опитування датчика перервано", e);
        }
    }
}