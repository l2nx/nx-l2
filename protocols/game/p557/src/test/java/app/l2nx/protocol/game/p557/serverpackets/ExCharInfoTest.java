/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import static app.l2nx.codec.test.GoldenBytes.read;
import static app.l2nx.codec.test.GoldenBytes.written;
import static app.l2nx.codec.test.WireHex.c;
import static app.l2nx.codec.test.WireHex.d;
import static app.l2nx.codec.test.WireHex.h;
import static app.l2nx.codec.test.WireHex.s;
import static app.l2nx.codec.test.WireHex.zeros;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.codec.PacketDecodeException;
import org.junit.jupiter.api.Test;

class ExCharInfoTest {
    private static final int EX_OPCODE_HEX = 6;

    @Test
    void read_shouldSkipCubicsAndAbnormalVisualEffectsAndTheSubBlocksByTheirSizes() {
        final String cached = d(0x10000002)
                + h(5)
                + c(1)
                + d(192)
                + h(50)
                + zeros(48)
                + (h(14) + zeros(12)).repeat(6)
                + c(0)
                + h(42)
                + zeros(40)
                + c(1)
                + d(-120)
                + zeros(68)
                + sized("Hunter")
                + d(0x10000010)
                + d(0)
                + d(0x10000020)
                + d(0)
                + zeros(5)
                + d(2)
                + h(1)
                + h(2)
                + zeros(8)
                + d(193)
                + zeros(78)
                + d(3)
                + h(1)
                + h(2)
                + h(3)
                + zeros(33);
        final String realtime =
                c(0) + c(0) + d(-71338) + d(258271) + d(-3104) + d(0) + sized("Bob") + c(1) + c(0) + d(0) + d(0);
        final String body = h(2 + (cached.length() / 2)) + cached + h(2 + (realtime.length() / 2)) + realtime;

        final ExCharInfo actual = read(body, ExCharInfo::read);

        assertThat(actual.classId()).isEqualTo(193);
        assertThat(actual.title()).isEqualTo("Hunter");
        assertThat(actual.allianceId()).isEqualTo(0x10000020);
        assertThat(actual.name()).isEqualTo("Bob");
        assertThat(actual.dead()).isTrue();
    }

    @Test
    void read_shouldFail_whenABlockSizeIsShorterThanItsPrefix() {
        assertThatThrownBy(() -> read(h(1), ExCharInfo::read)).isInstanceOf(PacketDecodeException.class);
    }

    @Test
    void write_shouldBeReadBack_whenTheCharacterHasNoTitle() {
        final ExCharInfo packet =
                ExCharInfo.builder().objectId(0x10000002).name("Bob").build();

        final String frame = written(packet::write);

        assertThat(read(frame.substring(EX_OPCODE_HEX), ExCharInfo::read)).isEqualTo(packet);
    }

    private static String sized(String text) {
        final String terminated = s(text);
        return h(text.length()) + terminated.substring(0, terminated.length() - 4);
    }
}
