/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.password;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class BoundedPasswordEncoderTest {
    private static final int LIMIT = 2;
    private static final int CALLERS = 5;
    private static final String STORED = "stored";

    private final MeterRegistry registry = new SimpleMeterRegistry();
    private final BlockingEncoder delegate = new BlockingEncoder();
    private final PasswordHashing hashing = new PasswordHashing(
            PasswordProperties.builder()
                    .maxConcurrentHashes(LIMIT)
                    .maxQueuedHashes(CALLERS - LIMIT)
                    .build(),
            registry);
    private final PasswordEncoder encoder = new BoundedPasswordEncoder(delegate, hashing);

    @AfterEach
    void stopTheThreads() {
        hashing.close();
    }

    @Nested
    class Encode {
        @Test
        void encode_shouldRunAtMostTheLimit_whenMoreCallersHash() throws Exception {
            assertBounded(encoder -> encoder.encode("secret"));
        }
    }

    @Nested
    class Matches {
        @Test
        void matches_shouldRunAtMostTheLimit_whenMoreCallersHash() throws Exception {
            assertBounded(encoder -> encoder.matches("secret", STORED));
        }
    }

    @Nested
    class UpgradeEncoding {
        @Test
        void upgradeEncoding_shouldNotWait_whenEverySlotIsHeld() throws Exception {
            final List<Thread> holders = start(LIMIT, encoder -> encoder.encode("secret"));
            assertThat(delegate.entered.await(5, TimeUnit.SECONDS)).isTrue();

            final boolean actual =
                    assertTimeoutPreemptively(Duration.ofSeconds(5), () -> encoder.upgradeEncoding(STORED));

            assertThat(actual).isTrue();
            delegate.release.countDown();
            join(holders);
        }
    }

    @Nested
    class Order {
        @Test
        void execute_shouldTakeThemInTheOrderTheyCame() throws Exception {
            final List<Integer> order = new CopyOnWriteArrayList<>();
            final CompletableFuture<Void> free = new CompletableFuture<>();
            try (PasswordHashing one = new PasswordHashing(
                    PasswordProperties.builder()
                            .maxConcurrentHashes(1)
                            .maxQueuedHashes(CALLERS)
                            .build(),
                    new SimpleMeterRegistry())) {
                one.execute(free::join);
                for (int caller = 0; caller < CALLERS; caller++) {
                    final int number = caller;
                    one.execute(() -> order.add(number));
                }
                free.complete(null);
            }

            assertThat(order).containsExactly(0, 1, 2, 3, 4);
        }
    }

    @Nested
    class Refusal {
        @Test
        void encode_shouldRefuseAtOnce_whenTheQueueIsFull() throws Exception {
            final List<Thread> callers = start(CALLERS, encoder -> encoder.encode("secret"));
            awaitQueued(CALLERS - LIMIT);

            assertThatThrownBy(() -> encoder.encode("secret")).isInstanceOf(PasswordHashRefusedException.class);

            delegate.release.countDown();
            join(callers);
            assertThat(delegate.finished.get()).isEqualTo(CALLERS);
        }
    }

    @Nested
    class Failure {
        @Test
        void matches_shouldThrowWhatTheEncoderThrows() {
            final PasswordEncoder failing = new BoundedPasswordEncoder(PasswordAutoConfiguration.argon2id(), hashing);

            assertThatThrownBy(() -> failing.matches("secret", "{sha1}5en6G6MezRroT3XKqkdPOmY/BfQ="))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    private void assertBounded(Consumer<PasswordEncoder> hash) throws Exception {
        final List<Thread> callers = start(CALLERS, hash);
        assertThat(delegate.entered.await(5, TimeUnit.SECONDS)).isTrue();
        awaitQueued(CALLERS - LIMIT);

        assertThat(delegate.running.get()).isEqualTo(LIMIT);
        delegate.release.countDown();
        join(callers);
        assertThat(delegate.maxRunning.get()).isEqualTo(LIMIT);
        assertThat(delegate.finished.get()).isEqualTo(CALLERS);
        assertThat(registry.get("executor.idle")
                        .tag("name", "l2nx-password")
                        .timer()
                        .count())
                .isEqualTo(CALLERS);
    }

    private List<Thread> start(int count, Consumer<PasswordEncoder> hash) {
        final List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            threads.add(Thread.ofVirtual().start(() -> hash.accept(encoder)));
        }
        return threads;
    }

    /** Polls the queue gauge with a deadline: the queue offers no wait for a length. */
    private void awaitQueued(int expected) {
        final long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while ((queued() != expected) && (System.nanoTime() < deadline)) {
            Thread.onSpinWait();
        }
        assertThat(queued()).isEqualTo(expected);
    }

    private double queued() {
        return registry.get("executor.queued")
                .tag("name", "l2nx-password")
                .gauge()
                .value();
    }

    private static void join(List<Thread> threads) throws InterruptedException {
        for (Thread thread : threads) {
            assertThat(thread.join(Duration.ofSeconds(5))).isTrue();
        }
    }

    private static final class BlockingEncoder implements PasswordEncoder {
        private final CountDownLatch entered = new CountDownLatch(LIMIT);
        private final CountDownLatch release = new CountDownLatch(1);
        private final AtomicInteger running = new AtomicInteger();
        private final AtomicInteger maxRunning = new AtomicInteger();
        private final AtomicInteger finished = new AtomicInteger();

        @Override
        public String encode(CharSequence rawPassword) {
            hold();
            return STORED;
        }

        @Override
        public boolean matches(CharSequence rawPassword, String encodedPassword) {
            hold();
            return true;
        }

        @Override
        public boolean upgradeEncoding(String encodedPassword) {
            return true;
        }

        private void hold() {
            maxRunning.accumulateAndGet(running.incrementAndGet(), Math::max);
            entered.countDown();
            try {
                assertThat(release.await(5, TimeUnit.SECONDS)).isTrue();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            } finally {
                running.decrementAndGet();
                finished.incrementAndGet();
            }
        }
    }
}
