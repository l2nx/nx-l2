/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import static app.l2nx.codec.test.GoldenBytes.read;
import static app.l2nx.codec.test.WireHex.d;
import static app.l2nx.codec.test.WireHex.h;
import static app.l2nx.codec.test.WireHex.zeros;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.codec.PacketDecodeException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class SessionPacketsTest {
    @Nested
    class NetPingCodec {
        @Test
        void decode_shouldReadTheTokenAndIgnoreThePadding() {
            assertThat(read(d(0x1234) + zeros(4), NetPing::decode)).isEqualTo(new NetPing(0x1234));
        }

        @Test
        void decode_shouldFail_whenTheTokenIsMissing() {
            assertThatThrownBy(() -> read(h(1), NetPing::decode)).isInstanceOf(PacketDecodeException.class);
        }
    }

    @Nested
    class RequestRestartPointCodec {
        @Test
        void decode_shouldIgnoreTheItemThatMayFollow() {
            assertThat(read(d(RequestRestartPoint.IN_PLACE) + d(13300), RequestRestartPoint::decode))
                    .isEqualTo(new RequestRestartPoint(RequestRestartPoint.IN_PLACE));
        }
    }
}
