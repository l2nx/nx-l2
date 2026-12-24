/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.login.boot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import app.l2nx.boot.LogQueues;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.function.BooleanSupplier;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.async.AsyncLoggerContext;
import org.apache.logging.log4j.core.config.Configurator;
import org.apache.logging.log4j.core.config.Property;
import org.apache.logging.log4j.status.StatusListener;
import org.apache.logging.log4j.status.StatusLogger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

/** The shipped configuration with a console that nobody reads. */
@Isolated("takes System.out away")
class LogQueuesTest {
    private static final int RING = 4_096;
    private static final int QUEUE = 16_384;
    private static final int FAILURES = 10;

    private final PrintStream stdout = System.out;
    private final CountDownLatch read = new CountDownLatch(1);
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    // What LogQueues says in the log of this test, a context of its own.
    private final List<String> told = new CopyOnWriteArrayList<>();
    private final AbstractAppender heard = new AbstractAppender("heard", null, null, true, Property.EMPTY_ARRAY) {
        @Override
        public void append(LogEvent event) {
            told.add(event.getMessage().getFormattedMessage());
        }
    };
    private final org.apache.logging.log4j.core.Logger logger =
            ((LoggerContext) LogManager.getContext(false)).getLogger(LogQueues.class.getName());
    // Those of the Spring contexts other tests keep: each would write its own line about a failure here.
    private final List<StatusListener> others = new ArrayList<>();
    private AsyncLoggerContext context;
    private LogQueues queues;

    @BeforeEach
    void startWithAConsoleThatStandsStill() throws Exception {
        System.setOut(new PrintStream(new OutputStream() {
            @Override
            public void write(int b) throws IOException {
                try {
                    read.await();
                } catch (InterruptedException e) {
                    throw new IOException(e);
                }
            }
        }));
        context = new AsyncLoggerContext(
                "log-queues", null, getClass().getResource("/log4j2-spring.xml").toURI());
        context.start();
        StatusLogger.getLogger().getListeners().forEach(others::add);
        others.forEach(StatusLogger.getLogger()::removeListener);
        queues = new LogQueues(context.getConfiguration());
        queues.bindTo(registry);
        heard.start();
        logger.addAppender(heard);
        Configurator.setLevel(LogQueues.class, Level.WARN);
    }

    @AfterEach
    void stop() {
        read.countDown();
        logger.removeAppender(heard);
        queues.destroy();
        others.forEach(StatusLogger.getLogger()::registerListener);
        context.stop();
        System.setOut(stdout);
    }

    @Test
    void log_shouldNotWait_whenTheConsoleStandsStill() {
        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> log(QUEUE + 2_000));

        assertThat(lost("Console")).isBetween(1_990.0, 2_000.0);
        assertThat(lost("Server")).as("the file has every line").isZero();
        assertThat(lost("all")).isZero();
    }

    @Test
    void item_shouldBeWritten_whileTheConsoleStandsStill() {
        final String line = "item " + UUID.randomUUID();

        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
            log(QUEUE + 2_000);
            context.getLogger("item").info(line);
            await(() -> contains(Path.of("log", "item.log"), line));
        });
    }

    @Test
    void tellLost_shouldWarnWithTheNumberOnce_whenTheLinesFlowAgain() {
        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
            log(QUEUE + 2_000);
            queues.tellLost();
            assertThat(told)
                    .as("Log4j says that the queue is full, the number waits until it moves")
                    .isNotEmpty()
                    .allMatch(line -> line.startsWith("Logging failed: Appender Console.queue"));

            read.countDown();
            awaitTheConsole();
            queues.tellLost();
            queues.tellLost();
            await(() -> told.stream().anyMatch(line -> line.contains("were lost")));
        });

        assertThat(told)
                .filteredOn(line -> line.contains("were lost"))
                .singleElement()
                .asString()
                .isEqualTo("%d log lines for Console were lost: it stood still until its queue was full"
                        .formatted((long) lost("Console")));
    }

    /** Or a full disk would log about itself for ever. */
    @Test
    void failures_shouldStayFew_whenADestinationFailsOnEveryLine() {
        System.setOut(new PrintStream(OutputStream.nullOutputStream()) {
            @Override
            public void write(byte[] bytes, int offset, int length) {
                throw new IllegalStateException("disk full");
            }
        });
        read.countDown();

        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
            log(1_000);
            awaitTheConsole();
            await(() -> !told.isEmpty());
        });

        assertThat(told).hasSizeLessThanOrEqualTo(FAILURES).allMatch(line -> line.startsWith("Logging failed: "));
    }

    /** Those of a rollover do not pass the limit that Log4j has for a line it cannot write. */
    @Test
    void failures_shouldStayFew_whenLog4jDoesNotLimitThem() {
        for (int i = 0; i < 1_000; i++) {
            StatusLogger.getLogger().error("Unable to roll file {}", i);
        }

        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> await(() -> told.size() >= FAILURES));
        assertThat(told).hasSize(FAILURES);
    }

    private void awaitTheConsole() throws InterruptedException {
        await(() -> registry.get(LogQueues.WAITING)
                        .tag("destination", "Console")
                        .gauge()
                        .value()
                == 0);
    }

    // No faster than the ring takes them, or it would lose some itself.
    private void log(int count) throws InterruptedException {
        final Logger lines = context.getLogger("app.l2nx.test");
        for (int i = 0; i < count; i++) {
            lines.info("line {}", i);
            if ((i % (RING / 4)) == 0) {
                awaitTheRing();
            }
        }
        awaitTheRing();
    }

    private void awaitTheRing() throws InterruptedException {
        await(() -> context.createRingBufferAdmin().getRemainingCapacity() == RING);
    }

    private double lost(String destination) {
        return registry.get(LogQueues.LOST)
                .tag("destination", destination)
                .functionCounter()
                .count();
    }

    private static void await(BooleanSupplier reached) throws InterruptedException {
        while (!reached.getAsBoolean()) {
            Thread.sleep(5);
        }
    }

    private static boolean contains(Path file, String line) {
        try {
            return Files.exists(file) && Files.readString(file).contains(line);
        } catch (IOException e) {
            return false;
        }
    }
}
