/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import static app.l2nx.codec.test.GoldenBytes.read;
import static app.l2nx.codec.test.GoldenBytes.written;
import static app.l2nx.codec.test.WireHex.d;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.codec.PacketDecodeException;
import org.junit.jupiter.api.Test;

class SimplePacketsTest {
    @Test
    void read_shouldFail_whenTheDieBodyIsShorterThanTheLayout() {
        assertThatThrownBy(() -> read(d(0x10000001), Die::read)).isInstanceOf(PacketDecodeException.class);
    }

    @Test
    void pledgeInfo_shouldBeWrittenAndReadWithoutAnAlliance() {
        final PledgeInfo packet = PledgeInfo.builder()
                .serverId(2)
                .clanId(0x10000010)
                .clanName("Knights")
                .build();

        final String frame = written(packet::write);

        assertThat(read(frame.substring(2), PledgeInfo::read)).isEqualTo(packet);
    }
}
