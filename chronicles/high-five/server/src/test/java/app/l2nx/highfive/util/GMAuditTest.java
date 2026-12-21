/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.util;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.slf4j.LoggerFactory;

@Execution(ExecutionMode.SAME_THREAD)
class GMAuditTest {
    private final Logger channel = (Logger) LoggerFactory.getLogger("gmaudit");
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeEach
    void captureTheChannel() {
        appender.start();
        channel.addAppender(appender);
    }

    @AfterEach
    void releaseTheChannel() {
        channel.detachAppender(appender);
    }

    @Nested
    class LogAction {
        @Test
        void logAction_shouldWriteEveryFieldInOneLine() {
            GMAudit.logAction("AuditedGm [7]", "stopbuff", "Target (8)", "1204");

            assertThat(appender.list)
                    .extracting(ILoggingEvent::getFormattedMessage)
                    .containsExactly("AuditedGm [7]>stopbuff>Target (8)>1204");
        }

        @Test
        void logAction_shouldLeaveOutTheParameters_whenTheActionHasNone() {
            GMAudit.logAction("AuditedGm [7]", "admin_heal", "no-target");

            assertThat(appender.list)
                    .extracting(ILoggingEvent::getFormattedMessage)
                    .containsExactly("AuditedGm [7]>admin_heal>no-target");
        }
    }
}
