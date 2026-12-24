/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

class BookmarkDecodersTest {
    private static Object decode(int what) {
        return BookmarkDecoders.bookmark(Unpooled.buffer().writeIntLE(what).writeIntLE(1), mock(GameConnection.class));
    }

    @Test
    void bookmark_shouldIgnoreAChangeOfTheSlot_andRefuseWhatItDoesNotKnow() {
        assertThat(decode(5)).isSameAs(OpcodeTable.IGNORED);
        assertThatExceptionOfType(PacketDecodeException.class).isThrownBy(() -> decode(6));
    }
}
