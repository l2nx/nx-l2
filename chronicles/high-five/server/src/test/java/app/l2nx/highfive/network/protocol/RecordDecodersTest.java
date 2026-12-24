/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RecordDecodersTest {
    @ParameterizedTest
    @ValueSource(ints = {0, 5, 255})
    void sevenSigns_shouldRefuseAPageTheWindowDoesNotHave(int page) {
        assertThatExceptionOfType(PacketDecodeException.class)
                .isThrownBy(
                        () -> RecordDecoders.sevenSigns(Unpooled.buffer().writeByte(page), mock(GameConnection.class)));
    }
}
