import java.util.Random;
import java.util.concurrent.*;

public class Main {
    public static void main(String[] args) {
        System.out.println("=== СИМУЛЯЦІЯ РОБОТИ ІНТЕРНЕТ-МАГАЗИНУ (АСИНХРОННА ОБРОБКА) ===\n");

        // Початковий склад: 3 одиниці товару
        Store store = new Store(3);

        // Створюємо задачі для адміністратора та покупців (Runnable)
        AdminTask adminTask = new AdminTask(store);
        CustomerTask customer1Task = new CustomerTask(store, "Олександр");
        CustomerTask customer2Task = new CustomerTask(store, "Марія");
        CustomerTask customer3Task = new CustomerTask(store, "Дмитро");

        Thread adminThread = new Thread(adminTask, "Потік-Адміністратор");
        Thread customer1 = new Thread(customer1Task, "Потік-Олександр");
        Thread customer2 = new Thread(customer2Task, "Потік-Марія");
        Thread customer3 = new Thread(customer3Task, "Потік-Дмитро");

        // Відчиняємо магазин та запускаємо основні потоки
        store.openStore();

        adminThread.start();
        customer1.start();
        customer2.start();
        customer3.start();

        // Робочий день магазину триває 6 секунд
        try {
            Thread.sleep(6000);
        } catch (InterruptedException e) {
            System.err.println("[Система] Робочий день перервано: " + e.getMessage());
        }

        // Зачиняємо магазин
        store.closeStore();
        adminTask.stopWorking();

        // Чекаємо завершення потоків покупців та адміністратора
        try {
            adminThread.join();
            customer1.join();
            customer2.join();
            customer3.join();
        } catch (InterruptedException e) {
            System.err.println("[Система] Помилка очікування потоків: " + e.getMessage());
        }

        // Коректно закриваємо асинхронний пул потоків
        store.shutdownAsyncServices();

        System.out.println("\n=== РОБОЧИЙ ДЕНЬ ЗАВЕРШЕНО. УСІ СЕРВІСИ ЗУПИНЕНО ===");
    }
}

// Клас інтернет-магазину з асинхронними сервісами оплати, чеків та доставки
class Store {
    private final Semaphore stockSemaphore;
    private volatile boolean isOpen = false;
    private final Random random = new Random();

    // Пул потоків для виконання фонових асинхронних задач (оплата, кур'єр, чек)
    private final ExecutorService asyncExecutor = Executors.newCachedThreadPool();

    public Store(int initialStock) {
        this.stockSemaphore = new Semaphore(initialStock, true);
    }

    public boolean isOpen() {
        return isOpen;
    }

    public void openStore() {
        this.isOpen = true;
        System.out.println("[МАГАЗИН] Двері відчинено! В наявності товару: "
                + stockSemaphore.availablePermits() + " шт.\n");
    }

    public void closeStore() {
        this.isOpen = false;
        System.out.println("\n[МАГАЗИН] Робочі години минули! Нові замовлення не приймаються.");
    }

    public void shutdownAsyncServices() {
        asyncExecutor.shutdown();
        try {
            if (!asyncExecutor.awaitTermination(3, TimeUnit.SECONDS)) {
                asyncExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            asyncExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    // Головний метод оформлення замовлення
    public void processOrder(String customerName) {
        if (!isOpen) {
            System.out.println("[" + customerName + "] Відмова: магазин вже зачинений.");
            return;
        }

        // Перевіряємо наявність товару через семафор
        if (!stockSemaphore.tryAcquire()) {
            System.out.println("[" + customerName + "] Товару немає в наявності на складі.");
            return;
        }

        int orderId = 1000 + random.nextInt(9000);
        System.out.println("[" + customerName + "] Товар зарезервовано (Замовлення #" + orderId
                + "). Залишок на складі: " + stockSemaphore.availablePermits() + " шт.");

        // 1. Асинхронний запит до платіжного шлюзу (Callable повертає токен або кидає
        // виняток)
        Future<String> paymentFuture = asyncExecutor.submit(() -> {
            Thread.sleep(1000 + random.nextInt(1000)); // Імітація відповіді банку (1-2 сек)
            if (random.nextInt(100) < 25) { // 25% ймовірність відмови банку
                throw new IllegalStateException("Банк відхилив платіж (недостатньо коштів)");
            }
            return "PAY-TOKEN-" + (10000 + random.nextInt(89999));
        });

        // 2. Асинхронний пошук та бронювання кур'єра в радіусі покупця
        Future<String> courierFuture = asyncExecutor.submit(() -> {
            Thread.sleep(800 + random.nextInt(900)); // Пошук у службі доставки
            String[] couriers = { "Андрій (0.8 км)", "Сергій (1.5 км)", "Олена (1.1 км)" };
            return couriers[random.nextInt(couriers.length)];
        });

        // 3. Асинхронна підготовка фіскального чека паралельно з оплатою
        Future<String> receiptFuture = asyncExecutor.submit(() -> {
            Thread.sleep(600); // Формування фіскальних даних
            return "Фіскальний чек №" + orderId + " (Сума: 1450 грн)";
        });

        try {
            // Поки триває оплата та пошук кур'єра, потік не блокується намертво, а
            // перевіряє статус через isDone()
            while (!paymentFuture.isDone() || !courierFuture.isDone()) {
                System.out.println("[" + customerName + " | #" + orderId + "] Обробка у фоні... "
                        + "Оплата готова: " + paymentFuture.isDone()
                        + ", Кур'єр знайдений: " + courierFuture.isDone());
                Thread.sleep(500);
            }

            // Отримуємо результат оплати (якщо банк відмовив — потрапимо у блок
            // ExecutionException)
            String paymentToken = paymentFuture.get();

            // Якщо оплата пройшла успішно — забираємо дані кур'єра та фіскального чека
            String assignedCourier = courierFuture.get();
            String fiscalReceipt = receiptFuture.get();

            if (paymentFuture.isDone() && receiptFuture.isDone()) {
                System.out.println("[" + customerName + " | #" + orderId + "] УСПІХ! Оплачено (" + paymentToken + "). "
                        + "Призначено кур'єра: " + assignedCourier + ". "
                        + fiscalReceipt + " надіслано клієнту на Email/Viber.");
            }

        } catch (ExecutionException e) {
            // Банк повернув помилку оплати: скасовуємо супутні асинхронні задачі
            courierFuture.cancel(true);
            receiptFuture.cancel(true);

            // Повертаємо зарезервований товар назад на склад
            stockSemaphore.release();

            System.out.println("[" + customerName + " | #" + orderId + "] ПОМИЛКА ОПЛАТИ: "
                    + e.getCause().getMessage()
                    + ". Пошук кур'єра скасовано (isCancelled=" + courierFuture.isCancelled()
                    + "), чек скасовано (isCancelled=" + receiptFuture.isCancelled()
                    + "). Товар повернуто на склад.");

        } catch (InterruptedException e) {
            paymentFuture.cancel(true);
            courierFuture.cancel(true);
            receiptFuture.cancel(true);
            stockSemaphore.release();
            Thread.currentThread().interrupt();
        }
    }

    // Поповнення складу адміністратором
    public void restock(int amount) {
        if (!isOpen) {
            return;
        }
        stockSemaphore.release(amount);
        System.out.println("[АДМІНІСТРАТОР] Додав товар на сайт: +" + amount
                + " шт. (Всього в наявності: " + stockSemaphore.availablePermits() + " шт.)");
    }
}

// Потік покупця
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
        while (store.isOpen()) {
            store.processOrder(customerName);
            try {
                Thread.sleep(700 + random.nextInt(800));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }
}

// Потік адміністратора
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
                Thread.sleep(1500 + random.nextInt(700));
                if (store.isOpen()) {
                    store.restock(1 + random.nextInt(2));
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }
}