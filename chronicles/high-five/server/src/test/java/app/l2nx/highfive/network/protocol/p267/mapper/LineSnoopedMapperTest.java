/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.chat.view.LineSnooped;
import app.l2nx.highfive.network.protocol.p267.wire.SSnoop;
import app.l2nx.protocol.codec.test.GoldenBytes;
import org.junit.jupiter.api.Test;

class LineSnoopedMapperTest {
    private static final String BODY = "0200001042006f006200000000000000020000002d003e0042006f0062000000480069000000";

    /** The bytes were captured from the legacy {@code Snoop}: a whisper of Al to Bob, heard in Bob's window. */
    @Test
    void map_shouldKeepTheLegacyBytes() {
        final LineSnooped event = LineSnooped.builder()
                .snoopedHandle(0x10000002)
                .snoopedName("Bob")
                .line(ChatMessage.builder()
                        .senderHandle(0x10000003)
                        .type(ChatType.WHISPER)
                        .senderName("Al")
                        .recipientName("Bob")
                        .text("Hi")
                        .build())
                .build();

        final SSnoop actual = (SSnoop) new LineSnoopedMapper().map(event, null);

        assertThat(GoldenBytes.written(actual::write)).isEqualTo("db" + BODY);
        assertThat(GoldenBytes.read(BODY, SSnoop::read)).isEqualTo(actual);
    }
}
