package Lab2;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class DishCatalog {

    public record IngredientUsage(String name, int grams, double costPerGram) {
        public double totalCost() {
            return grams * costPerGram;
        }
    }

    public record DishRecipe(
            String dishName,
            boolean complexDish,
            List<String> components,
            List<IngredientUsage> ingredients) {
    }

    // Потокобезпечні залишки продуктів (грами) у холодильнику гарячого цеху та на
    // центральному складі
    private final ConcurrentHashMap<String, Integer> hotFridgeStock = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Integer> centralWarehouseStock = new ConcurrentHashMap<>();
    // Облік списаних грамів та накопичена собівартість
    private final ConcurrentHashMap<String, Integer> writtenOffGrams = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Double> totalWrittenOffCost = new ConcurrentHashMap<>();
    private final Map<String, DishRecipe> recipes = new ConcurrentHashMap<>();

    public DishCatalog() {
        hotFridgeStock.put("Яловичина", 600);
        hotFridgeStock.put("Брiош-булка", 4);
        hotFridgeStock.put("Фiрмовий соус", 300);
        hotFridgeStock.put("Лосось", 800);
        hotFridgeStock.put("Моцарела", 500);
        hotFridgeStock.put("Тiсто", 600);
        hotFridgeStock.put("Куряче фiле", 500);

        centralWarehouseStock.put("Яловичина", 5000);
        centralWarehouseStock.put("Брiош-булка", 50);
        centralWarehouseStock.put("Фірмовий соус", 3000);
        centralWarehouseStock.put("Лосось", 4000);
        centralWarehouseStock.put("Моцарела", 3500);
        centralWarehouseStock.put("Тiсто", 4000);
        centralWarehouseStock.put("Куряче фiле", 3000);

        recipes.put("Бургер Шефа", new DishRecipe(
                "Бургер Шефа",
                true,
                List.of("Котлета на плитi", "Карамелiзована булка", "Фiрмовий соус"),
                List.of(
                        new IngredientUsage("Яловичина", 200, 0.45),
                        new IngredientUsage("Брiош-булка", 1, 25.0),
                        new IngredientUsage("Фiрмовий соус", 50, 0.20))));

        recipes.put("Стейк з лосося", new DishRecipe(
                "Стейк з лосося",
                false,
                List.of("Стейк лосося на грилi", "Лимонно-трав'яне масло"),
                List.of(
                        new IngredientUsage("Лосось", 250, 0.85))));

        recipes.put("Пiца Маргарита", new DishRecipe(
                "Пiца Маргарита",
                false,
                List.of("Корж з тiста", "Томатний соус i моцарела"),
                List.of(
                        new IngredientUsage("Тiсто", 220, 0.12),
                        new IngredientUsage("Моцарела", 150, 0.40))));

        // Страва з дефіцитом для демонстрації відмови при відсутності інгредієнтів
        recipes.put("Трюфельний стейк", new DishRecipe(
                "Трюфельний стейк",
                false,
                List.of("Стейк з трюфелем"),
                List.of(
                        new IngredientUsage("Чорний трюфель", 100, 5.0))));
    }

    public DishRecipe getRecipe(String dishName) {
        return recipes.getOrDefault(dishName, new DishRecipe(
                dishName,
                false,
                List.of("Основний компонент: " + dishName),
                List.of(new IngredientUsage("Базовий продукт", 150, 0.30))));
    }

    public boolean checkHotFridge(DishRecipe recipe) {
        for (IngredientUsage item : recipe.ingredients()) {
            int available = hotFridgeStock.getOrDefault(item.name(), 0);
            if (available < item.grams()) {
                return false;
            }
        }
        return true;
    }

    public boolean checkCentralWarehouse(DishRecipe recipe) {
        for (IngredientUsage item : recipe.ingredients()) {
            int available = centralWarehouseStock.getOrDefault(item.name(), 0);
            if (available < item.grams()) {
                return false;
            }
        }
        return true;
    }

    public void writeOffIngredients(DishRecipe recipe) {
        double dishCost = 0.0;
        for (IngredientUsage item : recipe.ingredients()) {
            // Списуємо з холодильника цеху або зі складу, якщо в холодильнику не вистачає
            hotFridgeStock.computeIfPresent(item.name(), (k, v) -> Math.max(0, v - item.grams()));
            centralWarehouseStock.computeIfPresent(item.name(), (k, v) -> Math.max(0, v - item.grams()));

            writtenOffGrams.merge(item.name(), item.grams(), Integer::sum);
            dishCost += item.totalCost();
        }
        totalWrittenOffCost.merge(recipe.dishName(), dishCost, Double::sum);
    }

    public void printAccountingSummary() {
        System.out.println("\n--- ЗВIТ ОБЛIКУ (СПИСАННЯ ТА СОБIВАРТIСТЬ) ---");
        writtenOffGrams.forEach((ing, grams) -> System.out.printf("  Списано продукту '%s': %d г%n", ing, grams));
        totalWrittenOffCost.forEach((dish, cost) -> System.out
                .printf("  Поточна собiвартiсть виданих порцiй '%s': %.2f грн%n", dish, cost));
    }
}