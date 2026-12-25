/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Configurator;
import org.apache.logging.log4j.core.config.Property;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

/** The thread of the log is busy with an earlier line while the scene warns and ends. */
@Isolated("holds back the log of the whole JVM")
class WarnedInTheSceneTest {
    private static final String EARLIER = "an earlier line";

    private final Logger root = (Logger) LogManager.getRootLogger();
    private final Level level = root.getLevel();
    private final CountDownLatch free = new CountDownLatch(1);
    private final AbstractAppender busy = new AbstractAppender("busy", null, null, true, Property.EMPTY_ARRAY) {
        @Override
        public void append(LogEvent event) {
            if (event.getMessage().getFormattedMessage().equals(EARLIER)) {
                try {
                    free.await();
                } catch (InterruptedException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
    };

    @BeforeEach
    void holdTheLog() {
        Configurator.setRootLevel(Level.INFO);
        busy.start();
        root.addAppender(busy);
        root.info(EARLIER);
        CompletableFuture.delayedExecutor(500, TimeUnit.MILLISECONDS).execute(free::countDown);
    }

    @AfterEach
    void restore() {
        free.countDown();
        root.removeAppender(busy);
        busy.stop();
        Configurator.setRootLevel(level);
    }

    @Test
    void requireOnlyWhatWasExpected_shouldFindTheExpectedWarning_howeverLateTheLogIs() {
        try (WarnedInTheScene warned = new WarnedInTheScene()) {
            WarnedInTheScene.expect("the seller");
            LogManager.getLogger(WarnedInTheSceneTest.class).warn("the seller was refused");

            assertThatCode(warned::requireOnlyWhatWasExpected).doesNotThrowAnyException();
        }
    }

    @Test
    void requireOnlyWhatWasExpected_shouldRefuseAnotherWarning_howeverLateTheLogIs() {
        try (WarnedInTheScene warned = new WarnedInTheScene()) {
            LogManager.getLogger(WarnedInTheSceneTest.class).warn("a script has failed");

            assertThatIllegalStateException()
                    .isThrownBy(warned::requireOnlyWhatWasExpected)
                    .withMessageContaining("a script has failed");
        }
    }
}
