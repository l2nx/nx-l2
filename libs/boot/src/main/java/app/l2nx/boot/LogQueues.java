/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot;

import io.github.bucket4j.Bucket;
import io.micrometer.core.instrument.FunctionCounter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.core.appender.AsyncAppender;
import org.apache.logging.log4j.core.appender.CountingNoOpAppender;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.status.StatusData;
import org.apache.logging.log4j.status.StatusListener;
import org.apache.logging.log4j.status.StatusLogger;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Watches the queues in front of the console and the log files, {@code <destination>.queue} in
 * {@code log4j2-spring.xml}: what a full one loses goes to {@code <destination>.lost}, which only counts. The ring before
 * them all loses by {@link LoseWhenFull}.
 */
@Slf4j
public class LogQueues implements MeterBinder, DisposableBean {
    public static final String LOST = "l2nx.log.lost";
    public static final String WAITING = "l2nx.log.waiting";

    private static final String QUEUE = ".queue";

    private final List<Destination> destinations;
    private final StatusListener status = new ToTheLog();
    // Read and written by the scheduled check only.
    private long told;

    /** @param configuration one without such queues, as an operator may bring, has nothing to watch */
    public LogQueues(Configuration configuration) {
        destinations = configuration.getAppenders().values().stream()
                .filter(appender -> appender.getName().endsWith(QUEUE))
                .map(AsyncAppender.class::cast)
                .map(queue -> {
                    final String name =
                            queue.getName().substring(0, queue.getName().length() - QUEUE.length());
                    return new Destination(name, queue, configuration.getAppender(name + ".lost"));
                })
                .toList();
        StatusLogger.getLogger().registerListener(status);
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        for (Destination destination : destinations) {
            FunctionCounter.builder(LOST, destination.lost, CountingNoOpAppender::getCount)
                    .description("Log lines lost because their destination stood still and its queue was full")
                    .tag("destination", destination.name)
                    .register(registry);
            Gauge.builder(WAITING, destination.queue, AsyncAppender::getQueueSize)
                    .description("Log lines that wait for their destination")
                    .tag("destination", destination.name)
                    .register(registry);
        }
        FunctionCounter.builder(LOST, this, _ -> LoseWhenFull.lost())
                .description("Log lines lost because the ring in front of all destinations was full")
                .tag("destination", "all")
                .register(registry);
    }

    @Scheduled(fixedDelay = 10, timeUnit = TimeUnit.SECONDS)
    public void tellLost() {
        for (Destination destination : destinations) {
            final long lost = destination.lost.getCount();
            // Told once the lines flow again, or the message would wait behind the others.
            if ((lost > destination.told) && (destination.queue.getQueueRemainingCapacity() > 0)) {
                log.warn(
                        "{} log lines for {} were lost: it stood still until its queue was full",
                        lost - destination.told,
                        destination.name);
                destination.told = lost;
            }
        }
        final long lost = LoseWhenFull.lost();
        if (lost > told) {
            log.warn("{} log lines were lost: more came at once than the ring holds", lost - told);
            told = lost;
        }
    }

    @Override
    public void destroy() {
        StatusLogger.getLogger().removeListener(status);
    }

    private static final class Destination {
        private final String name;
        private final AsyncAppender queue;
        private final CountingNoOpAppender lost;
        // Read and written by the scheduled check only.
        private long told;

        private Destination(String name, AsyncAppender queue, CountingNoOpAppender lost) {
            this.name = name;
            this.queue = queue;
            this.lost = lost;
        }
    }

    /**
     * The failures of Log4j itself, such as a file that cannot be written. It prints them on the thread that meets them,
     * and that one would stand with the console. The line about a failure goes to the same files and may fail again, and
     * Log4j limits only some of its failures, those of a rollover not: so there are ten lines a minute at most.
     */
    private static final class ToTheLog implements StatusListener {
        private final Bucket lines = Bucket.builder()
                .addLimit(limit -> limit.capacity(10).refillIntervally(10, Duration.ofMinutes(1)))
                .build();

        @Override
        public void log(StatusData data) {
            if (!lines.tryConsume(1)) {
                return;
            }
            log.error("Logging failed: {}", data.getMessage().getFormattedMessage(), data.getThrowable());
        }

        @Override
        public Level getStatusLevel() {
            return Level.ERROR;
        }

        @Override
        public void close() {}
    }
}
