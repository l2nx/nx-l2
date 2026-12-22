/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.logging;

import ch.qos.logback.classic.spi.ILoggingEvent;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * What a logger and those below it write until it is closed. Tests run in parallel and share the loggers, so the events of
 * others are among them and come while the list is read: a test looks for its own by an id, a thread or a text.
 */
public final class RecordedLogs implements AutoCloseable {
    private final String logger;
    private final List<ILoggingEvent> events = new CopyOnWriteArrayList<>();

    private RecordedLogs(String logger) {
        this.logger = logger;
    }

    public static RecordedLogs of(Class<?> logging) {
        return of(logging.getName());
    }

    public static RecordedLogs of(String loggerName) {
        final RecordedLogs logs = new RecordedLogs(loggerName);
        LogRecorder.add(logs);
        return logs;
    }

    void offer(ILoggingEvent event) {
        final String name = event.getLoggerName();
        if (name.startsWith(logger) && ((name.length() == logger.length()) || (name.charAt(logger.length()) == '.'))) {
            events.add(event);
        }
    }

    public List<ILoggingEvent> events() {
        return events;
    }

    @Override
    public void close() {
        LogRecorder.remove(this);
    }
}
