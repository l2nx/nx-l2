/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.time.fixture;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URL;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinTask;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.LockSupport;

public final class ForbiddenBlockingWork {
    private ForbiddenBlockingWork() {}

    public static final class Sleep {
        void pause() throws InterruptedException {
            Thread.sleep(1000);
        }
    }

    public static final class TimeUnitSleep {
        void pause() throws InterruptedException {
            TimeUnit.SECONDS.sleep(1);
        }
    }

    public static final class ConditionAwait {
        boolean pause(Condition condition) throws InterruptedException {
            return condition.await(1, TimeUnit.SECONDS);
        }
    }

    public static final class BarrierAwait {
        void pause(CyclicBarrier barrier) throws InterruptedException, BrokenBarrierException {
            barrier.await();
        }
    }

    public static final class QueueTake {
        Object pause(LinkedBlockingQueue<?> queue) throws InterruptedException {
            return queue.take();
        }
    }

    public static final class QueuePut {
        void pause(BlockingQueue<Object> queue) throws InterruptedException {
            queue.put("work");
        }
    }

    public static final class ExecutorAwait {
        boolean pause(ExecutorService executor) throws InterruptedException {
            return executor.awaitTermination(1, TimeUnit.SECONDS);
        }
    }

    public static final class ProcessWait {
        int pause(Process process) throws InterruptedException {
            return process.waitFor();
        }
    }

    public static final class MonitorWait {
        synchronized void pause() throws InterruptedException {
            wait(1000);
        }
    }

    public static final class MonitorWaitForever {
        void pause(Object monitor) throws InterruptedException {
            synchronized (monitor) {
                monitor.wait();
            }
        }
    }

    public static final class ThreadJoin {
        void pause(Thread thread) throws InterruptedException {
            thread.join();
        }
    }

    public static final class Park {
        void pause() {
            LockSupport.parkNanos(1000);
        }
    }

    public static final class LatchAwait {
        boolean pause(CountDownLatch latch) throws InterruptedException {
            return latch.await(1, TimeUnit.SECONDS);
        }
    }

    public static final class SemaphoreAcquire {
        void pause(Semaphore semaphore) {
            semaphore.acquireUninterruptibly();
        }
    }

    public static final class FutureGet {
        Object pause(Future<?> future) throws InterruptedException, ExecutionException {
            return future.get();
        }
    }

    public static final class ScheduledFutureGet {
        Object pause(ScheduledFuture<?> future) throws InterruptedException, ExecutionException, TimeoutException {
            return future.get(1, TimeUnit.SECONDS);
        }
    }

    public static final class ForkJoinTaskJoin {
        Object pause(ForkJoinTask<?> task) {
            return task.join();
        }
    }

    public static final class ForkJoinPoolInvoke {
        Object pause(ForkJoinPool pool, ForkJoinTask<?> task) {
            return pool.invoke(task);
        }
    }

    public static final class HostLookup {
        Object pause(String host) throws UnknownHostException {
            return InetAddress.getByName(host);
        }
    }

    public static final class OpenedUrl {
        Object pause(URL url) throws IOException {
            return url.openStream();
        }
    }

    public static final class NewSocket {
        Object pause(String host) throws IOException {
            return new Socket(host, 80);
        }
    }

    public static final class HttpRequestSent {
        Object pause(HttpClient client, HttpRequest request) throws IOException, InterruptedException {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    public static final class CompletableFutureJoin {
        Object pause(CompletableFuture<?> future) {
            return future.join();
        }
    }
}
