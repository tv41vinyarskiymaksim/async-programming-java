import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

public class Task2 {

    public static void main(String[] args) {
        System.out.println("=== ПРАКТИЧНА РОБОТА 4 | ЗАВДАННЯ 2 (CompletableFuture) ===\n");

        // Фіксуємо старт виконання всіх асинхронних операцій
        final long totalStartTime = System.nanoTime();

        // 1. Асинхронне повідомлення про старт процесу (runAsync)
        CompletableFuture<Void> startLogFuture = CompletableFuture.runAsync(() -> System.out.println(
                "[Інформація] Запуск асинхронної генерації та обробки послідовності з 20 натуральних чисел..."));

        // 2. Асинхронна генерація послідовності з 20 натуральних чисел (supplyAsync)
        CompletableFuture<int[]> sequenceFuture = startLogFuture
                .thenComposeAsync(v -> CompletableFuture.supplyAsync(() -> {
                    Random random = new Random();
                    int[] numbers = new int[20];
                    for (int i = 0; i < numbers.length; i++) {
                        numbers[i] = random.nextInt(100) + 1; // натуральні числа від 1 до 100
                    }
                    return numbers;
                }));

        // 3. Асинхронний вивід початкової послідовності на екран (thenAcceptAsync)
        CompletableFuture<Void> printSequenceFuture = sequenceFuture.thenAcceptAsync(seq -> System.out
                .println("\n[Початкові дані] Згенерована послідовність (20 елементів):\n" + Arrays.toString(seq)));

        // 4. Асинхронне обчислення min(a1 + a2, a2 + a3, ..., a19 + a20) через
        // thenApplyAsync()
        CompletableFuture<Integer> minPairSumFuture = sequenceFuture.thenApplyAsync(seq -> {
            int minSum = seq[0] + seq[1];
            for (int i = 1; i < seq.length - 1; i++) {
                int currentPairSum = seq[i] + seq[i + 1];
                if (currentPairSum < minSum) {
                    minSum = currentPairSum;
                }
            }
            return minSum;
        });

        // 5. Асинхронний вивід результату з інформаційним повідомленням
        // (thenAcceptAsync)
        CompletableFuture<Void> printResultFuture = minPairSumFuture.thenAcceptAsync(minResult -> System.out.println(
                "\n[Результат обчислень] Мінімальна сума двох сусідніх елементів min(a_i + a_{i+1}) = " + minResult));

        // 6. Після завершення виводу початкових даних і результату — підрахунок
        // загального часу (thenRunAsync)
        CompletableFuture<Void> finalFuture = CompletableFuture.allOf(printSequenceFuture, printResultFuture)
                .thenRunAsync(() -> {
                    double totalElapsedMs = (System.nanoTime() - totalStartTime) / 1_000_000.0;
                    System.out.printf("\n[Підсумок] Загальний час роботи усіх асинхронних операцій: %.3f мс%n",
                            totalElapsedMs);
                });

        // Чекаємо завершення всіх асинхронних кроків
        finalFuture.join();
    }
}