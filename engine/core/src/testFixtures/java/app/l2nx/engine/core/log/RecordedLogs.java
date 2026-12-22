/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.log;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.LoggerFactory;

/**
 * What a logger writes until it is closed. Tests run in parallel and share the loggers, so the events of others are among
 * them and come while the list is read: a test looks for its own by an id, a thread or a text.
 */
public final class RecordedLogs extends AppenderBase<ILoggingEvent> implements AutoCloseable {
    private final Logger logger;
    private final List<ILoggingEvent> events = new CopyOnWriteArrayList<>();

    private RecordedLogs(Logger logger) {
        this.logger = logger;
    }

    public static RecordedLogs of(Class<?> logging) {
        return of(logging.getName());
    }

    public static RecordedLogs of(String loggerName) {
        final RecordedLogs logs = new RecordedLogs((Logger) LoggerFactory.getLogger(loggerName));
        logs.start();
        logs.logger.addAppender(logs);
        return logs;
    }

    @Override
    protected void append(ILoggingEvent event) {
        // An event takes the name of its thread when it is first read, which another test may do.
        event.prepareForDeferredProcessing();
        events.add(event);
    }

    public List<ILoggingEvent> events() {
        return events;
    }

    @Override
    public void close() {
        logger.detachAppender(this);
        stop();
    }
}
