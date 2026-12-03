import java.math.BigInteger;
import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

public class Task1 {

    public static void main(String[] args) {
        System.out.println("=== ПРАКТИЧНА РОБОТА 4 | ЗАВДАННЯ 1 (CompletableFuture) ===\n");

        // 1. runAsync() — асинхронний запуск стартового повідомлення без повернення
        // результату
        CompletableFuture<Void> initFuture = CompletableFuture.runAsync(() -> {
            long start = System.nanoTime();
            System.out.println(
                    "[Потік: " + Thread.currentThread().getName() + "] Ініціалізація асинхронної обробки масиву...");
            printElapsedTime("Ініціалізація (runAsync)", start);
        });

        // Чекаємо завершення ініціалізації перед стартом основного ланцюжка
        initFuture.join();

        // 2. supplyAsync() — асинхронна генерація початкового масиву з 10 цілих чисел
        CompletableFuture<int[]> initialArrayFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.nanoTime();
            Random random = new Random();
            int[] array = new int[10];
            for (int i = 0; i < array.length; i++) {
                array[i] = random.nextInt(15) + 1; // числа від 1 до 15
            }
            printElapsedTime("Генерація початкового масиву (supplyAsync)", start);
            return array;
        });

        // Асинхронний вивід початкового масиву на екран через thenAcceptAsync()
        CompletableFuture<Void> printInitialFuture = initialArrayFuture.thenAcceptAsync(arr -> {
            long start = System.nanoTime();
            System.out.println("\nПочатковий масив (10 елементів): " + Arrays.toString(arr));
            printElapsedTime("Вивід початкового масиву (thenAcceptAsync)", start);
        });

        // 3. thenApplyAsync() — асинхронне отримання масиву та збільшення кожного
        // елемента на 5
        CompletableFuture<int[]> incrementedArrayFuture = initialArrayFuture.thenApplyAsync(arr -> {
            long start = System.nanoTime();
            int[] modified = new int[arr.length];
            for (int i = 0; i < arr.length; i++) {
                modified[i] = arr[i] + 5;
            }
            printElapsedTime("Збільшення елементів на 5 (thenApplyAsync)", start);
            return modified;
        });

        // Асинхронний вивід зміненого масиву на екран через thenAcceptAsync()
        CompletableFuture<Void> printIncrementedFuture = incrementedArrayFuture.thenAcceptAsync(arr -> {
            long start = System.nanoTime();
            System.out.println("Змінений масив (+5 до кожного елемента): " + Arrays.toString(arr));
            printElapsedTime("Вивід зміненого масиву (thenAcceptAsync)", start);
        });

        // 4. Асинхронне обчислення факторіалу від (сума початкового масиву + сума
        // другого масиву)
        // Використовуємо thenCombineAsync, щоб дочекатися обох масивів, та BigInteger
        // проти переповнення
        CompletableFuture<BigInteger> factorialFuture = initialArrayFuture.thenCombineAsync(
                incrementedArrayFuture,
                (initialArr, modifiedArr) -> {
                    long start = System.nanoTime();
                    int sumInitial = Arrays.stream(initialArr).sum();
                    int sumModified = Arrays.stream(modifiedArr).sum();
                    int totalSum = sumInitial + sumModified;

                    System.out.printf("\nСума першого масиву = %d, сума другого = %d, загальна сума = %d%n",
                            sumInitial, sumModified, totalSum);

                    BigInteger factorial = calculateFactorial(totalSum);
                    printElapsedTime("Обчислення факторіалу (thenCombineAsync)", start);
                    return factorial;
                });

        // Асинхронний вивід результату обчислення факторіалу через thenAcceptAsync()
        CompletableFuture<Void> printFactorialFuture = factorialFuture.thenAcceptAsync(fact -> {
            long start = System.nanoTime();
            System.out.println("Результат обчислення факторіалу: " + fact);
            printElapsedTime("Вивід факторіалу (thenAcceptAsync)", start);
        });

        // 5. thenRunAsync() — фінальна дія після завершення всіх попередніх асинхронних
        // кроків
        CompletableFuture<Void> allDoneFuture = CompletableFuture.allOf(
                printInitialFuture,
                printIncrementedFuture,
                printFactorialFuture).thenRunAsync(() -> {
                    long start = System.nanoTime();
                    System.out.println("\nУсі асинхронні задачі Завдання 1 успішно завершено.");
                    printElapsedTime("Завершальний етап (thenRunAsync)", start);
                });

        // Очікуємо завершення всього ланцюжка перед виходом з main
        allDoneFuture.join();
    }

    // Допоміжний метод для обчислення факторіалу великих чисел
    private static BigInteger calculateFactorial(int n) {
        BigInteger result = BigInteger.ONE;
        for (int i = 2; i <= n; i++) {
            result = result.multiply(BigInteger.valueOf(i));
        }
        return result;
    }

    // Допоміжний метод для виводу витраченого часу в мілісекундах
    private static void printElapsedTime(String operationName, long startTimeNano) {
        double elapsedMs = (System.nanoTime() - startTimeNano) / 1_000_000.0;
        System.out.printf("   [Час виконання | %s]: %.3f мс%n", operationName, elapsedMs);
    }
}