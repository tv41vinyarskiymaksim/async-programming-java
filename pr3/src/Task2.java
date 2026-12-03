import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;

public class Task2 {

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        System.out.println("=== ЗАВДАННЯ 2: ПОШУК ТА ПІДРАХУНОК ФАЙЛІВ ЗА ФОРМАТОМ ===\n");

        // 1. Введення та перевірка директорії
        File rootDirectory = readDirectory(scanner);

        // 2. Введення та нормалізація розширення файлу
        String extension = readExtension(scanner);

        System.out.println(
                "\nПошук файлів формату '*" + extension + "' у директорії: " + rootDirectory.getAbsolutePath());

        // 3. Запуск пошуку через ForkJoinPool (підхід Work Stealing)
        long startTime = System.nanoTime();
        int foundCount = 0;

        try (ForkJoinPool forkJoinPool = new ForkJoinPool()) {
            foundCount = forkJoinPool.invoke(new FileCountTask(rootDirectory, extension));
        }
        long elapsedTimeNs = System.nanoTime() - startTime;

        // 4. Вивід результату
        System.out.println("\n--- РЕЗУЛЬТАТ ПОШУКУ ---");
        System.out.println("Знайдено файлів з розширенням '" + extension + "': " + foundCount);
        System.out.printf("Час виконання пошуку: %.3f мс%n", elapsedTimeNs / 1_000_000.0);

        scanner.close();
    }

    // Перевірка, що введений шлях існує і є директорією
    private static File readDirectory(Scanner scanner) {
        while (true) {
            System.out.print("Введіть шлях до директорії (наприклад, D:\\maks\\uni або . для поточної): ");
            String path = scanner.nextLine().trim();

            if (path.isEmpty()) {
                System.out.println("Помилка: шлях не може бути порожнім.");
                continue;
            }

            File dir = new File(path);
            if (!dir.exists()) {
                System.out.println("Помилка: вказаної директорії не існує.");
            } else if (!dir.isDirectory()) {
                System.out.println("Помилка: вказаний шлях веде до файлу, а не до директорії.");
            } else {
                return dir;
            }
        }
    }

    // Зчитування та очищення розширення (дозволяє вводити "pdf", ".pdf" або
    // "*.pdf")
    private static String readExtension(Scanner scanner) {
        while (true) {
            System.out.print("Введіть формат файлів (наприклад, pdf, .java або *.txt): ");
            String ext = scanner.nextLine().trim().toLowerCase();

            // Видаляємо зірочку на початку, якщо користувач ввів "*.pdf"
            if (ext.startsWith("*")) {
                ext = ext.substring(1);
            }

            if (ext.isEmpty() || ext.equals(".")) {
                System.out.println("Помилка: введіть коректне розширення файлу.");
                continue;
            }

            if (!ext.startsWith(".")) {
                ext = "." + ext;
            }
            return ext;
        }
    }

    // Рекурсивна задача Fork/Join для обходу дерева каталогів
    static class FileCountTask extends RecursiveTask<Integer> {
        private final File directory;
        private final String extension;

        public FileCountTask(File directory, String extension) {
            this.directory = directory;
            this.extension = extension;
        }

        @Override
        protected Integer compute() {
            int count = 0;
            List<FileCountTask> subTasks = new ArrayList<>();

            File[] files = directory.listFiles();
            if (files == null) {
                // Якщо немає прав доступу до системної папки — пропускаємо її
                return 0;
            }

            for (File file : files) {
                if (file.isDirectory()) {
                    // Для кожної підпапки створюємо окрему підзадачу та відправляємо в пул
                    FileCountTask subTask = new FileCountTask(file, extension);
                    subTask.fork();
                    subTasks.add(subTask);
                } else if (file.isFile() && file.getName().toLowerCase().endsWith(extension)) {
                    count++;
                }
            }

            // Очікуємо завершення всіх підзадач для вкладених папок
            for (FileCountTask task : subTasks) {
                count += task.join();
            }

            return count;
        }
    }
}