/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

/** What the handlers of the scripts throw: their guard catches it and only writes it down. */
final class ScriptFailures extends AbstractAppender implements AutoCloseable {
    private static final String ASKED = "The recorder asks what has failed";

    private record Failure(String line, Throwable thrown) {}

    private final Logger guard = (Logger) LogManager.getLogger("app.l2nx.highfive.script.ScriptGuard");
    private final List<Failure> failures = new ArrayList<>();
    private volatile CountDownLatch read;

    ScriptFailures() {
        super("script failures", null, null, true, Property.EMPTY_ARRAY);
        start();
        guard.addAppender(this);
    }

    @Override
    public void append(LogEvent event) {
        final String line = event.getMessage().getFormattedMessage();
        if (line.equals(ASKED)) {
            read.countDown();
        } else {
            failures.add(new Failure(line, event.getThrown()));
        }
    }

    Throwable lastOf(String script) {
        waitForTheLog();
        return failures.stream()
                .filter(failure -> failure.line().contains(script))
                .map(Failure::thrown)
                .reduce((_, later) -> later)
                .orElseThrow(() -> new IllegalStateException("The guard has written nothing of " + script));
    }

    /** Another thread brings the lines here, in their order: after this one there are no more. */
    private void waitForTheLog() {
        read = new CountDownLatch(1);
        guard.info(ASKED);
        try {
            if (!read.await(1, TimeUnit.MINUTES)) {
                throw new IllegalStateException("The log stands still");
            }
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void close() {
        guard.removeAppender(this);
        stop();
    }
}
