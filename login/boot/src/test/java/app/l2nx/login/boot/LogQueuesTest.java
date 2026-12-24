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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

/** The shipped configuration with a console that nobody reads. */
@Isolated("takes System.out away")
class LogQueuesTest {
    private static final int RING = 4_096;
    private static final int QUEUE = 16_384;

    private final PrintStream stdout = System.out;
    private final CountDownLatch read = new CountDownLatch(1);
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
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
        queues = new LogQueues(context.getConfiguration());
        queues.bindTo(registry);
    }

    @AfterEach
    void stop() {
        read.countDown();
        queues.destroy();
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
        final List<String> told = new CopyOnWriteArrayList<>();
        final AbstractAppender heard = new AbstractAppender("heard", null, null, true, Property.EMPTY_ARRAY) {
            @Override
            public void append(LogEvent event) {
                told.add(event.getMessage().getFormattedMessage());
            }
        };
        heard.start();
        final LoggerContext own = (LoggerContext) LogManager.getContext(false);
        final org.apache.logging.log4j.core.Logger logger = own.getLogger(LogQueues.class.getName());
        logger.addAppender(heard);
        Configurator.setLevel(LogQueues.class, Level.WARN);
        try {
            assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
                log(QUEUE + 2_000);
                queues.tellLost();
                assertThat(told)
                        .as("Log4j says that the queue is full, the number waits until it moves")
                        .isNotEmpty()
                        .allMatch(line -> line.startsWith("Logging failed: Appender Console.queue"));

                read.countDown();
                await(() -> registry.get(LogQueues.WAITING)
                                .tag("destination", "Console")
                                .gauge()
                                .value()
                        == 0);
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
        } finally {
            logger.removeAppender(heard);
        }
    }

    // No faster than the ring takes them, or it would lose some itself.
    private void log(int lines) throws InterruptedException {
        final Logger logger = context.getLogger("app.l2nx.test");
        for (int i = 0; i < lines; i++) {
            logger.info("line {}", i);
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
