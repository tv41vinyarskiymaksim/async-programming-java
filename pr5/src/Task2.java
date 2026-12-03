import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public class Task2 {

    // Модель варіанта маршруту
    record RouteOption(String transport, double priceUah, double durationHours) {
        // Комплексний показник оптимальності (чим менше значення, тим вигідніший
        // маршрут)
        public double optimalityScore() {
            return priceUah + durationHours * 120.0;
        }

        @Override
        public String toString() {
            return String.format("%-8s | Ціна: %7.2f грн | Час у дорозі: %4.1f год | Індекс вигоди: %.1f",
                    transport, priceUah, durationHours, optimalityScore());
        }
    }

    public static void main(String[] args) {
        System.out.println("=== ПРАКТИЧНА РОБОТА 5 | ЗАВДАННЯ 2: ПОШУК ОПТИМАЛЬНОГО МАРШРУТУ ===\n");
        String routeName = "Київ — Львів";
        System.out.println("Пошук варіантів подорожі за напрямком: " + routeName + "\n");

        long startTime = System.nanoTime();

        // 1. anyOf() — швидка перевірка з'єднання через два дзеркала сервісу розкладів
        // (беремо найшвидше)
        CompletableFuture<String> server1 = CompletableFuture.supplyAsync(() -> {
            simulateDelay(450);
            return "Сервер-UA-West (відгук 450 мс)";
        });
        CompletableFuture<String> server2 = CompletableFuture.supplyAsync(() -> {
            simulateDelay(250);
            return "Сервер-UA-Central (відгук 250 мс)";
        });

        CompletableFuture<Object> fastestServerFuture = CompletableFuture.anyOf(server1, server2);
        System.out.println("[Статус системи] Підключено до найшвидшого шлюзу: " + fastestServerFuture.join() + "\n");

        // 2. Паралельна перевірка трьох видів транспорту (поїзд, автобус, літак)
        CompletableFuture<RouteOption> trainFuture = CompletableFuture.supplyAsync(() -> {
            simulateDelay(700);
            double price = 550 + new Random().nextInt(250);
            return new RouteOption("Поїзд", price, 5.5);
        });

        CompletableFuture<RouteOption> busFuture = CompletableFuture.supplyAsync(() -> {
            simulateDelay(600);
            double price = 480 + new Random().nextInt(220);
            return new RouteOption("Автобус", price, 7.5);
        });

        CompletableFuture<RouteOption> planeFuture = CompletableFuture.supplyAsync(() -> {
            simulateDelay(850);
            double price = 1450 + new Random().nextInt(500);
            return new RouteOption("Літак", price, 1.2);
        });

        List<CompletableFuture<RouteOption>> routeFutures = List.of(trainFuture, busFuture, planeFuture);

        // 3. allOf() — очікуємо завершення перевірки всіх варіантів транспорту
        CompletableFuture<Void> allRoutesChecked = CompletableFuture.allOf(
                routeFutures.toArray(new CompletableFuture[0]));

        // 4. Порівняння всіх варіантів та вибір найкращого маршруту + бронювання через
        // thenCompose()
        CompletableFuture<String> bookingResultFuture = allRoutesChecked.thenApply(v -> {
            List<RouteOption> options = routeFutures.stream()
                    .map(CompletableFuture::join)
                    .toList();

            System.out.println("Доступні варіанти маршруту:");
            options.forEach(opt -> System.out.println(" • " + opt));

            // Обираємо маршрут із найкращим співвідношенням ціни та часу в дорозі
            return options.stream()
                    .min(Comparator.comparingDouble(RouteOption::optimalityScore))
                    .orElseThrow();
        }).thenCompose(bestRoute -> CompletableFuture.supplyAsync(() -> {
            // Залежне завдання: формуємо резерв на обраний оптимальний маршрут
            simulateDelay(400);
            return String.format("\n[РЕКОМЕНДАЦІЯ] Обрано оптимальний транспорт: %s (%.2f грн, %.1f год).\n"
                    + "[БРОНЮВАННЯ] Попередній резерв успішно створено!",
                    bestRoute.transport(), bestRoute.priceUah(), bestRoute.durationHours());
        }));

        System.out.println(bookingResultFuture.join());

        double elapsedMs = (System.nanoTime() - startTime) / 1_000_000.0;
        System.out.printf("\nЗагальний час виконання пошуку та порівняння: %.2f мс%n", elapsedMs);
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