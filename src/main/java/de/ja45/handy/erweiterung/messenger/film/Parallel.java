package de.ja45.handy.erweiterung.messenger.film;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;

/** Teilt Rechenarbeit für Videobilder auf wenige eigene Threads auf (nie auf alle Kerne: Minecraft soll flüssig bleiben). */
final class Parallel {
    static final int THREADS = Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() / 2));
    private static final ExecutorService POOL;

    static {
        AtomicInteger nr = new AtomicInteger();
        ThreadPoolExecutor p = new ThreadPoolExecutor(THREADS, THREADS, 10, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> {
            Thread t = new Thread(r, "HandyMod-Video-" + nr.incrementAndGet());
            t.setDaemon(true);
            t.setPriority(Thread.NORM_PRIORITY - 1);
            return t;
        });
        p.allowCoreThreadTimeOut(true);
        POOL = p;
    }

    private Parallel() {
    }

    /** Führt {@code f} für 0 bis n-1 aus und wartet, bis alles fertig ist. Der aufrufende Thread arbeitet mit. */
    static void tun(int n, IntConsumer f) {
        if (n <= 1 || THREADS <= 1) {
            for (int i = 0; i < n; i++) {
                f.accept(i);
            }
            return;
        }
        AtomicInteger naechster = new AtomicInteger();
        int helfer = Math.min(n - 1, THREADS);
        CountDownLatch fertig = new CountDownLatch(helfer);
        RuntimeException[] fehler = new RuntimeException[1];
        Runnable arbeit = () -> {
            int i;
            while ((i = naechster.getAndIncrement()) < n) {
                try {
                    f.accept(i);
                } catch (RuntimeException e) {
                    fehler[0] = e;
                }
            }
        };
        for (int i = 0; i < helfer; i++) {
            POOL.execute(() -> {
                try {
                    arbeit.run();
                } finally {
                    fertig.countDown();
                }
            });
        }
        arbeit.run();
        boolean unterbrochen = false;
        while (true) {
            try {
                fertig.await();
                break;
            } catch (InterruptedException e) {
                unterbrochen = true;
            }
        }
        if (unterbrochen) {
            Thread.currentThread().interrupt();
        }
        if (fehler[0] != null) {
            throw fehler[0];
        }
    }
}
