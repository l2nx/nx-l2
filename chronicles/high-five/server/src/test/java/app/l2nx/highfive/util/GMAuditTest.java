/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.util;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.log.RecordedLogs;
import ch.qos.logback.classic.spi.ILoggingEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

@Execution(ExecutionMode.SAME_THREAD)
class GMAuditTest {
    private final RecordedLogs logs = RecordedLogs.of("gmaudit");

    @AfterEach
    void releaseTheChannel() {
        logs.close();
    }

    @Nested
    class LogAction {
        @Test
        void logAction_shouldWriteEveryFieldInOneLine() {
            GMAudit.logAction("AuditedGm [7]", "stopbuff", "Target (8)", "1204");

            assertThat(logs.events())
                    .extracting(ILoggingEvent::getFormattedMessage)
                    .filteredOn(line -> line.startsWith("AuditedGm "))
                    .containsExactly("AuditedGm [7]>stopbuff>Target (8)>1204");
        }

        @Test
        void logAction_shouldLeaveOutTheParameters_whenTheActionHasNone() {
            GMAudit.logAction("AuditedGm [7]", "admin_heal", "no-target");

            assertThat(logs.events())
                    .extracting(ILoggingEvent::getFormattedMessage)
                    .filteredOn(line -> line.startsWith("AuditedGm "))
                    .containsExactly("AuditedGm [7]>admin_heal>no-target");
        }
    }
}
