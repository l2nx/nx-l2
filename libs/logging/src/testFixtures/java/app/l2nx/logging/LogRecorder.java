/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.logging;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.platform.launcher.LauncherSession;
import org.junit.platform.launcher.LauncherSessionListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The one appender of {@link RecordedLogs}. JUnit has it attached before the first test, while nothing else runs: an
 * appender added while another thread logs may never be called (qos-ch/logback#1098), and a thread that asks for a logger
 * while Logback starts gets a substitute.
 */
public final class LogRecorder extends AppenderBase<ILoggingEvent> implements LauncherSessionListener {
    private static final List<RecordedLogs> RECORDINGS = new CopyOnWriteArrayList<>();

    static void add(RecordedLogs logs) {
        if (root().getAppender(LogRecorder.class.getName()) == null) {
            throw new IllegalStateException("The recorder of the tests is not attached: Logback was configured anew");
        }
        RECORDINGS.add(logs);
    }

    static void remove(RecordedLogs logs) {
        RECORDINGS.remove(logs);
    }

    @Override
    public void launcherSessionOpened(LauncherSession session) {
        setName(LogRecorder.class.getName());
        start();
        root().addAppender(this);
    }

    private static ch.qos.logback.classic.Logger root() {
        return ((LoggerContext) LoggerFactory.getILoggerFactory()).getLogger(Logger.ROOT_LOGGER_NAME);
    }

    @Override
    protected void append(ILoggingEvent event) {
        // An event takes the name of its thread when it is first read, which another test may do.
        event.prepareForDeferredProcessing();
        RECORDINGS.forEach(logs -> logs.offer(event));
    }
}
