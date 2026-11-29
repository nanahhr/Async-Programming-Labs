package Lab2;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Каталог страв, рецептів і залишків продуктів (потокобезпечний, бо до нього звертаються кілька потоків)
public class DishCatalog {

    // Опис одного продукту в рецепті: назва, потрібна кількість і ціна за
    // одиницю/грам
    public record IngredientUsage(String name, int grams, double costPerGram) {
        // Рахує вартість цього інгредієнта на одну порцію
        public double totalCost() {
            return grams * costPerGram;
        }
    }

    // Опис страви: назва, чи складна, етапи приготування (components) і потрібні
    // інгредієнти
    public record DishRecipe(
            String dishName,
            boolean complexDish,
            List<String> components,
            List<IngredientUsage> ingredients) {
    }

    // Залишки продуктів у холодильнику цеху та на центральному складі
    private final ConcurrentHashMap<String, Integer> hotFridgeStock = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Integer> centralWarehouseStock = new ConcurrentHashMap<>();

    // Статистика: скільки всього списано і яка накопичена собівартість по кожній
    // страві
    private final ConcurrentHashMap<String, Integer> writtenOffGrams = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Double> totalWrittenOffCost = new ConcurrentHashMap<>();

    // Довідник рецептів за назвою страви
    private final Map<String, DishRecipe> recipes = new ConcurrentHashMap<>();

    // Заповнюємо початкові залишки на складах та список рецептів
    public DishCatalog() {
        // Початкові залишки в холодильнику гарячого цеху
        hotFridgeStock.put("Яловичина", 800);
        hotFridgeStock.put("Бріош-булка", 6);
        hotFridgeStock.put("Фірмовий соус", 400);
        hotFridgeStock.put("Лосось", 1000);
        hotFridgeStock.put("Моцарела", 600);
        hotFridgeStock.put("Тісто", 800);
        hotFridgeStock.put("Куряче філе", 700);

        // Початкові залишки на центральному складі
        centralWarehouseStock.put("Яловичина", 6000);
        centralWarehouseStock.put("Бріош-булка", 60);
        centralWarehouseStock.put("Фірмовий соус", 3500);
        centralWarehouseStock.put("Лосось", 5000);
        centralWarehouseStock.put("Моцарела", 4000);
        centralWarehouseStock.put("Тісто", 5000);
        centralWarehouseStock.put("Куряче філе", 4500);

        // Рецепти страв (компоненти для готування + інгредієнти для перевірки та
        // списання)
        recipes.put("Бургер Шефа", new DishRecipe(
                "Бургер Шефа",
                true,
                List.of("Котлета на плиті", "Карамелізована булка", "Фірмовий соус"),
                List.of(
                        new IngredientUsage("Яловичина", 200, 0.48),
                        new IngredientUsage("Бріош-булка", 1, 28.0),
                        new IngredientUsage("Фірмовий соус", 50, 0.25))));

        recipes.put("Стейк з лосося", new DishRecipe(
                "Стейк з лосося",
                false,
                List.of("Стейк лосося на грилі", "Лимонно-трав'яне масло"),
                List.of(
                        new IngredientUsage("Лосось", 250, 0.95))));

        recipes.put("Піца Маргарита", new DishRecipe(
                "Піца Маргарита",
                false,
                List.of("Корж з тіста", "Томатний соус і моцарела"),
                List.of(
                        new IngredientUsage("Тісто", 220, 0.14),
                        new IngredientUsage("Моцарела", 150, 0.45))));

        // Страва з відсутнім продуктом ("Чорний трюфель"), щоб показати відмову через
        // дефіцит
        recipes.put("Трюфельний стейк", new DishRecipe(
                "Трюфельний стейк",
                false,
                List.of("Стейк з трюфелем"),
                List.of(
                        new IngredientUsage("Чорний трюфель", 100, 12.0))));
    }

    // Повертає рецепт страви; якщо такої страви немає в списку — створює базовий
    // шаблон
    public DishRecipe getRecipe(String dishName) {
        return recipes.getOrDefault(dishName, new DishRecipe(
                dishName,
                false,
                List.of("Основний компонент: " + dishName),
                List.of(new IngredientUsage("Базовий продукт", 150, 0.30))));
    }

    // Перевіряє, чи вистачає всіх інгредієнтів страви в холодильнику гарячого цеху
    public boolean checkHotFridge(DishRecipe recipe) {
        for (IngredientUsage item : recipe.ingredients()) {
            int available = hotFridgeStock.getOrDefault(item.name(), 0);
            if (available < item.grams()) {
                return false; // Хоча б одного продукту не вистачає
            }
        }
        return true;
    }

    // Перевіряє, чи вистачає всіх інгредієнтів страви на центральному складі
    public boolean checkCentralWarehouse(DishRecipe recipe) {
        for (IngredientUsage item : recipe.ingredients()) {
            int available = centralWarehouseStock.getOrDefault(item.name(), 0);
            if (available < item.grams()) {
                return false; // Хоча б одного продукту не вистачає
            }
        }
        return true;
    }

    // Списує інгредієнти за рецептом та оновлює собівартість (synchronized — щоб
    // списування не змішувалось між потоками)
    public synchronized void writeOffIngredients(DishRecipe recipe) {
        double dishCost = 0.0;

        for (IngredientUsage item : recipe.ingredients()) {
            int needed = item.grams();

            // 1. Спочатку беремо скільки є в холодильнику цеху
            int fridgeQty = hotFridgeStock.getOrDefault(item.name(), 0);
            int takeFromFridge = Math.min(fridgeQty, needed);
            if (hotFridgeStock.containsKey(item.name())) {
                hotFridgeStock.put(item.name(), fridgeQty - takeFromFridge);
            }

            // 2. Якщо не вистачило — добираємо залишок з центрального складу
            int remaining = needed - takeFromFridge;
            if (remaining > 0 && centralWarehouseStock.containsKey(item.name())) {
                int warehouseQty = centralWarehouseStock.getOrDefault(item.name(), 0);
                centralWarehouseStock.put(item.name(), Math.max(0, warehouseQty - remaining));
            }

            // 3. Фіксуємо списану кількість і додаємо собівартість порції
            writtenOffGrams.merge(item.name(), needed, Integer::sum);
            dishCost += item.totalCost();
        }

        totalWrittenOffCost.merge(recipe.dishName(), dishCost, Double::sum);
    }

    // Виводить у консоль підсумковий звіт по списаних продуктах та собівартості
    public void printAccountingSummary() {
        System.out.println("\n--- ЗВІТ ОБЛІКУ (СПИСАННЯ ТА СОБІВАРТІСТЬ) ---");
        writtenOffGrams.forEach((ing, grams) -> System.out.printf("  Списано продукту '%s': %d г%n", ing, grams));
        totalWrittenOffCost.forEach((dish, cost) -> System.out
                .printf("  Поточна собівартість виданих порцій '%s': %.2f грн%n", dish, cost));
    }
}