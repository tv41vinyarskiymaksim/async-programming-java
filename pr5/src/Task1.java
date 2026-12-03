import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public class Task1 {

    public static void main(String[] args) {
        System.out.println("=== ПРАКТИЧНА РОБОТА 5 | ЗАВДАННЯ 1: ОТРИМАННЯ ДАНИХ ІЗ КІЛЬКОХ ДЖЕРЕЛ ===\n");
        long startTime = System.nanoTime();

        // 1. Залежний ланцюжок (thenCompose):
        // Спочатку отримуємо профіль користувача, а потім за його містом завантажуємо
        // прогноз погоди
        CompletableFuture<String> weatherFuture = CompletableFuture.supplyAsync(() -> {
            simulateDelay(500);
            return "Вінниця";
        }).thenCompose(city -> CompletableFuture.supplyAsync(() -> {
            simulateDelay(700);
            int temp = 12 + new Random().nextInt(10);
            return "Погода (" + city + "): +" + temp + "°C, ясно";
        }));

        // 2. Два незалежні джерела фінансових даних, які об'єднуються через
        // thenCombine()
        CompletableFuture<Double> usdRateFuture = CompletableFuture.supplyAsync(() -> {
            simulateDelay(800);
            return 41.35;
        });

        CompletableFuture<Double> eurRateFuture = CompletableFuture.supplyAsync(() -> {
            simulateDelay(650);
            return 44.80;
        });

        CompletableFuture<String> currencySummaryFuture = usdRateFuture.thenCombine(
                eurRateFuture,
                (usd, eur) -> String.format("Курс валют НБУ: USD = %.2f грн, EUR = %.2f грн", usd, eur));

        // 3. Третє незалежне джерело — стрічка актуальних новин
        CompletableFuture<String> newsFuture = CompletableFuture.supplyAsync(() -> {
            simulateDelay(900);
            return "Новини: Укрзалізниця оновила розклад швидкісних поїздів";
        });

        // 4. allOf() — чекаємо одночасного завершення всіх джерел, щоб обробити їх
        // разом
        List<CompletableFuture<String>> allSources = List.of(
                weatherFuture,
                currencySummaryFuture,
                newsFuture);

        CompletableFuture<Void> allDoneFuture = CompletableFuture.allOf(
                allSources.toArray(new CompletableFuture[0]));

        // Спільна обробка всіх отриманих даних після завершення всіх задач
        CompletableFuture<String> dashboardReportFuture = allDoneFuture.thenApply(v -> {
            StringBuilder report = new StringBuilder("--- ЗВЕДЕНИЙ ЗВІТ КОРИСТУВАЧА ---\n");
            int index = 1;
            for (CompletableFuture<String> source : allSources) {
                // join() тут не блокує потік, оскільки allOf() вже гарантував завершення всіх
                // задач
                report.append(index++).append(". ").append(source.join()).append("\n");
            }
            return report.toString();
        });

        // Виводимо підсумковий оброблений результат
        System.out.println(dashboardReportFuture.join());

        double elapsedMs = (System.nanoTime() - startTime) / 1_000_000.0;
        System.out.printf("Загальний час паралельного збору та обробки даних: %.2f мс%n", elapsedMs);
    }

    private static void simulateDelay(int millis) {
        try {
            TimeUnit.MILLISECONDS.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Потік було перервано", e);
        }
    }
}