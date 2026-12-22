/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.logging;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.spi.ILoggingEvent;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

class RecordedLogsTest {
    private static final String SHARED = "app.l2nx.logging.shared";

    @Test
    void of_shouldRecordEveryLine_whileAnotherThreadLogs() throws InterruptedException {
        final Logger logger = LoggerFactory.getLogger(SHARED);
        final AtomicBoolean running = new AtomicBoolean(true);
        // A level that is written: the other thread goes through the appenders all the time.
        final Thread other = Thread.ofPlatform().start(() -> {
            while (running.get()) {
                logger.error("noise");
            }
        });
        int lost = 0;
        try {
            for (int i = 0; i < 2_000; i++) {
                try (RecordedLogs logs = RecordedLogs.of(SHARED)) {
                    logger.error("mine {}", i);
                    if (logs.events().stream()
                            .map(ILoggingEvent::getFormattedMessage)
                            .noneMatch(("mine " + i)::equals)) {
                        lost++;
                    }
                }
            }
        } finally {
            running.set(false);
            other.join();
        }

        assertThat(lost).isZero();
    }

    @Test
    void of_shouldTakeTheLoggersBelow_andNoOthers() {
        try (RecordedLogs logs = RecordedLogs.of("app.l2nx.logging.parent")) {
            LoggerFactory.getLogger("app.l2nx.logging.parent.Child").error("below");
            LoggerFactory.getLogger("app.l2nx.logging.parents").error("beside");

            assertThat(logs.events())
                    .extracting(ILoggingEvent::getFormattedMessage)
                    .containsExactly("below");
        }
    }
}
