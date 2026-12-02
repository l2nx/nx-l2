/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import static app.l2nx.codec.test.GoldenBytes.read;
import static app.l2nx.codec.test.WireHex.d;
import static app.l2nx.codec.test.WireHex.f;
import static app.l2nx.codec.test.WireHex.q;
import static app.l2nx.codec.test.WireHex.s;
import static app.l2nx.codec.test.WireHex.zeros;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.codec.PacketDecodeException;
import org.junit.jupiter.api.Test;

class CharSelectedTest {
    private static final String BODY = s("Alice")
            + d(0x10000001)
            + s("Hunter")
            + d(7)
            + d(0)
            + d(0)
            + d(1)
            + d(5)
            + d(193)
            + d(1)
            + d(-71338)
            + d(258271)
            + d(-3104)
            + f(80.5)
            + f(30.25)
            + q(1234)
            + q(836_000)
            + d(20);

    @Test
    void read_shouldIgnoreTheTail() {
        assertThat(read(BODY + zeros(96), CharSelected::read).level()).isEqualTo(20);
    }

    @Test
    void read_shouldReadNoTitleAsNull() {
        final String body = BODY.replace(s("Hunter"), s(""));

        assertThat(read(body, CharSelected::read).title()).isNull();
    }

    @Test
    void read_shouldFail_whenTheLevelIsMissing() {
        final String body = BODY.substring(0, BODY.length() - 8);

        assertThatThrownBy(() -> read(body, CharSelected::read)).isInstanceOf(PacketDecodeException.class);
    }
}
