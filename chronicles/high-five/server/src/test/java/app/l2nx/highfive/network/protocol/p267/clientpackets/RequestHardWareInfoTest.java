/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.network.GameClient;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RequestHardWareInfoTest {
    private final GameClient client = mock(GameClient.class);

    @ParameterizedTest(name = "{0}")
    @CsvSource({"00-1A-2B-3C-4D-5E, 1", "001A2B3C4D5E, 1", "Victim CHARACTER BAN 0, 0", "<a>, 0", "'', 0"})
    void run_shouldKeepTheHardware_onlyWhenItsMacAddressIsOneWord(String macAddress, int kept) {
        final ByteBuf frame = Unpooled.buffer();
        string(frame, macAddress);
        frame.writeZero(6 * Integer.BYTES + 16);
        string(frame, "Processor");
        frame.writeZero(Integer.BYTES + 1 + 6 * Integer.BYTES + 1 + 2 * Integer.BYTES + Short.BYTES);
        string(frame, "Card");
        string(frame, "Driver");
        final RequestHardWareInfo packet = new RequestHardWareInfo();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }

        packet.run();

        verify(client, times(kept)).setHardwareInfo(any());
    }

    private static void string(ByteBuf frame, String text) {
        frame.writeCharSequence(text, StandardCharsets.UTF_16LE);
        frame.writeShortLE(0);
    }
}
