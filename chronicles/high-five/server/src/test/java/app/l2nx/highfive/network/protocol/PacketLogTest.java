/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.logging.RecordedLogs;
import ch.qos.logback.classic.spi.ILoggingEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;

@ResourceLock("logging system")
class PacketLogTest {
    private final LoggingSystem levels = LoggingSystem.get(getClass().getClassLoader());

    @AfterEach
    void forgetTheLevels() {
        for (String kind : new String[] {"client", "extended-client", "server", "unknown", "server.UserInfo"}) {
            levels.setLogLevel("packets." + kind, null);
        }
    }

    @Test
    void turn_shouldWriteEveryPacket_butTheOneLeftOutByItsLevel() {
        levels.setLogLevel("packets.server.UserInfo", LogLevel.OFF);
        try (RecordedLogs logs = RecordedLogs.of("packets")) {
            PacketLog.turn(true);
            PacketLog.server(new ShortCutInit(), false);
            PacketLog.server(new UserInfo(), false);
            PacketLog.extendedClient(new ShortCutInit());

            assertThat(PacketLog.isOn()).isTrue();
            assertThat(logs.events())
                    .extracting(ILoggingEvent::getFormattedMessage)
                    .containsExactly("[S] ShortCutInit", "[C EX] ShortCutInit");
        }
    }

    @Test
    void turn_shouldSilenceTheUnknownOnesToo_whenOff() {
        try (RecordedLogs logs = RecordedLogs.of("packets")) {
            PacketLog.unknown("before");
            PacketLog.turn(false);
            PacketLog.unknown("after");

            assertThat(logs.events())
                    .extracting(ILoggingEvent::getFormattedMessage)
                    .containsExactly("[C] unimplemented before");
        }
    }

    private record ShortCutInit() {}

    private record UserInfo() {}
}
