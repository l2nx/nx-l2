/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.logging;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.Configurator;
import ch.qos.logback.classic.spi.ConfiguratorRank;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The one appender of {@link RecordedLogs}, attached while Logback starts, before any thread can log. An appender added
 * while another thread logs may never be called (qos-ch/logback#1098).
 */
@ConfiguratorRank(ConfiguratorRank.CUSTOM_HIGH_PRIORITY)
public final class LogRecorder extends AppenderBase<ILoggingEvent> implements Configurator {
    private static final List<RecordedLogs> RECORDINGS = new CopyOnWriteArrayList<>();

    static void add(RecordedLogs logs) {
        final LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
        if (context.getLogger(Logger.ROOT_LOGGER_NAME).getAppender(LogRecorder.class.getName()) == null) {
            throw new IllegalStateException("Logback was configured anew, which removed the recorder of the tests");
        }
        RECORDINGS.add(logs);
    }

    static void remove(RecordedLogs logs) {
        RECORDINGS.remove(logs);
    }

    @Override
    public ExecutionStatus configure(LoggerContext context) {
        setName(LogRecorder.class.getName());
        start();
        context.getLogger(Logger.ROOT_LOGGER_NAME).addAppender(this);
        return ExecutionStatus.INVOKE_NEXT_IF_ANY;
    }

    @Override
    protected void append(ILoggingEvent event) {
        // An event takes the name of its thread when it is first read, which another test may do.
        event.prepareForDeferredProcessing();
        RECORDINGS.forEach(logs -> logs.offer(event));
    }
}
