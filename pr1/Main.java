import java.util.Random;
import java.util.concurrent.Semaphore;

// Головний клас програми
public class Main {
    public static void main(String[] args) {
        System.out.println("=== СИМУЛЯЦІЯ РОБОТИ ІНТЕРНЕТ-МАГАЗИНУ ===\n");

        // 1. Початковий склад: 2 одиниці товару
        Store store = new Store(2);

        // 2. Створюємо задачі, які реалізують Runnable
        AdminTask adminTask = new AdminTask(store);
        CustomerTask customer1Task = new CustomerTask(store, "Олександр");
        CustomerTask customer2Task = new CustomerTask(store, "Марія");
        CustomerTask customer3Task = new CustomerTask(store, "Дмитро");

        // 3. Створюємо потоки на основі Runnable
        Thread adminThread = new Thread(adminTask, "Потік-Адміністратор");
        Thread customer1 = new Thread(customer1Task, "Потік-Покупець-Олександр");
        Thread customer2 = new Thread(customer2Task, "Потік-Покупець-Марія");
        Thread customer3 = new Thread(customer3Task, "Потік-Покупець-Дмитро");

        // Демонстрація стану потоку: NEW (створений, але ще не запущений)
        System.out.println("[Моніторинг стану] " + customer1.getName() + " стан до запуску: " + customer1.getState());

        // 4. Окремий потік-монітор для демонстрації Thread States під час роботи
        Thread monitorThread = new Thread(new ThreadStateMonitor(customer1), "Потік-Монітор");
        monitorThread.setDaemon(true); // Завершиться автоматично разом із програмою

        // 5. Відчиняємо магазин і запускаємо потоки
        store.openStore();

        adminThread.start();
        customer1.start();
        customer2.start();
        customer3.start();
        monitorThread.start();

        // 6. Симуляція тривалості робочого дня магазину (наприклад, 4 секунди)
        try {
            Thread.sleep(4000);
        } catch (InterruptedException e) {
            System.err.println("[Система] Робочий день перервано через помилку: " + e.getMessage());
        }

        // 7. Робочий день закінчився — зачиняємо магазин
        store.closeStore();

        // Зупиняємо адміністратора
        adminTask.stopWorking();

        // 8. Чекаємо завершення потоків через join()
        try {
            adminThread.join();
            customer1.join();
            customer2.join();
            customer3.join();
        } catch (InterruptedException e) {
            System.err.println("[Система] Помилка очікування завершення потоків: " + e.getMessage());
        }

        // Демонстрація фінального стану потоку: TERMINATED
        System.out.println("\n[Моніторинг стану] " + customer1.getName() + " кінцевий стан: " + customer1.getState());
        System.out.println("\n=== РОБОЧИЙ ДЕНЬ ЗАВЕРШЕНО. МАГАЗИН ЗАКРИТО ===");
    }
}

// Клас, що описує інтернет-магазин
class Store {
    // Семафор контролює кількість доступних одиниць товару
    private final Semaphore stockSemaphore;

    // volatile гарантує, що зміни прапорця миттєво бачать усі потоки
    private volatile boolean isOpen = false;

    public Store(int initialStock) {
        // Кількість дозволів (permits) = початкова кількість товару
        this.stockSemaphore = new Semaphore(initialStock, true);
    }

    public boolean isOpen() {
        return isOpen;
    }

    public void openStore() {
        this.isOpen = true;
        System.out.println("[МАГАЗИН] Двері відчинено! Починаємо прийом замовлень. В наявності: "
                + stockSemaphore.availablePermits() + " шт.\n");
    }

    public void closeStore() {
        this.isOpen = false;
        System.out.println("\n[МАГАЗИН] Робочі години минули! Магазин зачиняється.");
    }

    // Метод купівлі товару покупцем
    public void buyProduct(String customerName) {
        // Перевірка робочих годин
        if (!isOpen) {
            System.out.println("[" + customerName + "] Не вдалося замовити: магазин зараз зачинений.");
            return;
        }

        // tryAcquire() перевіряє, чи є товар просто зараз, не блокуючи потік назавжди
        boolean acquired = stockSemaphore.tryAcquire();

        if (acquired) {
            try {
                System.out.println("[" + customerName + "]  Оформив покупку 1 шт. товару! (Залишок на складі: "
                        + stockSemaphore.availablePermits() + " шт.)");
                // Симуляція часу на оплату та пакування товару
                Thread.sleep(400);
            } catch (InterruptedException e) {
                System.err.println("[" + customerName + "] Помилка під час оформлення покупки: " + e.getMessage());
                // Відновлюємо статус переривання
                Thread.currentThread().interrupt();
            }
        } else {
            // Ситуація: покупець прийшов, але товару немає в наявності
            System.out.println("[" + customerName + "]  Хотів купити товар, але його немає в наявності!");
        }
    }

    // Метод додавання товару адміністратором
    public void restock(int amount) {
        if (!isOpen) {
            return;
        }
        // Додаємо нові дозволи в семафор (поповнюємо склад)
        stockSemaphore.release(amount);
        System.out.println("[АДМІНІСТРАТОР] Завіз партію товару: +" + amount + " шт. (Всього доступно: "
                + stockSemaphore.availablePermits() + " шт.)");
    }
}

// Задача покупця (реалізує Runnable)
class CustomerTask implements Runnable {
    private final Store store;
    private final String customerName;
    private final Random random = new Random();

    public CustomerTask(Store store, String customerName) {
        this.store = store;
        this.customerName = customerName;
    }

    @Override
    public void run() {
        // Покупець робить спроби замовити товар, поки магазин відчинений
        while (store.isOpen()) {
            store.buyProduct(customerName);

            try {
                // Пауза між спробами або покупками від 500 до 1200 мс
                Thread.sleep(500 + random.nextInt(700));
            } catch (InterruptedException e) {
                System.out.println("[" + customerName + "] Перервав покупки.");
                break;
            }
        }
    }
}

// Задача адміністратора (реалізує Runnable)
class AdminTask implements Runnable {
    private final Store store;
    private volatile boolean isRunning = true;
    private final Random random = new Random();

    public AdminTask(Store store) {
        this.store = store;
    }

    public void stopWorking() {
        this.isRunning = false;
    }

    @Override
    public void run() {
        while (isRunning && store.isOpen()) {
            try {
                // Адміністратор перевіряє склад кожні 1-1.5 секунди
                Thread.sleep(1000 + random.nextInt(500));

                if (store.isOpen()) {
                    int countToAdd = 1 + random.nextInt(2); // додає 1 або 2 шт.
                    store.restock(countToAdd);
                }
            } catch (InterruptedException e) {
                System.out.println("[АДМІНІСТРАТОР] Роботу постачальника завершено.");
                break;
            }
        }
    }
}

// Допоміжний потік для демонстрації станів потоку (Thread.State)
class ThreadStateMonitor implements Runnable {
    private final Thread targetThread;

    public ThreadStateMonitor(Thread targetThread) {
        this.targetThread = targetThread;
    }

    //
    @Override
    public void run() {
        try {
            // Кілька разів перевіряємо стан обраного потоку-покупця під час його життя
            for (int i = 0; i < 3; i++) {
                Thread.sleep(700);
                System.out.println("[Моніторинг стану] " + targetThread.getName()
                        + " активний стан: " + targetThread.getState());
            }
        } catch (InterruptedException e) {
            // Потік-демон завершується тихо
        }
    }
}