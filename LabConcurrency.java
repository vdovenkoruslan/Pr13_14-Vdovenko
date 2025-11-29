import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;

public class LabConcurrency {

    static final int SIZE = 50_000_000;
    static final int THREADS = 4;
    static int[] arr = new int[SIZE];

    // Змінні для Task 2
    static long count = 0;
    static AtomicLong atomicCount = new AtomicLong(0);
    static final Object lockObj = new Object();
    static final ReentrantLock reentrantLock = new ReentrantLock();

    // Ресурси для Deadlock
    static final Object res1 = new Object();
    static final Object res2 = new Object();

    public static void main(String[] args) throws Exception {
        Arrays.fill(arr, 1);

        // --- 1. Паралельні обчислення ---
        System.out.println("=== Task 1: Parallel Sum ===");
        
        // Single thread
        long start = System.currentTimeMillis();
        long sum = 0;
        for (int i : arr) sum += i;
        System.out.println("Single thread time: " + (System.currentTimeMillis() - start) + " ms");

        // Multi thread
        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        List<Future<Long>> results = new ArrayList<>();
        int part = SIZE / THREADS;

        start = System.currentTimeMillis();
        for (int i = 0; i < THREADS; i++) {
            final int from = i * part;
            final int to = (i == THREADS - 1) ? SIZE : (i + 1) * part;
            results.add(executor.submit(() -> {
                long s = 0;
                for (int j = from; j < to; j++) s += arr[j];
                return s;
            }));
        }

        long totalSum = 0;
        for (Future<Long> f : results) totalSum += f.get();
        
        System.out.println("Parallel time: " + (System.currentTimeMillis() - start) + " ms");
        System.out.println("Sum check: " + totalSum);
        executor.shutdown();

        // Висновок: Паралельне виконання на великому масиві швидше, бо навантаження розбивається на ядра процесора.


        // --- 2. Race Condition & Fixes ---
        System.out.println("\n=== Task 2: Race Condition ===");
        
        // Race condition demo
        count = 0;
        runThreads(() -> { for(int i=0; i<100000; i++) count++; });
        System.out.println("Unsafe count (Race Condition): " + count);

        // Synchronized
        count = 0;
        start = System.currentTimeMillis();
        runThreads(() -> {
            for(int i=0; i<100000; i++) {
                synchronized(lockObj) { count++; }
            }
        });
        System.out.println("Synchronized time: " + (System.currentTimeMillis() - start) + " ms. Count: " + count);

        // ReentrantLock
        // Вибрав ReentrantLock, бо він гнучкіший за synchronized (можна перевіряти лок, робити таймаути), хоча тут це оверхед.
        count = 0;
        start = System.currentTimeMillis();
        runThreads(() -> {
            for(int i=0; i<100000; i++) {
                reentrantLock.lock();
                try { count++; } finally { reentrantLock.unlock(); }
            }
        });
        System.out.println("ReentrantLock time: " + (System.currentTimeMillis() - start) + " ms. Count: " + count);

        // Atomic
        atomicCount.set(0);
        start = System.currentTimeMillis();
        runThreads(() -> { for(int i=0; i<100000; i++) atomicCount.incrementAndGet(); });
        System.out.println("Atomic time: " + (System.currentTimeMillis() - start) + " ms. Count: " + atomicCount.get());

        // Висновок: Atomic найшвидший для простих операцій (+/-), бо використовує CAS інструкції процесора і не блокує потоки повністю.


        // --- 3. Deadlock ---
        System.out.println("\n=== Task 3: Deadlock ===");
        
        // З дедлоком
        Thread t1 = new Thread(() -> doLock(res1, res2, "T1"));
        Thread t2 = new Thread(() -> doLock(res2, res1, "T2")); // Зворотний порядок -> дедлок
        
        System.out.println("Starting deadlock simulation...");
        t1.start(); t2.start();
        t1.join(500); t2.join(500); // Чекаємо трохи
        
        if (t1.isAlive()) {
            System.out.println("Deadlock detected! Stopping threads.");
            t1.stop(); t2.stop(); // Deprecated, але для лаби ок щоб вбити завислі потоки
        }

        // Без дедлока (фікс)
        System.out.println("Running fixed version...");
        t1 = new Thread(() -> doLock(res1, res2, "T1"));
        t2 = new Thread(() -> doLock(res1, res2, "T2")); // Однаковий порядок -> ок
        
        start = System.currentTimeMillis();
        t1.start(); t2.start();
        t1.join(); t2.join();
        System.out.println("Fixed version finished in " + (System.currentTimeMillis() - start) + " ms");
        
        // Висновок: Дедлок виникає через різний порядок захвату ресурсів. Лікується встановленням єдиного порядку блокування (спочатку А, потім Б).
    }

    // Хелпер для запуску потоків
    static void runThreads(Runnable task) throws InterruptedException {
        Thread[] pool = new Thread[THREADS];
        for(int i=0; i<THREADS; i++) {
            pool[i] = new Thread(task);
            pool[i].start();
        }
        for(Thread t : pool) t.join();
    }

    // Метод для дедлоку
    static void doLock(Object lock1, Object lock2, String name) {
        synchronized(lock1) {
            try { Thread.sleep(10); } catch(Exception e){}
            synchronized(lock2) {
                // Critical section
            }
        }
    }
}