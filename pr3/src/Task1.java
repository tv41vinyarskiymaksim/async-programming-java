import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.Scanner;
import java.util.concurrent.*;

public class Task1 {

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        System.out.println("=== ЗАВДАННЯ 1: ПОПАРНА СУМА ЕЛЕМЕНТІВ МАСИВУ ===\n");

        // 1. Введення та перевірка коректності даних
        int size = readInt(scanner, "Введіть кількість елементів масиву (мінімум 2): ", 2, 100_000_000);
        int minVal = readInt(scanner, "Введіть початкове (мінімальне) значення елементів: ", -100_000, 100_000);
        int maxVal = readInt(scanner, "Введіть кінцеве (максимальне) значення елементів: ", minVal, 100_000);

        // 2. Генерація масиву випадковими числами
        int[] array = generateRandomArray(size, minVal, maxVal);

        // Виводимо масив (якщо він великий — виводимо початок і кінець, щоб не зависла
        // консоль)
        if (size <= 50) {
            System.out.println("\nЗгенерований масив: " + Arrays.toString(array));
        } else {
            System.out.print("\nЗгенерований масив (перші 15 елементів з " + size + "): [");
            for (int i = 0; i < 15; i++) {
                System.out.print(array[i] + (i < 14 ? ", " : ", ...]\n"));
            }
        }

        int availableProcessors = Runtime.getRuntime().availableProcessors();
        System.out.println("Доступно логічних ядер процесора: " + availableProcessors + "\n");

        // 3. Версія 1: WORK STEALING (Fork/Join Framework)
        long startStealing = System.nanoTime();
        long sumStealing = solveWithWorkStealing(array);
        long timeStealingNs = System.nanoTime() - startStealing;

        // 4. Версія 2: WORK DEALING (ExecutorService + FixedThreadPool + Future)
        long startDealing = System.nanoTime();
        long sumDealing = solveWithWorkDealing(array, availableProcessors);
        long timeDealingNs = System.nanoTime() - startDealing;

        // 5. Вивід результатів та порівняння часу
        System.out.println("--- РЕЗУЛЬТАТИ ВИКОНАННЯ ---");
        System.out.printf("1. Work Stealing (ForkJoinPool):   сума = %d | час = %.3f мс%n",
                sumStealing, timeStealingNs / 1_000_000.0);
        System.out.printf("2. Work Dealing  (ThreadPool):     сума = %d | час = %.3f мс%n",
                sumDealing, timeDealingNs / 1_000_000.0);

        if (sumStealing == sumDealing) {
            System.out.println("\nПеревірка: результати обох підходів повністю збігаються.");
        }

        scanner.close();
    }

    // Метод для безпечного зчитування цілого числа з перевіркою діапазону
    private static int readInt(Scanner scanner, String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            if (scanner.hasNextInt()) {
                int value = scanner.nextInt();
                if (value >= min && value <= max) {
                    return value;
                }
                System.out.printf("Помилка: число має бути в межах від %d до %d.%n", min, max);
            } else {
                System.out.println("Помилка: введіть коректне ціле число.");
                scanner.next(); // очищення некоректного вводу
            }
        }
    }

    // Генерація масиву рандомними числами в діапазоні [min; max]
    private static int[] generateRandomArray(int size, int min, int max) {
        Random random = new Random();
        int[] arr = new int[size];
        for (int i = 0; i < size; i++) {
            arr[i] = random.nextInt(max - min + 1) + min;
        }
        return arr;
    }

    // --- ПІДХІД 1: WORK STEALING (ForkJoinPool) ---
    private static long solveWithWorkStealing(int[] array) {
        try (ForkJoinPool pool = new ForkJoinPool()) {
            // Кількість пар сусідніх елементів дорівнює array.length - 1
            return pool.invoke(new PairwiseSumTask(array, 0, array.length - 1));
        }
    }

    // Рекурсивна задача для Fork/Join
    static class PairwiseSumTask extends RecursiveTask<Long> {
        private static final int THRESHOLD = 10_000; // поріг поділу задачі
        private final int[] array;
        private final int startPair;
        private final int endPair;

        public PairwiseSumTask(int[] array, int startPair, int endPair) {
            this.array = array;
            this.startPair = startPair;
            this.endPair = endPair;
        }

        @Override
        protected Long compute() {
            int length = endPair - startPair;
            // Якщо підзадача мала — рахуємо напряму
            if (length <= THRESHOLD) {
                long sum = 0;
                for (int i = startPair; i < endPair; i++) {
                    sum += (long) array[i] + array[i + 1];
                }
                return sum;
            }

            // Інакше ділимо навпіл (ліва гілка йде в чергу, права виконується поточним
            // потоком)
            int mid = startPair + length / 2;
            PairwiseSumTask leftTask = new PairwiseSumTask(array, startPair, mid);
            PairwiseSumTask rightTask = new PairwiseSumTask(array, mid, endPair);

            leftTask.fork();
            long rightResult = rightTask.compute();
            long leftResult = leftTask.join();

            return leftResult + rightResult;
        }
    }

    // --- ПІДХІД 2: WORK DEALING (ExecutorService + Callable + Future) ---
    private static long solveWithWorkDealing(int[] array, int numThreads) {
        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        List<Future<Long>> futures = new ArrayList<>();

        int totalPairs = array.length - 1;
        int chunkSize = (int) Math.ceil((double) totalPairs / numThreads);

        try {
            // Рівномірно розподіляємо (deal) діапазони пар між потоками пулу
            for (int t = 0; t < numThreads; t++) {
                final int start = t * chunkSize;
                final int end = Math.min(start + chunkSize, totalPairs);

                if (start >= end) {
                    break;
                }

                Callable<Long> task = () -> {
                    long localSum = 0;
                    for (int i = start; i < end; i++) {
                        localSum += (long) array[i] + array[i + 1];
                    }
                    return localSum;
                };

                futures.add(executor.submit(task));
            }

            // Збираємо результати через Future.get()
            long totalSum = 0;
            for (Future<Long> future : futures) {
                totalSum += future.get();
            }
            return totalSum;

        } catch (InterruptedException | ExecutionException e) {
            System.err.println("Помилка під час паралельного обчислення: " + e.getMessage());
            Thread.currentThread().interrupt();
            return 0;
        } finally {
            executor.shutdown();
        }
    }
}