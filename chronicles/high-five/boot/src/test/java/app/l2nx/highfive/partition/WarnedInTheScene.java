/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

/**
 * Whoever calls a script catches what it throws, writes it down and goes on. Here a scene hears of it, and of every other
 * warning of the game.
 */
@Slf4j
final class WarnedInTheScene extends AbstractAppender implements AutoCloseable {
    private static final String GAME = "app.l2nx.highfive";

    private static WarnedInTheScene current;

    private final Set<String> expected = new LinkedHashSet<>();
    private final long thread = Thread.currentThread().threadId();
    private final List<String> warnings = new ArrayList<>();
    private final Logger root = (Logger) LogManager.getRootLogger();
    private final CountDownLatch read = new CountDownLatch(1);

    WarnedInTheScene() {
        super("warned in the scene", null, null, true, Property.EMPTY_ARRAY);
        start();
        root.addAppender(this);
        current = this;
    }

    @Override
    public void append(LogEvent event) {
        // The server beside the scene has threads of its own.
        if (event.getThreadId() != thread) {
            return;
        }
        if (event.getLoggerName().equals(log.getName())) {
            read.countDown();
            return;
        }
        if (event.getLevel().isMoreSpecificThan(Level.WARN)
                && ((event.getThrown() != null) || event.getLoggerName().startsWith(GAME))) {
            final StringWriter text = new StringWriter();
            if (event.getThrown() != null) {
                event.getThrown().printStackTrace(new PrintWriter(text));
            }
            warnings.add(event.getMessage().getFormattedMessage() + "\n" + event.getLoggerName() + "\n" + text);
        }
    }

    static void expect(String start) {
        current.expected.add(start);
    }

    void requireOnlyWhatWasExpected() {
        waitForTheLog();
        for (String start : expected) {
            if (!warnings.removeIf(warning -> warning.startsWith(start))) {
                throw new IllegalStateException("The scene was to warn: " + start);
            }
        }
        if (!warnings.isEmpty()) {
            throw new IllegalStateException("The scene has warned: " + String.join("\n", warnings));
        }
    }

    /** Another thread brings the lines here, in their order: after this one there are no more. */
    private void waitForTheLog() {
        log.info("The scene is over");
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
        root.removeAppender(this);
        stop();
    }
}
